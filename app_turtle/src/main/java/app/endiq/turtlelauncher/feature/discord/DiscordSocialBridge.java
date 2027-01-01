package app.endiq.turtlelauncher.feature.discord;

import android.app.Activity;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Thin JNI wrapper around the Discord Social SDK's token-free Rich Presence RPC
 * (Client::SetApplicationId + Client::UpdateRichPresence, no Client::Connect()).
 *
 * No Discord account token, OAuth session, or Gateway connection is involved here -
 * this only reaches the Discord app installed and signed in on the same device, over
 * the SDK's native Android RPC channel (Social SDK 1.10+). All calls are fire-and-forget;
 * the native side (discord_rpc_bridge.cpp) owns a dedicated thread that pumps
 * discordpp::RunCallbacks(), so nothing here blocks the caller.
 */
public final class DiscordSocialBridge {
    private static final String TAG = "Turtle-DiscordSocial";

    @SuppressWarnings("volatile")
    private static volatile boolean libraryLoaded = false;

    private DiscordSocialBridge() {
    }

    // Called on the main thread, in the actual launcher/game Activity process.
    public static boolean prepare(@NonNull Activity activity) {
        try {
            com.discord.socialsdk.DiscordSocialSdkInit.setEngineActivity(activity);
            if (!libraryLoaded) System.loadLibrary("turtlediscordrpc");
            libraryLoaded = true;
            return true;
        } catch (Throwable e) {
            Log.w(TAG, "Discord SDK initialization unavailable", e);
            return false;
        }
    }

    public static boolean available() {
        return libraryLoaded;
    }

    /** Idempotent - safe to call repeatedly; only the first call for a given process spins up the client. */
    public static boolean init(long applicationId) {
        if (!libraryLoaded) return false;
        try {
            return nativeInit(applicationId);
        } catch (Throwable e) {
            Log.w(TAG, "Discord SDK native init failed", e);
            return false;
        }
    }

    public static void updatePresence(
            @NonNull String name,
            @NonNull String details,
            @NonNull String state,
            int activityType,
            @Nullable Long startTimestampMs,
            @NonNull String largeImage,
            @NonNull String largeText,
            @NonNull String smallImage,
            @NonNull String smallText,
            @NonNull String[] buttonLabels,
            @NonNull String[] buttonUrls) {
        if (!libraryLoaded) return;
        try {
            nativeUpdatePresence(
                    name, details, state, activityType,
                    startTimestampMs != null, startTimestampMs != null ? startTimestampMs : 0L,
                    largeImage, largeText, smallImage, smallText,
                    buttonLabels, buttonUrls);
        } catch (Throwable e) {
            Log.w(TAG, "Discord presence update failed", e);
        }
    }

    public static void clear() {
        if (!libraryLoaded) return;
        try {
            nativeClear();
        } catch (Throwable ignored) {
        }
    }

    public static void shutdown() {
        if (!libraryLoaded) return;
        try {
            nativeShutdown();
        } catch (Throwable ignored) {
        }
    }

    /** Best-effort: true once the last UpdateRichPresence call reported success. */
    public static boolean lastResultOk() {
        if (!libraryLoaded) return false;
        try {
            return nativeLastResultOk();
        } catch (Throwable e) {
            return false;
        }
    }

    private static native boolean nativeInit(long applicationId);

    private static native void nativeUpdatePresence(
            String name,
            String details,
            String state,
            int activityType,
            boolean hasTimestamp,
            long startTimestampMs,
            String largeImage,
            String largeText,
            String smallImage,
            String smallText,
            String[] buttonLabels,
            String[] buttonUrls);

    private static native void nativeClear();

    private static native void nativeShutdown();

    private static native boolean nativeLastResultOk();
}
