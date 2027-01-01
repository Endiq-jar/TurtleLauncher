package app.endiq.turtlelauncher.context;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

/**
 * Preferences backing the migrated source UI system (brand font, launcher theme
 * presets, custom logo / wallpaper, onboarding state, master animation switch).
 * Stored in the same default SharedPreferences file as the launcher preferences
 * so every existing settings screen keeps working unchanged.
 */
public final class UiPreferences {

    private UiPreferences() {
    }

    private static SharedPreferences prefs(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context.getApplicationContext());
    }

    // -- brand font family: brand | sans-serif | sans-serif-condensed | serif | monospace
    private static final String KEY_FONT_FAMILY = "ui_font_family";

    public static String getFontFamily(Context context) {
        return prefs(context).getString(KEY_FONT_FAMILY, "brand");
    }

    public static void setFontFamily(Context context, String family) {
        prefs(context).edit().putString(KEY_FONT_FAMILY, family).apply();
    }

    // -- master animation switch (source AllSettings.animation)
    private static final String KEY_ANIMATIONS = "ui_animations_enabled";

    public static boolean isAnimationsEnabled(Context context) {
        return prefs(context).getBoolean(KEY_ANIMATIONS, true);
    }

    public static void setAnimationsEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_ANIMATIONS, enabled).apply();
    }

    // -- launcher theme preset key (source AllSettings.launcherTheme)
    private static final String KEY_LAUNCHER_THEME = "ui_launcher_theme";

    public static String getLauncherThemeKey(Context context) {
        return prefs(context).getString(KEY_LAUNCHER_THEME, "dark");
    }

    public static void setLauncherThemeKey(Context context, String key) {
        prefs(context).edit().putString(KEY_LAUNCHER_THEME, key).apply();
    }

    // -- first-run onboarding (splash) completion
    private static final String KEY_ONBOARDING_DONE = "ui_onboarding_done";

    public static boolean isOnboardingDone(Context context) {
        return prefs(context).getBoolean(KEY_ONBOARDING_DONE, false);
    }

    public static void setOnboardingDone(Context context, boolean done) {
        prefs(context).edit().putBoolean(KEY_ONBOARDING_DONE, done).apply();
    }

    // -- user-picked custom logo (absolute file path, empty = built-in turtle)
    private static final String KEY_CUSTOM_LOGO = "ui_custom_logo_path";

    public static String getCustomLogoPath(Context context) {
        return prefs(context).getString(KEY_CUSTOM_LOGO, "");
    }

    public static void setCustomLogoPath(Context context, String path) {
        prefs(context).edit().putString(KEY_CUSTOM_LOGO, path == null ? "" : path).apply();
    }

    // -- user-picked launcher background image (absolute file path, empty = theme backdrop)
    private static final String KEY_BACKGROUND = "ui_background_path";

    public static String getBackgroundPath(Context context) {
        return prefs(context).getString(KEY_BACKGROUND, "");
    }

    public static void setBackgroundPath(Context context, String path) {
        prefs(context).edit().putString(KEY_BACKGROUND, path == null ? "" : path).apply();
    }
}
