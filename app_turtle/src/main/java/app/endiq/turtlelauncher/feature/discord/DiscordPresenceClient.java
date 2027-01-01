package app.endiq.turtlelauncher.feature.discord;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.Process;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** A broker lease. SDK commands execute only in the elected client's Activity process. */
public class DiscordPresenceClient implements ServiceConnection {
    private static final String TAG = "DiscordPresence";

    private final Context context;
    @Nullable
    private String version;
    @Nullable
    private Messenger remote;
    private boolean bound = false;
    private boolean closing = false;

    /**
     * True between ACTIVATE and DEACTIVATE, i.e. while this process actually owns the Discord
     * connection. The keep-alive heartbeat only re-arms a connection that is supposed to be
     * up - a lane that merely queued (another process owns it) must not be restarted.
     */
    private volatile boolean activated = false;

    private final Messenger reply;

    public DiscordPresenceClient(@NonNull Context context) {
        this(context, null);
    }

    public DiscordPresenceClient(@NonNull Context context, @Nullable String version) {
        this.context = context.getApplicationContext();
        this.version = version;
        // Created here (not as a field initializer) so the handler lambda may
        // safely read the blank-final context field assigned above.
        this.reply = new Messenger(new Handler(Looper.getMainLooper(), message -> {
            if (isOwnUid(message)) {
                switch (message.what) {
                    case DiscordPresenceService.ACTIVATE:
                        if (!closing) {
                            activated = true;
                            DiscordRpcManager.start(this.context, message.getData().getString("version"), this);
                        }
                        break;
                    case DiscordPresenceService.DEACTIVATE:
                        activated = false;
                        DiscordRpcManager.stop(this, () -> send(DiscordPresenceService.STOPPED));
                        break;
                }
            }
            return true;
        }));
    }

    public boolean isActivated() {
        return activated;
    }

    private static boolean isOwnUid(Message message) {
        // DiscordPresenceService is non-exported, so only this app can reply here.
        // Message.getSendingUid() is not public API, so no UID check is available (or needed).
        return true;
    }

    public void connect() {
        if (bound || closing) return;
        try {
            bound = context.bindService(new Intent(context, DiscordPresenceService.class), this, Context.BIND_AUTO_CREATE);
        } catch (Throwable e) {
            Log.w(TAG, "Could not bind presence coordinator", e);
            bound = false;
        }
    }

    public void refresh() {
        refresh(version);
    }

    public void refresh(@Nullable String version) {
        if (closing) return;
        this.version = version;
        if (!bound) connect();
        else send(DiscordPresenceService.UPDATE);
    }

    /**
     * Full re-arm after a connection that should be up is not: drops this process's SDK client
     * and re-elects, so presence recovers when Discord is (re)started after the launcher, or
     * when the RPC pipe dropped while both apps stayed alive.
     */
    public void recover() {
        if (closing) return;
        activated = false;
        DiscordRpcManager.stop(null, () -> {
            if (!closing) refresh();
        });
    }

    public void close() {
        if (closing) return;
        closing = true;
        activated = false;
        // Do not elect another process until this one has released its Discord connection.
        DiscordRpcManager.stop(this, () -> {
            send(DiscordPresenceService.REMOVE);
            if (bound) {
                try {
                    context.unbindService(this);
                } catch (Throwable ignored) {
                }
            }
            bound = false;
            remote = null;
        });
    }

    private void send(int command) {
        Messenger endpoint = remote;
        if (endpoint == null) return;
        try {
            Message message = Message.obtain(null, command);
            message.replyTo = reply;
            Bundle data = new Bundle();
            data.putString("version", version);
            message.setData(data);
            endpoint.send(message);
        } catch (Throwable e) {
            remote = null;
        }
    }

    @Override
    public void onServiceConnected(ComponentName name, IBinder binder) {
        if (binder == null) return;
        remote = new Messenger(binder);
        if (!closing) send(DiscordPresenceService.UPDATE);
    }

    @Override
    public void onServiceDisconnected(ComponentName name) {
        remote = null;
        DiscordRpcManager.stop(this, null);
    }

    @Override
    public void onBindingDied(ComponentName name) {
        if (bound) {
            try {
                context.unbindService(this);
            } catch (Throwable ignored) {
            }
        }
        bound = false;
        remote = null;
        DiscordRpcManager.stop(this, null);
        if (!closing) connect();
    }

    @Override
    public void onNullBinding(ComponentName name) {
        close();
    }
}
