package app.endiq.turtlelauncher.feature.discord;

import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.Process;
import android.os.RemoteException;
import android.util.Log;

import androidx.annotation.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Cross-process election only: NEVER initializes the SDK in this Activity-less process.
 * The elected launcher/game process owns the real SDK Activity and native client.
 */
public class DiscordPresenceService extends Service {
    public static final int UPDATE = 1;
    public static final int REMOVE = 2;
    public static final int ACTIVATE = 3;
    public static final int DEACTIVATE = 4;
    public static final int STOPPED = 5;

    private static final String TAG = "DiscordPresence";

    private boolean destroyed = false;
    private final DiscordPresenceState<IBinder> state = new DiscordPresenceState<>();
    private final Map<IBinder, Messenger> clients = new HashMap<>();
    private final Map<IBinder, IBinder.DeathRecipient> deaths = new HashMap<>();
    @Nullable
    private IBinder owner;
    @Nullable
    private IBinder stopping;
    private final Handler handler = new Handler(Looper.getMainLooper(), this::handleMessage);
    private final Messenger messenger = new Messenger(handler);
    private final Runnable handoffTimeout = () -> {
        Log.w(TAG, "Previous owner did not acknowledge shutdown; continuing handoff");
        owner = null;
        stopping = null;
        publish();
    };

    private boolean handleMessage(Message message) {
        if (destroyed) return true;
        // getSendingUid() exists from API 28; older releases can't ask, so accept the message.
        if (Build.VERSION.SDK_INT >= 28 && message.getSendingUid() != Process.myUid()) return true;
        Messenger replyTo = message.replyTo;
        IBinder client = replyTo != null ? replyTo.getBinder() : null;
        if (client == null) return true;
        switch (message.what) {
            case UPDATE: {
                if (!deaths.containsKey(client)) {
                    IBinder.DeathRecipient death = () -> handler.post(() -> {
                        remove(client);
                        publish();
                    });
                    try {
                        client.linkToDeath(death, 0);
                    } catch (RemoteException e) {
                        return true;
                    }
                    deaths.put(client, death);
                }
                clients.put(client, replyTo);
                Bundle data = message.getData();
                state.update(client, data != null ? data.getString("version") : null);
                break;
            }
            case REMOVE:
                // Client shuts down its SDK before removing its lease.
                remove(client);
                break;
            case STOPPED:
                if (client != stopping) return true;
                owner = null;
                stopping = null;
                handler.removeCallbacks(handoffTimeout);
                break;
            default:
                return true;
        }
        publish();
        return true;
    }

    private void remove(IBinder client) {
        IBinder.DeathRecipient death = deaths.remove(client);
        if (death != null) client.unlinkToDeath(death, 0);
        clients.remove(client);
        state.remove(client);
        if (owner == client) owner = null;
        if (stopping == client) {
            stopping = null;
            handler.removeCallbacks(handoffTimeout);
        }
    }

    private boolean send(IBinder client, int command) {
        Messenger messenger = clients.get(client);
        if (messenger == null) return false;
        try {
            Message message = Message.obtain(null, command);
            Bundle data = new Bundle();
            data.putString("version", state.getVersion());
            message.setData(data);
            messenger.send(message);
            return true;
        } catch (RemoteException e) {
            remove(client);
            return false;
        }
    }

    private void publish() {
        if (destroyed || stopping != null) return;
        IBinder selected = state.getOwner();
        IBinder old = owner;
        if (old != null && old != selected) {
            stopping = old;
            if (send(old, DEACTIVATE)) {
                handler.postDelayed(handoffTimeout, 3000L);
                return;
            }
            stopping = null;
        }
        owner = state.getOwner();
        if (owner != null && !send(owner, ACTIVATE)) {
            publish();
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return messenger.getBinder();
    }

    @Override
    public void onDestroy() {
        destroyed = true;
        handler.removeCallbacksAndMessages(null);
        if (owner != null) send(owner, DEACTIVATE);
        for (IBinder client : new java.util.ArrayList<>(deaths.keySet())) {
            remove(client);
        }
        super.onDestroy();
    }
}
