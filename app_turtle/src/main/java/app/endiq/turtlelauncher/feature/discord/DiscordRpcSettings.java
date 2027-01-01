package app.endiq.turtlelauncher.feature.discord;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.PreferenceManager;

/**
 * Discord Rich Presence settings, stored in the default preferences under the same keys
 * and with the same defaults as the previous Turtle Launcher implementation.
 */
public final class DiscordRpcSettings {
    public static final String KEY_ENABLED = "discordRpcPresenceEnabled";
    public static final String KEY_NAME = "discordRpcName";
    public static final String KEY_DETAILS = "discordRpcDetails";
    public static final String KEY_STATE = "discordRpcState";
    public static final String KEY_SHOW_ELAPSED = "discordRpcShowElapsed";
    public static final String KEY_APPLICATION_ID = "discordRpcApplicationId";
    public static final String KEY_LARGE_IMAGE = "discordRpcLargeImage";
    public static final String KEY_LARGE_TEXT = "discordRpcLargeText";
    public static final String KEY_SMALL_IMAGE = "discordRpcSmallImage";
    public static final String KEY_SMALL_TEXT = "discordRpcSmallText";
    public static final String KEY_TYPE = "discordRpcType";
    public static final String KEY_BUTTON1 = "discordRpcButton1";
    public static final String KEY_BUTTON1_URL = "discordRpcButton1Url";
    public static final String KEY_BUTTON2 = "discordRpcButton2";
    public static final String KEY_BUTTON2_URL = "discordRpcButton2Url";

    private static final String[] ALL_KEYS = {
            KEY_ENABLED, KEY_NAME, KEY_DETAILS, KEY_STATE, KEY_SHOW_ELAPSED,
            KEY_APPLICATION_ID, KEY_LARGE_IMAGE, KEY_LARGE_TEXT,
            KEY_SMALL_IMAGE, KEY_SMALL_TEXT, KEY_TYPE,
            KEY_BUTTON1, KEY_BUTTON1_URL, KEY_BUTTON2, KEY_BUTTON2_URL
    };

    private DiscordRpcSettings() {
    }

    @NonNull
    public static SharedPreferences prefs(@NonNull Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context.getApplicationContext());
    }

    public static boolean isEnabled(@NonNull Context context) {
        return prefs(context).getBoolean(KEY_ENABLED, true);
    }

    public static void setEnabled(@NonNull Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply();
    }

    @NonNull
    public static String getName(@NonNull Context context) {
        return getString(context, KEY_NAME, "Turtle Launcher");
    }

    @NonNull
    public static String getDetails(@NonNull Context context) {
        return getString(context, KEY_DETAILS, "Playing {version}");
    }

    @NonNull
    public static String getState(@NonNull Context context) {
        return getString(context, KEY_STATE, "Launched with Turtle Launcher");
    }

    public static boolean isShowElapsed(@NonNull Context context) {
        return prefs(context).getBoolean(KEY_SHOW_ELAPSED, true);
    }

    @NonNull
    public static String getApplicationIdText(@NonNull Context context) {
        return getString(context, KEY_APPLICATION_ID, "");
    }

    @NonNull
    public static String getLargeImage(@NonNull Context context) {
        return getString(context, KEY_LARGE_IMAGE, "");
    }

    @NonNull
    public static String getLargeText(@NonNull Context context) {
        return getString(context, KEY_LARGE_TEXT, "Turtle Launcher");
    }

    @NonNull
    public static String getSmallImage(@NonNull Context context) {
        return getString(context, KEY_SMALL_IMAGE, "");
    }

    @NonNull
    public static String getSmallText(@NonNull Context context) {
        return getString(context, KEY_SMALL_TEXT, "");
    }

    @NonNull
    public static String getType(@NonNull Context context) {
        return getString(context, KEY_TYPE, "0");
    }

    @NonNull
    public static String getButton1(@NonNull Context context) {
        return getString(context, KEY_BUTTON1, "");
    }

    @NonNull
    public static String getButton1Url(@NonNull Context context) {
        return getString(context, KEY_BUTTON1_URL, "");
    }

    @NonNull
    public static String getButton2(@NonNull Context context) {
        return getString(context, KEY_BUTTON2, "");
    }

    @NonNull
    public static String getButton2Url(@NonNull Context context) {
        return getString(context, KEY_BUTTON2_URL, "");
    }

    @NonNull
    public static String getString(@NonNull Context context, @NonNull String key, @NonNull String defValue) {
        String value = prefs(context).getString(key, defValue);
        return value != null ? value : defValue;
    }

    public static void putString(@NonNull Context context, @NonNull String key, @Nullable String value) {
        prefs(context).edit().putString(key, value).apply();
    }

    public static void resetAll(@NonNull Context context) {
        SharedPreferences.Editor editor = prefs(context).edit();
        for (String key : ALL_KEYS) editor.remove(key);
        editor.apply();
    }

    /** Erase unused legacy credentials rather than leaving them in private storage. */
    public static void eraseLegacyCredentials(@NonNull Context context) {
        String[] legacyKeys = {"discordRpcToken", "discordAccessToken", "discordRefreshToken",
                "discordUserId", "discordUsername", "discordAvatarHash"};
        SharedPreferences preferences = prefs(context);
        boolean hasLegacy = false;
        for (String key : legacyKeys) {
            String value = preferences.getString(key, "");
            if (value != null && !value.isEmpty()) {
                hasLegacy = true;
                break;
            }
        }
        if (!hasLegacy) return;
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("discordRpcEnabled", false);
        for (String key : legacyKeys) editor.putString(key, "");
        editor.apply();
    }
}
