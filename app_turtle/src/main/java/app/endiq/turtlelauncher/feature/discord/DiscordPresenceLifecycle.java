package app.endiq.turtlelauncher.feature.discord;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import app.endiq.turtlelauncher.LauncherActivity;
import app.endiq.turtlelauncher.game.GameActivity;
import app.endiq.turtlelauncher.services.GameService;

/**
 * Launcher lease plus an actual Activity reference in each possible SDK-owner process.
 *
 * Presence is meant to be *always* up while Turtle Launcher is in use, so this class owns the
 * keep-alive below in addition to the Activity bookkeeping:
 *
 *  - the lease is re-published every HEARTBEAT_MS, which re-elects the owner if the presence
 *    service was recreated or its binding died (no Activity event fires for either);
 *  - a connection that is supposed to be up but is not (DiscordRpcManager.isConnected() is
 *    false) is fully re-armed at most every RECOVER_INTERVAL_MS. That is what makes the RPC
 *    recover when Discord is installed/started *after* the launcher, when the user force-stops
 *    Discord, or when the RPC pipe is closed under us - previously the only retry was the next
 *    Activity start, which may never come while the user plays Minecraft;
 *  - onActivityStopped is NOT a stop signal: minimizing/backgrounding the launcher keeps the
 *    lease (and the foreground keep-alive service) running. Only Activity destruction
 *    releases the launcher lease.
 *
 * The heartbeat never runs in a process that has no lease, and it never resurrects a connection
 * the user switched off in Settings (checked by DiscordRpcManager.start on every lease update).
 */
public final class DiscordPresenceLifecycle implements Application.ActivityLifecycleCallbacks {
    private static final long HEARTBEAT_MS = 30_000L;
    private static final long RECOVER_INTERVAL_MS = 120_000L;

    private static final DiscordPresenceLifecycle INSTANCE = new DiscordPresenceLifecycle();

    private final Set<Activity> visible = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Handler handler = new Handler(Looper.getMainLooper());
    private DiscordPresenceClient client = null;
    private boolean registered = false;
    private volatile long lastRecoverAt = 0L;

    private DiscordPresenceLifecycle() {
    }

    /** The lease in this process: the launcher's client, or the game's (see GameService). */
    private DiscordPresenceClient liveClient() {
        return client != null ? client : GameService.currentPresence();
    }

    /**
     * Keep-alive tick. Re-publishing is cheap (one binder message; the SDK already re-sends the
     * activity every 30s natively), while recover() restarts the native client - so it is only
     * used for a lane that holds the election and still reports no successful publish.
     */
    private final Runnable heartbeat = new Runnable() {
        @Override
        public void run() {
            DiscordPresenceClient live = liveClient();
            if (live == null) {
                // Nothing to keep alive. While a game session is running the GameService may
                // still be coming up, so keep ticking rather than dropping the watch.
                if (GameService.isActive()) {
                    handler.removeCallbacks(this);
                    handler.postDelayed(this, HEARTBEAT_MS);
                } else {
                    handler.removeCallbacks(this);
                }
                return;
            }
            live.refresh();
            if (live.isActivated() && DiscordRpcManager.isConfigured() && !DiscordRpcManager.isConnected()) {
                long now = System.currentTimeMillis();
                if (now - lastRecoverAt >= RECOVER_INTERVAL_MS) {
                    lastRecoverAt = now;
                    live.recover();
                }
            }
            handler.removeCallbacks(this);
            handler.postDelayed(this, HEARTBEAT_MS);
        }
    };

    private void startHeartbeat() {
        handler.removeCallbacks(heartbeat);
        handler.postDelayed(heartbeat, HEARTBEAT_MS);
    }

    public static void register(@NonNull Application application) {
        if (INSTANCE.registered) return;
        INSTANCE.registered = true;
        application.registerActivityLifecycleCallbacks(INSTANCE);
    }

    public static void refresh() {
        if (INSTANCE.client != null) INSTANCE.client.refresh();
        INSTANCE.startHeartbeat();
    }

    @Override
    public void onActivityCreated(@NonNull Activity activity, Bundle state) {
        if (activity instanceof LauncherActivity || activity instanceof GameActivity) {
            DiscordRpcManager.setActivity(activity);
        }
    }

    @Override
    public void onActivityStarted(@NonNull Activity activity) {
        if (activity instanceof GameActivity) {
            DiscordRpcManager.setActivity(activity);
            GameService.refreshDiscordPresence();
            // The game process owns its own lease; keep it re-published for long sessions.
            startHeartbeat();
            return; // the foreground GameService owns this process's game lease
        }
        if (!(activity instanceof LauncherActivity)) return;
        DiscordRpcManager.setActivity(activity);
        visible.add(activity);
        if (client == null) {
            client = new DiscordPresenceClient(activity.getApplicationContext());
        }
        client.refresh();
        // Keep the launcher process (and with it the RPC) alive while minimized.
        DiscordRpcKeepAliveService.startIfEnabled(activity);
        startHeartbeat();
    }

    @Override
    public void onActivityStopped(@NonNull Activity activity) {
        // Intentionally a no-op: being backgrounded (Home button, app switcher, minimizing)
        // must NOT tear down the Discord connection. The lease is only released when the
        // launcher Activity is actually destroyed (see onActivityDestroyed), and the
        // foreground keep-alive service keeps the process alive in the meantime.
    }

    @Override
    public void onActivityDestroyed(@NonNull Activity activity) {
        visible.remove(activity);
        if (activity instanceof LauncherActivity && visible.isEmpty()) {
                handler.removeCallbacks(heartbeat);
            if (client != null) {
                client.close();
                client = null;
            }
            DiscordRpcKeepAliveService.stop(activity);
        }
        if (activity instanceof GameActivity && activity.isFinishing()) {
            GameService.endDiscordPresence();
        }
        DiscordRpcManager.releaseActivity(activity);
    }

    @Override
    public void onActivityResumed(@NonNull Activity activity) {
    }

    @Override
    public void onActivityPaused(@NonNull Activity activity) {
    }

    @Override
    public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle outState) {
    }
}
