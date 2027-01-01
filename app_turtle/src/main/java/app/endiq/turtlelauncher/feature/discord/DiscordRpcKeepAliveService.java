package app.endiq.turtlelauncher.feature.discord;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import app.endiq.turtlelauncher.LauncherActivity;
import app.endiq.turtlelauncher.R;
import app.endiq.turtlelauncher.Tools;
import app.endiq.turtlelauncher.utils.NotificationUtils;

/**
 * Foreground service that keeps the launcher process (and therefore the Discord Rich
 * Presence connection it owns) alive while the launcher is minimized/backgrounded.
 * Without it Android is free to kill the cached launcher process as soon as the user
 * presses Home, which silently stops the RPC. Started only while the Rich Presence
 * setting is enabled; the notification's Stop action turns the setting off.
 */
public class DiscordRpcKeepAliveService extends Service {
    private static final String TAG = "DiscordPresence";

    public static final String ACTION_STOP = "app.endiq.turtlelauncher.action.STOP_DISCORD_RPC";

    @Nullable
    private static volatile DiscordRpcKeepAliveService instance;

    public static void startIfEnabled(@NonNull Context context) {
        Context appContext = context.getApplicationContext();
        try {
            if (!DiscordRpcSettings.isEnabled(appContext)) return;
            if (instance != null) return;
            ContextCompat.startForegroundService(appContext,
                    new Intent(appContext, DiscordRpcKeepAliveService.class));
        } catch (Throwable e) {
            Log.w(TAG, "Could not start Discord RPC keep-alive service", e);
        }
    }

    public static void stop(@NonNull Context context) {
        try {
            context.getApplicationContext().stopService(
                    new Intent(context.getApplicationContext(), DiscordRpcKeepAliveService.class));
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        Tools.buildNotificationChannel(getApplicationContext());
    }

    @Override
    public int onStartCommand(@Nullable Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            DiscordRpcSettings.setEnabled(this, false);
            DiscordRpcManager.stop(null, null);
            stopSelf();
            return START_NOT_STICKY;
        }

        Intent contentIntent = new Intent(this, LauncherActivity.class);
        contentIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        PendingIntent contentPendingIntent = PendingIntent.getActivity(this, 0, contentIntent,
                Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);

        Intent stopIntent = new Intent(this, DiscordRpcKeepAliveService.class);
        stopIntent.setAction(ACTION_STOP);
        PendingIntent stopPendingIntent = PendingIntent.getService(this,
                NotificationUtils.PENDINGINTENT_CODE_DISCORD_RPC_KEEPALIVE, stopIntent,
                Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);

        Notification notification = new NotificationCompat.Builder(this, getString(R.string.notif_channel_id))
                .setContentTitle(getString(R.string.discord_rpc_keepalive_title))
                .setContentText(getString(R.string.discord_rpc_keepalive_text))
                .setContentIntent(contentPendingIntent)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel,
                        getString(R.string.discord_rpc_keepalive_stop), stopPendingIntent)
                .setSmallIcon(R.drawable.notif_icon)
                .setOngoing(true)
                .setNotificationSilent()
                .build();

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NotificationUtils.NOTIFICATION_ID_DISCORD_RPC_KEEPALIVE, notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST);
            } else {
                startForeground(NotificationUtils.NOTIFICATION_ID_DISCORD_RPC_KEEPALIVE, notification);
            }
        } catch (Throwable e) {
            Log.w(TAG, "Could not promote Discord RPC keep-alive service to foreground", e);
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        if (instance == this) instance = null;
        super.onDestroy();
    }

    // Deliberately no onTaskRemoved override stopping the service: removing the task
    // picture (or merely minimizing to Home/app switcher) must not stop the RPC -
    // only the setting toggle or the notification Stop action does that.

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
