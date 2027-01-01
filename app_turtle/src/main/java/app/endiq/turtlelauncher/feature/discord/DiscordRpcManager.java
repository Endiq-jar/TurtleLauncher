package app.endiq.turtlelauncher.feature.discord;

import android.app.Activity;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Official token-free RPC. Only the broker-elected Activity process runs the SDK.
 * SDK creation, publishing and shutdown are serialized off the main/UI thread.
 */
public final class DiscordRpcManager {
    private static final String TAG = "DiscordPresence";

    /** Turtle Launcher's registered Discord application. A settings override can replace this. */
    private static final long DEFAULT_APPLICATION_ID = 1560576927419338863L;

    private static final int MAX_TEXT_LEN = 128;
    private static final int MAX_STATE_DETAILS_LEN = 128;
    private static final int MAX_BUTTON_LABEL = 32;
    private static final int MAX_IMAGE_KEY_LEN = 300;

    private static final Set<Integer> VALID_TYPES = new HashSet<>();
    static {
        VALID_TYPES.add(0);
        VALID_TYPES.add(1);
        VALID_TYPES.add(2);
        VALID_TYPES.add(3);
        VALID_TYPES.add(5);
    }

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Turtle-DiscordOwner");
        thread.setDaemon(true);
        return thread;
    });
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile WeakReference<Activity> activityRef = new WeakReference<>(null);
    private static volatile boolean active = false;
    private static volatile WeakReference<Activity> sdkActivityRef = new WeakReference<>(null);
    private static volatile Long initializedApplicationId = null;
    private static final DiscordPresenceSession SESSION = new DiscordPresenceSession();
    private static Object owner = null; // actor-thread only; stale lease shutdowns cannot stop a new owner

    private DiscordRpcManager() {
    }

    /** Resolves the configured application id, falling back to the launcher's own. */
    private static long applicationId(@NonNull Context context) {
        String text = DiscordRpcSettings.getApplicationIdText(context).trim();
        if (!text.isEmpty() && text.chars().allMatch(Character::isDigit)) {
            try {
                long value = Long.parseLong(text);
                if (value > 0) return value;
            } catch (NumberFormatException ignored) {
            }
        }
        return DEFAULT_APPLICATION_ID;
    }

    public static void setActivity(@Nullable Activity value) {
        activityRef = new WeakReference<>(value);
    }

    public static void releaseActivity(@Nullable Activity value) {
        if (activityRef.get() == value) {
            activityRef = new WeakReference<>(null);
            EXECUTOR.execute(() -> {
                // Losing/recreating an Activity is not the end of the GameService lease.
                // A new Activity may already have arrived before this actor command runs.
                if (activityRef.get() == null) {
                    active = false;
                    shutdown(false);
                }
            });
        }
    }

    private static boolean prepareActivity() {
        CountDownLatch latch = new CountDownLatch(1);
        boolean[] ok = new boolean[]{false};
        MAIN.post(() -> {
            try {
                Activity activity = activityRef.get();
                if (activity != null && !activity.isDestroyed() && !activity.isFinishing()) {
                    ok[0] = DiscordSocialBridge.prepare(activity);
                    if (ok[0]) sdkActivityRef = new WeakReference<>(activity);
                }
            } finally {
                latch.countDown();
            }
        });
        try {
            return latch.await(5, TimeUnit.SECONDS) && ok[0];
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private static void shutdown(boolean resetSession) {
        if (initializedApplicationId != null) DiscordSocialBridge.shutdown();
        initializedApplicationId = null;
        sdkActivityRef = new WeakReference<>(null);
        if (resetSession) SESSION.reset();
    }

    public static void start(@NonNull Context context, @Nullable String versionName, @Nullable Object lease) {
        Context appContext = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            owner = lease;
            try {
                // Erase unused legacy credentials rather than leaving them in private storage.
                DiscordRpcSettings.eraseLegacyCredentials(appContext);
                if (!DiscordRpcSettings.isEnabled(appContext)) {
                    active = false;
                    shutdown(false);
                    return;
                }
                long wanted = applicationId(appContext);
                Long initialized = initializedApplicationId;
                if (initialized == null || initialized != wanted || sdkActivityRef.get() != activityRef.get()) {
                    shutdown(false);
                    if (!prepareActivity() || !DiscordSocialBridge.init(wanted)) return;
                    initializedApplicationId = wanted;
                }
                SESSION.start(versionName, System.currentTimeMillis());
                active = true;
                publish(appContext);
            } catch (Throwable e) {
                Log.w(TAG, "Could not update presence", e);
            }
        });
    }

    /** Completion runs on the main thread after native shutdown has finished. */
    public static void stop(@Nullable Object lease, @Nullable Runnable onStopped) {
        EXECUTOR.execute(() -> {
            try {
                if (lease == null || lease == owner) {
                    active = false;
                    shutdown(true);
                    owner = null;
                }
            } catch (Throwable e) {
                Log.w(TAG, "Could not stop presence", e);
            } finally {
                if (onStopped != null) MAIN.post(onStopped);
            }
        });
    }

    /** SDK availability, not a claim that Discord accepted an activity. */
    public static boolean isConfigured() {
        return DiscordSocialBridge.available();
    }

    public static boolean isConnected() {
        return active && initializedApplicationId != null && DiscordSocialBridge.lastResultOk();
    }

    public static void updatePresence(@NonNull Context context) {
        Context appContext = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            if (!active) return;
            if (!DiscordRpcSettings.isEnabled(appContext)) {
                active = false;
                shutdown(false);
                return;
            }
            publish(appContext);
        });
    }

    // ── Activity model ──────────────────────────────────────────────────────────────

    private static void publish(@NonNull Context context) {
        String version = SESSION.getVersion();
        long since = SESSION.getStartedAt();

        String name = renderText(DiscordRpcSettings.getName(context), version);
        if (name.isEmpty()) name = "Turtle Launcher";
        String details = version == null
                ? "Browsing Turtle Launcher"
                : renderText(DiscordRpcSettings.getDetails(context), version);
        String state = renderText(DiscordRpcSettings.getState(context), version);
        int activityType = 0;
        try {
            int parsed = Integer.parseInt(DiscordRpcSettings.getType(context).trim());
            if (VALID_TYPES.contains(parsed)) activityType = parsed;
        } catch (NumberFormatException ignored) {
        }
        Long startTimestampMs = null;
        if (DiscordRpcSettings.isShowElapsed(context)) {
            startTimestampMs = since > 0 ? since : System.currentTimeMillis();
        }

        List<String> buttonLabels = new ArrayList<>();
        List<String> buttonUrls = new ArrayList<>();
        addButton(DiscordRpcSettings.getButton1(context), DiscordRpcSettings.getButton1Url(context), buttonLabels, buttonUrls);
        addButton(DiscordRpcSettings.getButton2(context), DiscordRpcSettings.getButton2Url(context), buttonLabels, buttonUrls);

        String largeImage = DiscordRpcSettings.getLargeImage(context).trim();
        if (largeImage.length() > MAX_IMAGE_KEY_LEN) largeImage = largeImage.substring(0, MAX_IMAGE_KEY_LEN);
        String smallImage = DiscordRpcSettings.getSmallImage(context).trim();
        if (smallImage.length() > MAX_IMAGE_KEY_LEN) smallImage = smallImage.substring(0, MAX_IMAGE_KEY_LEN);

        DiscordSocialBridge.updatePresence(
                truncate(name, MAX_TEXT_LEN),
                DiscordPresencePayload.text(details, MAX_STATE_DETAILS_LEN, 2),
                DiscordPresencePayload.text(state, MAX_STATE_DETAILS_LEN, 2),
                activityType,
                startTimestampMs,
                largeImage,
                DiscordPresencePayload.text(DiscordRpcSettings.getLargeText(context), MAX_TEXT_LEN, 2),
                smallImage,
                DiscordPresencePayload.text(DiscordRpcSettings.getSmallText(context), MAX_TEXT_LEN, 2),
                buttonLabels.toArray(new String[0]),
                buttonUrls.toArray(new String[0]));
    }

    private static void addButton(String label, String url, List<String> labels, List<String> urls) {
        String trimmedLabel = DiscordPresencePayload.text(label, MAX_BUTTON_LABEL, 1);
        String validUrl = DiscordPresencePayload.buttonUrl(url);
        if (!trimmedLabel.isEmpty() && validUrl != null) {
            labels.add(trimmedLabel);
            urls.add(validUrl);
        }
    }

    private static String truncate(String value, int maximum) {
        int count = value.codePointCount(0, value.length());
        if (count <= maximum) return value;
        return value.substring(0, value.offsetByCodePoints(0, maximum));
    }

    /** Renders the running version and the browsing/playing activity placeholders. */
    private static String renderText(@NonNull String template, @Nullable String version) {
        String safeVersion = version != null && !version.trim().isEmpty() ? version : "Minecraft";
        return template.replace("{version}", safeVersion)
                .replace("{activity}", version == null ? "Browsing Turtle Launcher" : "Playing Minecraft")
                .trim();
    }
}
