package app.endiq.turtlelauncher.context;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import app.endiq.turtlelauncher.R;

/**
 * Dark, reward-inspired launcher skins. Stable values are saved in the
 * {@code ui_launcher_theme} preference. Faithful Java port of the source
 * LauncherThemeManager, minus the source-only premium/redeem gating (every
 * preset is selectable here) and the AGSL liquid-glass shader (that surface
 * falls back to the translucent gradient path, same as the source low-RAM path).
 */
public final class LauncherThemeManager {

    private LauncherThemeManager() {
    }

    public enum Motif {
        BLOOD_MOON, PUMPKIN_CROWN, EVERGREEN, SOLAR_TURTLE, NINE_PETALS,
        EVIL_SLAYER, DIYA, SEA_GUARDIAN, COUNTDOWN
    }

    public static final class Preset {
        public final String key;
        public final String title;
        public final Motif motif;
        public final boolean light;

        public final int top;
        public final int bottom;
        public final int accent;
        public final int highlight;
        public final int textPrimary;
        public final int textSecondary;
        public final int surface;
        public final int surfaceElevated;
        public final int border;
        public final int onAccent;

        Preset(String key, String title, int rawTop, int rawBottom, int rawAccent, int rawHighlight,
               Motif motif, boolean light) {
            this.key = key;
            this.title = title;
            this.motif = motif;
            this.light = light;
            // Pull the campaign colors toward soft neutral surfaces so long sessions are calmer.
            this.top = light ? blend(rawTop, color("#EFF2ED"), .12f) : blend(rawTop, color("#303833"), .58f);
            this.bottom = light ? blend(rawBottom, color("#E1E7E0"), .12f) : blend(rawBottom, color("#343C37"), .46f);
            this.accent = softenTone(rawAccent, .46f);
            this.highlight = softenTone(rawHighlight, .50f);
            this.textPrimary = color(light ? "#354039" : "#E1E7E2");
            this.textSecondary = color(light ? "#59645C" : "#B0BBB3");
            this.surface = blend(top, bottom, .48f);
            this.surfaceElevated = blend(top, bottom, .70f);
            this.border = alpha(highlight, light ? 64 : 82);
            this.onAccent = readableForeground(accent);
        }
    }

    /** Every saved selector value has a concrete palette; no selection falls back to a no-op. */
    public static final List<Preset> PRESETS = new ArrayList<>();

    static {
        PRESETS.add(new Preset("system", "System", color("#111816"), color("#1A2420"), color("#648B72"), color("#A7C0AE"), Motif.SOLAR_TURTLE, false));
        PRESETS.add(new Preset("light", "Light", color("#F1F3EE"), color("#E2E8E0"), color("#426B52"), color("#698D76"), Motif.SOLAR_TURTLE, true));
        PRESETS.add(new Preset("dark", "Dark", color("#111816"), color("#1A2420"), color("#648B72"), color("#A7C0AE"), Motif.SOLAR_TURTLE, false));
        PRESETS.add(new Preset("liquid_glass", "Liquid Glass", color("#101B32"), color("#070C18"), color("#68D6EA"), color("#D4F8FF"), Motif.SOLAR_TURTLE, false));
        PRESETS.add(new Preset("reward_blood_moon", "Blood Moon", color("#100D20"), color("#351326"), color("#A8233B"), color("#F06B63"), Motif.BLOOD_MOON, false));
        PRESETS.add(new Preset("reward_halloween_king", "Halloween King", color("#140E20"), color("#35172A"), color("#A94719"), color("#F1A447"), Motif.PUMPKIN_CROWN, false));
        PRESETS.add(new Preset("reward_christmas", "Christmas", color("#081B1D"), color("#123A32"), color("#17684D"), color("#E4C773"), Motif.EVERGREEN, false));
        PRESETS.add(new Preset("reward_solar_turtle", "Solar Turtle", color("#171626"), color("#38261C"), color("#8A5A13"), color("#FFD15C"), Motif.SOLAR_TURTLE, false));
        PRESETS.add(new Preset("reward_nine_powers", "Nine Powers", color("#1C1024"), color("#401936"), color("#853052"), color("#F18AB5"), Motif.NINE_PETALS, false));
        PRESETS.add(new Preset("reward_evil_slayer", "Evil Slayer", color("#160D1B"), color("#3A1524"), color("#8D2635"), color("#F07145"), Motif.EVIL_SLAYER, false));
        PRESETS.add(new Preset("reward_festival_of_lights", "Festival of Lights", color("#1A1221"), color("#47271D"), color("#98501B"), color("#FFD66E"), Motif.DIYA, false));
        PRESETS.add(new Preset("reward_sea_guardian", "Sea Guardian", color("#071722"), color("#10394B"), color("#125D78"), color("#59D5D0"), Motif.SEA_GUARDIAN, false));
        PRESETS.add(new Preset("reward_final_countdown", "Final Countdown", color("#0C1026"), color("#20264C"), color("#4C438F"), color("#F1C56E"), Motif.COUNTDOWN, false));
        PRESETS.add(new Preset("reward_anniversary", "Anniversary Celebration", color("#0C1027"), color("#29152F"), color("#A987DB"), color("#F2CD73"), Motif.COUNTDOWN, false));
    }

    private static final Map<String, Preset> BY_KEY = new LinkedHashMap<>();

    static {
        for (Preset p : PRESETS) {
            BY_KEY.put(p.key, p);
        }
    }

    // Static R references keep every generated backdrop in release APKs when resource shrinking
    // is enabled. A getIdentifier("theme_bg_$key") lookup works in debug, but the shrinker can't
    // prove those string-based assets are used and can silently remove them from release builds.
    private static final Map<String, Integer> THEME_WALLPAPER_RESOURCES = new HashMap<>();

    static {
        THEME_WALLPAPER_RESOURCES.put("light", R.drawable.theme_bg_light);
        THEME_WALLPAPER_RESOURCES.put("dark", R.drawable.theme_bg_dark);
        THEME_WALLPAPER_RESOURCES.put("liquid_glass", R.drawable.theme_bg_liquid_glass);
        THEME_WALLPAPER_RESOURCES.put("reward_blood_moon", R.drawable.theme_bg_reward_blood_moon);
        THEME_WALLPAPER_RESOURCES.put("reward_halloween_king", R.drawable.theme_bg_reward_halloween_king);
        THEME_WALLPAPER_RESOURCES.put("reward_christmas", R.drawable.theme_bg_reward_christmas);
        THEME_WALLPAPER_RESOURCES.put("reward_solar_turtle", R.drawable.theme_bg_reward_solar_turtle);
        THEME_WALLPAPER_RESOURCES.put("reward_nine_powers", R.drawable.theme_bg_reward_nine_powers);
        THEME_WALLPAPER_RESOURCES.put("reward_evil_slayer", R.drawable.theme_bg_reward_evil_slayer);
        THEME_WALLPAPER_RESOURCES.put("reward_festival_of_lights", R.drawable.theme_bg_reward_festival_of_lights);
        THEME_WALLPAPER_RESOURCES.put("reward_sea_guardian", R.drawable.theme_bg_reward_sea_guardian);
        THEME_WALLPAPER_RESOURCES.put("reward_final_countdown", R.drawable.theme_bg_reward_final_countdown);
        THEME_WALLPAPER_RESOURCES.put("reward_anniversary", R.drawable.theme_bg_reward_anniversary);
    }

    public static List<Preset> availableThemes(Context context) {
        return PRESETS;
    }

    public static Preset current(Context context) {
        String requestedKey = context == null ? "dark" : UiPreferences.getLauncherThemeKey(context);
        Preset preset = BY_KEY.get(requestedKey);
        if (preset == null) {
            preset = BY_KEY.get("dark");
        }
        if ("system".equals(preset.key) && context != null) {
            int night = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            return night == Configuration.UI_MODE_NIGHT_YES ? BY_KEY.get("dark") : BY_KEY.get("light");
        }
        return preset;
    }

    /** Apply theme text, icon and control colors without replacing a custom dialog surface. */
    public static void applyPaletteToDialog(View view) {
        applyTextAndIconPalette(view, current(view.getContext()));
    }

    /**
     * Applies the selected palette and its matching background image to the view tree.
     *
     * Fragment screens hosted by the launcher activity must keep their root transparent:
     * the activity's persistent background_view is behind the fragment container, and an
     * opaque gradient on every fragment root would hide the selected wallpaper.
     */
    public static void applyToView(View view) {
        applyToView(view, false);
    }

    public static void applyToView(View view, boolean revealHostWallpaper) {
        Preset preset = current(view.getContext());
        boolean hasWallpaperView = view.getRootView().findViewById(R.id.background_view) != null;
        view.setBackground((revealHostWallpaper || ("liquid_glass".equals(preset.key) && hasWallpaperView))
                ? new ColorDrawable(Color.TRANSPARENT)
                : new ThemeBackdropDrawable(preset));
        applyTextAndIconPalette(view, preset);

        float density = view.getResources().getDisplayMetrics().density;
        int stroke = Math.max(1, (int) density);
        View bgHost = view.getRootView().findViewById(R.id.background_view);
        if (bgHost instanceof ImageView) {
            ImageView backgroundView = (ImageView) bgHost;
            // Keep a generated, theme-specific wallpaper behind the launcher. The keyed tag
            // identifies our own last drawable so changing themes refreshes it while a user's
            // imported wallpaper remains untouched.
            Drawable image = backgroundView.getDrawable();
            Object previousThemeImage = backgroundView.getTag(R.id.launcher_theme_wallpaper_drawable);
            boolean isManagedThemeImage = image != null && image == previousThemeImage;
            backgroundView.setBackground(new ThemeBackdropDrawable(preset));
            if (image == null || image instanceof ColorDrawable || image instanceof ThemeBackdropDrawable || isManagedThemeImage) {
                Integer drawableId = THEME_WALLPAPER_RESOURCES.get(preset.key);
                Drawable wallpaper = drawableId != null ? view.getContext().getDrawable(drawableId) : new ThemeBackdropDrawable(preset);
                backgroundView.setImageDrawable(wallpaper);
                backgroundView.setTag(R.id.launcher_theme_wallpaper_drawable, wallpaper);
                // Theme art should read at full strength.
                backgroundView.setAlpha(1f);
            }
            backgroundView.setImageAlpha(255);
            if (Build.VERSION.SDK_INT >= 31) {
                backgroundView.setRenderEffect(null);
            }
        }
        View sidebarPanel = findOptionalView(view, "sidebar_panel");
        if (sidebarPanel != null) sidebarPanel.setBackground(surfaceDrawable(preset, density, 0.90f, view.getContext()));
        View topLayout = findOptionalView(view, "top_layout");
        if (topLayout != null) topLayout.setBackground(surfaceDrawable(preset, density, 0.90f, view.getContext()));
        // Crash diagnostics are a first-class launcher destination too.
        View crashCard = findOptionalView(view, "crash_card");
        if (crashCard != null) crashCard.setBackground(surfaceDrawable(preset, density, 0.90f, view.getContext()));
        View appTitle = findOptionalView(view, "app_title_text");
        if (appTitle instanceof TextView) ((TextView) appTitle).setTextColor(preset.textPrimary);
        for (String name : new String[]{"download_button", "setting_button"}) {
            View v = findOptionalView(view, name);
            if (v instanceof ImageView) ((ImageView) v).setImageTintList(ColorStateList.valueOf(preset.accent));
        }
        for (String name : new String[]{
                "sidebar_home_button", "sidebar_downloads_button",
                "sidebar_library_button", "sidebar_friends_button", "sidebar_tools_button",
                "sidebar_run_jar_button", "sidebar_import_modpack_button",
                "sidebar_share_logs_button", "sidebar_settings_button",
                "sidebar_about_button", "sidebar_help_button",
        }) {
            View item = findOptionalView(view, name);
            if (item != null) {
                if (item.isSelected() && "liquid_glass".equals(preset.key)) {
                    item.setBackground(surfaceDrawable(preset, density, .9f, view.getContext()));
                } else if (item.isSelected()) {
                    GradientDrawable g = new GradientDrawable();
                    g.setShape(GradientDrawable.RECTANGLE);
                    g.setCornerRadius(16f * density);
                    g.setColor(alpha(preset.accent, 28));
                    g.setStroke(stroke, alpha(preset.highlight, 104));
                    item.setBackground(g);
                } else {
                    GradientDrawable g = new GradientDrawable();
                    g.setShape(GradientDrawable.RECTANGLE);
                    g.setCornerRadius(16f * density);
                    g.setColor(Color.TRANSPARENT);
                    item.setBackground(g);
                }
            }
        }
        for (String name : new String[]{
                "top_bar_logo_button", "top_bar_storage_button", "top_bar_download_button",
                "top_bar_tasks_button", "top_bar_music_button", "top_bar_cursor_button",
                "top_bar_ai_button", "top_bar_settings_button", "top_bar_account_chip",
        }) {
            View v = findOptionalView(view, name);
            if (v != null) v.setBackground(surfaceDrawable(preset, density, .78f, view.getContext()));
        }
        View launcherMainPanel = findOptionalView(view, "launcher_main_panel");
        if (launcherMainPanel != null) launcherMainPanel.setBackgroundColor(Color.TRANSPARENT);
        View homeTopBar = findOptionalView(view, "home_top_bar");
        if (homeTopBar != null) {
            if ("liquid_glass".equals(preset.key)) {
                homeTopBar.setBackground(surfaceDrawable(preset, density, .88f, view.getContext()));
            } else {
                GradientDrawable g = new GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        new int[]{blend(preset.surface, preset.accent, .18f), blend(preset.surfaceElevated, preset.accent, .24f)});
                g.setCornerRadius(26f * density);
                g.setStroke(stroke, alpha(preset.highlight, 90));
                homeTopBar.setBackground(g);
            }
        }
        View launcherFooter = findOptionalView(view, "launcher_footer");
        if (launcherFooter != null) launcherFooter.setBackground(surfaceDrawable(preset, density, .88f, view.getContext()));
        View playLayout = findOptionalView(view, "play_layout");
        if (playLayout != null) playLayout.setBackground(surfaceDrawable(preset, density, .90f, view.getContext()));
        for (String name : new String[]{"stats_card", "terracotta_button", "last_log_card", "version", "manager_profile_button"}) {
            View v = findOptionalView(view, name);
            if (v != null) v.setBackground(surfaceDrawable(preset, density, .90f, view.getContext()));
        }
        View playButton = findOptionalView(view, "play_button");
        if (playButton != null) {
            if ("liquid_glass".equals(preset.key)) {
                playButton.setBackground(surfaceDrawable(preset, density, .96f, view.getContext()));
            } else {
                GradientDrawable g = new GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        new int[]{preset.accent, blend(preset.accent, preset.highlight, .3f)});
                g.setCornerRadius(18f * density);
                g.setStroke(stroke, alpha(preset.highlight, 104));
                playButton.setBackground(g);
            }
            if (playButton instanceof TextView) {
                ((TextView) playButton).setTextColor("liquid_glass".equals(preset.key) ? preset.textPrimary : preset.onAccent);
            }
        }
    }

    private static Drawable surfaceDrawable(Preset preset, float density, float opacity, Context context) {
        if ("liquid_glass".equals(preset.key)) {
            return new LiquidGlassSurfaceDrawable(density, opacity, preset.surface, preset.accent, preset.highlight);
        }
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{alpha(preset.surface, (int) (255 * opacity)), alpha(preset.surfaceElevated, (int) (255 * opacity))});
        g.setCornerRadius(16f * density);
        g.setStroke(Math.max(1, (int) density), preset.border);
        return g;
    }

    private static void applyTextAndIconPalette(View root, Preset preset) {
        Context context = root.getContext();
        Set<Integer> primaryText = colorResources(context,
                "turtle_text_primary", "turtle_primary_text", "new_text_primary", "new_input_text",
                "menu_bar_text", "black_or_white", "turtle_icon_color", "miuix_on_primary",
                "miuix_on_secondary", "miuix_on_background", "miuix_on_surface",
                "new_button_secondary_text");
        Set<Integer> secondaryText = colorResources(context,
                "turtle_text_secondary", "turtle_text_muted", "new_text_secondary", "new_text_muted",
                "new_text_disabled", "turtle_text_disabled", "new_nav_inactive_icon",
                "miuix_on_surface_variant_summary", "miuix_on_secondary_variant",
                "miuix_on_secondary_container", "miuix_on_background_variant");
        Set<Integer> accents = colorResources(context,
                "accent_primary", "palette_primary", "settings_category", "button_background",
                "menu_progress", "turtle_accent", "turtle_accent_bright", "turtle_accent_glow",
                "turtle_text_terminal", "launch_button_color", "new_primary_blue",
                "new_primary_blue_hover", "new_primary_blue_pressed", "new_primary_blue_glow",
                "new_button_primary_background", "new_nav_active_icon", "new_input_focus_border",
                "new_version_card_selected_border", "new_border_selected", "turtle_border_focus",
                "icon_tint", "file_icon_tint",
                "miuix_primary", "miuix_primary_variant");
        Set<Integer> highlights = colorResources(context,
                "palette_secondary", "accent_cyan", "turtle_accent_dim", "new_cyan_accent",
                "new_cyan_accent_hover", "new_cyan_accent_pressed", "miuix_secondary");
        Set<Integer> surfaces = colorResources(context,
                "background_menu_element", "bg_card", "turtle_surface",
                "turtle_surface_variant", "turtle_bg_elevated", "new_background_secondary",
                "new_background_cards_panels", "new_background_elevated_cards", "new_input_background",
                "new_version_card_background", "new_button_secondary_background", "dialog_background",
                "panel_translucent", "miuix_secondary",
                "miuix_secondary_variant", "miuix_secondary_container", "miuix_surface",
                "miuix_surface_variant", "miuix_surface_container", "miuix_surface_container_highest");
        Set<Integer> backgrounds = colorResources(context,
                "background_app", "background_app_error", "bg_deep", "turtle_bg_surface",
                "turtle_bg_sidebar", "new_background_main", "miuix_background");
        Set<Integer> topSurfaces = colorResources(context,
                "background_menu_top", "background_menu_top_error", "turtle_bg_navbar",
                "new_background_sidebar_topbar", "miuix_secondary_variant");
        Set<Integer> borders = colorResources(context,
                "turtle_divider", "turtle_border_subtle", "turtle_border_default", "turtle_stroke",
                "new_border_default", "new_border_hover", "new_input_border", "new_version_card_border",
                "miuix_outline", "miuix_divider_line");

        Map<Integer, Integer> roleMap = new HashMap<>();
        // Include every palette we may already have written into this live view tree. Reapplying
        // after a theme switch must be idempotent.
        Set<Integer> oldPrimary = new HashSet<>();
        Set<Integer> oldSecondary = new HashSet<>();
        Set<Integer> oldAccents = new HashSet<>();
        Set<Integer> oldHighlights = new HashSet<>();
        Set<Integer> oldSurfaces = new HashSet<>();
        Set<Integer> oldBackgrounds = new HashSet<>();
        Set<Integer> oldBorders = new HashSet<>();
        for (Preset p : PRESETS) {
            oldPrimary.add(p.textPrimary);
            oldSecondary.add(p.textSecondary);
            oldAccents.add(p.accent);
            oldHighlights.add(p.highlight);
            oldSurfaces.add(p.surface);
            oldSurfaces.add(p.surfaceElevated);
            oldBackgrounds.add(p.top);
            oldBackgrounds.add(p.bottom);
            oldBorders.add(p.border);
        }
        mapRole(roleMap, primaryText, oldPrimary, preset.textPrimary);
        mapRole(roleMap, secondaryText, oldSecondary, preset.textSecondary);
        mapRole(roleMap, accents, oldAccents, preset.accent);
        mapRole(roleMap, highlights, oldHighlights, preset.highlight);
        mapRole(roleMap, surfaces, oldSurfaces, preset.surfaceElevated);
        mapRole(roleMap, backgrounds, oldBackgrounds, preset.top);
        mapRole(roleMap, topSurfaces, oldSurfaces, preset.surface);
        mapRole(roleMap, borders, oldBorders, preset.border);
        mapDirect(roleMap, colorResources(context, "background_item_selected", "background_sponsor_advanced", "new_cyan_glow"), alpha(preset.highlight, 44));
        mapDirect(roleMap, colorResources(context, "background_ripple_effect", "turtle_accent_ripple", "launch_button_ripple",
                "background_sponsor_intermediate", "text_background_fill"), alpha(preset.accent, 44));
        mapDirect(roleMap, colorResources(context, "background_item_disabled"), alpha(preset.surface, 56));
        mapDirect(roleMap, colorResources(context, "background_overlay", "turtle_overlay_scrim", "game_panel_overlay"), alpha(preset.top, 150));
        for (Integer c : colorResources(context, "turtle_text_on_accent", "new_button_primary_text", "miuix_on_primary")) {
            roleMap.put(c, preset.onAccent);
        }

        visitPalette(root, preset, roleMap, context);
    }

    private static void mapRole(Map<Integer, Integer> roleMap, Set<Integer> colors, Set<Integer> oldColors, int replacement) {
        for (Integer c : colors) roleMap.put(c, replacement);
        for (Integer c : oldColors) roleMap.put(c, replacement);
    }

    private static void mapDirect(Map<Integer, Integer> roleMap, Set<Integer> colors, int replacement) {
        for (Integer c : colors) roleMap.put(c, replacement);
    }

    private static Integer remapColor(Map<Integer, Integer> roleMap, Preset preset, int color) {
        Integer mapped = roleMap.get(color);
        if (mapped != null) {
            return mapped;
        }
        // Plain black/white/neutral grays are common inline XML colors; make those
        // follow every preset too, while leaving semantic red/green indicators intact.
        int red = Color.red(color);
        int green = Color.green(color);
        int blue = Color.blue(color);
        int spread = Math.max(red, Math.max(green, blue)) - Math.min(red, Math.min(green, blue));
        if (spread <= 18) {
            int lightness = (red + green + blue) / 3;
            return (lightness < 52 || lightness > 218) ? preset.textPrimary : preset.textSecondary;
        }
        return null;
    }

    private static void visitPalette(View node, Preset preset, Map<Integer, Integer> roleMap, Context context) {
        String resourceName = "";
        if (node.getId() != View.NO_ID) {
            try {
                resourceName = node.getResources().getResourceEntryName(node.getId()).toLowerCase();
            } catch (Exception ignored) {
                resourceName = "";
            }
        }
        if (node instanceof TextView) {
            Integer mapped = remapColor(roleMap, preset, ((TextView) node).getCurrentTextColor());
            if (mapped != null) {
                ((TextView) node).setTextColor(mapped);
            }
            if (node instanceof Button) {
                ((Button) node).setBackgroundTintList(ColorStateList.valueOf(preset.accent));
                ((TextView) node).setTextColor(preset.onAccent);
            }
        }
        if (node instanceof ImageView) {
            ImageView iv = (ImageView) node;
            if (iv.getImageTintList() != null) {
                Integer mapped = remapColor(roleMap, preset, iv.getImageTintList().getDefaultColor());
                if (mapped != null) {
                    iv.setImageTintList(ColorStateList.valueOf(mapped));
                }
            }
        }
        if (node instanceof ProgressBar) {
            ProgressBar pb = (ProgressBar) node;
            pb.setIndeterminateTintList(ColorStateList.valueOf(preset.accent));
            pb.setProgressTintList(ColorStateList.valueOf(preset.accent));
            pb.setProgressBackgroundTintList(ColorStateList.valueOf(alpha(preset.accent, 48)));
        }
        if (node instanceof CompoundButton) {
            ((CompoundButton) node).setButtonTintList(ColorStateList.valueOf(preset.accent));
        }

        // Background tints use only semantic background roles. The neutral-color text
        // heuristic is intentionally excluded here so a light gray card never becomes the
        // theme's pale text color and destroys contrast.
        if (node.getBackgroundTintList() != null) {
            Integer mapped = roleMap.get(node.getBackgroundTintList().getDefaultColor());
            if (mapped != null) {
                node.setBackgroundTintList(ColorStateList.valueOf(mapped));
            }
        }
        Drawable bg = node.getBackground();
        if (bg instanceof ColorDrawable) {
            Integer mapped = roleMap.get(((ColorDrawable) bg).getColor());
            if (mapped != null) {
                ((ColorDrawable) bg).setColor(mapped);
            }
        } else if (bg instanceof GradientDrawable) {
            GradientDrawable gd = (GradientDrawable) bg;
            if (gd.getColor() != null) {
                Integer mapped = roleMap.get(gd.getColor().getDefaultColor());
                if (mapped != null) {
                    gd.setColor(mapped);
                }
            }
        }
        String[] surfaceNames = "liquid_glass".equals(preset.key)
                ? new String[]{"card", "panel", "section", "surface", "category"}
                : new String[]{"card", "panel", "row", "item", "chip", "section", "surface", "category"};
        boolean isSurface = node instanceof ViewGroup;
        if (isSurface) {
            for (String s : surfaceNames) {
                if (resourceName.contains(s)) {
                    isSurface = true;
                    break;
                }
                isSurface = false;
            }
        }
        if (isSurface && node instanceof ViewGroup) {
            if ("liquid_glass".equals(preset.key)) {
                node.setBackgroundTintList(null);
                node.setBackground(surfaceDrawable(preset, node.getResources().getDisplayMetrics().density, .78f, context));
            } else {
                node.setBackgroundTintList(ColorStateList.valueOf(
                        node.isSelected() ? alpha(preset.accent, 44) : preset.surface));
            }
        }
        if (node instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) node;
            for (int i = 0; i < group.getChildCount(); i++) {
                visitPalette(group.getChildAt(i), preset, roleMap, context);
            }
        }
    }

    private static Set<Integer> colorResources(Context context, String... names) {
        Set<Integer> out = new HashSet<>();
        for (String name : names) {
            int id = context.getResources().getIdentifier(name, "color", context.getPackageName());
            if (id == 0) {
                continue;
            }
            try {
                out.add(context.getResources().getColor(id, context.getTheme()));
            } catch (Exception ignored) {
                // missing color resources are simply skipped
            }
        }
        return out;
    }

    private static View findOptionalView(View root, String name) {
        int id = root.getResources().getIdentifier(name, "id", root.getContext().getPackageName());
        return id == 0 ? null : root.findViewById(id);
    }

    private static int color(String value) {
        return Color.parseColor(value);
    }

    /** Choose black or white using WCAG relative luminance rather than an approximate brightness cutoff. */
    public static int readableForeground(int background) {
        return contrastRatio(Color.BLACK, background) >= contrastRatio(Color.WHITE, background) ? Color.BLACK : Color.WHITE;
    }

    private static double contrastRatio(int first, int second) {
        double firstLuminance = relativeLuminance(first);
        double secondLuminance = relativeLuminance(second);
        double lighter = Math.max(firstLuminance, secondLuminance);
        double darker = Math.min(firstLuminance, secondLuminance);
        return (lighter + .05) / (darker + .05);
    }

    private static double relativeLuminance(int color) {
        return .2126 * linearChannel(Color.red(color)) + .7152 * linearChannel(Color.green(color)) + .0722 * linearChannel(Color.blue(color));
    }

    private static double linearChannel(int channel) {
        double value = channel / 255.0;
        return value <= .04045 ? value / 12.92 : Math.pow((value + .055) / 1.055, 2.4);
    }

    public static int alpha(int color, int value) {
        return Color.argb(value, Color.red(color), Color.green(color), Color.blue(color));
    }

    public static int blend(int a, int b, float amount) {
        return Color.rgb(
                (int) (Color.red(a) * (1f - amount) + Color.red(b) * amount),
                (int) (Color.green(a) * (1f - amount) + Color.green(b) * amount),
                (int) (Color.blue(a) * (1f - amount) + Color.blue(b) * amount));
    }

    private static int softenTone(int source, float amount) {
        int gray = (int) (Color.red(source) * .2126f + Color.green(source) * .7152f + Color.blue(source) * .0722f);
        return blend(source, Color.rgb(gray, gray, gray), amount);
    }

    /** Palette-matched gradient base beneath each separate theme wallpaper image. */
    private static final class ThemeBackdropDrawable extends Drawable {
        private final Preset theme;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private LinearGradient gradient;
        private RadialGradient glow;
        private LinearGradient vignette;
        private int drawableAlpha = 255;
        private ColorFilter filter;

        ThemeBackdropDrawable(Preset theme) {
            this.theme = theme;
        }

        @Override
        protected void onBoundsChange(Rect bounds) {
            super.onBoundsChange(bounds);
            float width = Math.max(1f, bounds.width());
            float height = Math.max(1f, bounds.height());
            gradient = new LinearGradient(0f, 0f, width, height, theme.top, theme.bottom, Shader.TileMode.CLAMP);
            glow = new RadialGradient(
                    width * .76f, height * .58f, Math.min(width, height) * .72f,
                    new int[]{
                            alpha(theme.highlight, 42),
                            alpha(theme.accent, 22),
                            Color.TRANSPARENT,
                    },
                    new float[]{0f, .48f, 1f}, Shader.TileMode.CLAMP);
            vignette = new LinearGradient(
                    0f, height * .48f, 0f, height,
                    new int[]{Color.TRANSPARENT, alpha(theme.top, 82)},
                    new float[]{0f, 1f}, Shader.TileMode.CLAMP);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            if (bounds.isEmpty()) return;
            int save = canvas.save();
            canvas.translate(bounds.left, bounds.top);
            float width = bounds.width();
            float height = bounds.height();
            paint.setColorFilter(filter);
            paint.setAlpha(drawableAlpha);
            paint.setShader(gradient);
            canvas.drawRect(0f, 0f, width, height, paint);
            paint.setShader(glow);
            canvas.drawRect(0f, 0f, width, height, paint);
            paint.setShader(vignette);
            canvas.drawRect(0f, height * .48f, width, height, paint);
            paint.setShader(null);
            canvas.restoreToCount(save);
        }

        @Override
        public void setAlpha(int alpha) {
            drawableAlpha = Math.max(0, Math.min(255, alpha));
            invalidateSelf();
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            filter = colorFilter;
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    /**
     * Translucent glass surface for the liquid_glass preset. The source renders this
     * with an AGSL shader on API 33+ non-low-RAM devices; this port uses the same
     * translucent gradient + highlight stroke fallback the source uses elsewhere.
     */
    private static final class LiquidGlassSurfaceDrawable extends Drawable {
        private final float density;
        private final float opacity;
        private final int baseColor;
        private final int accentColor;
        private final int highlightColor;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private LinearGradient gradient;
        private int drawableAlpha = 255;
        private ColorFilter filter;

        LiquidGlassSurfaceDrawable(float density, float opacity, int baseColor, int accentColor, int highlightColor) {
            this.density = density;
            this.opacity = opacity;
            this.baseColor = baseColor;
            this.accentColor = accentColor;
            this.highlightColor = highlightColor;
        }

        @Override
        protected void onBoundsChange(Rect bounds) {
            super.onBoundsChange(bounds);
            float width = Math.max(1f, bounds.width());
            float height = Math.max(1f, bounds.height());
            int a = (int) (255 * opacity);
            gradient = new LinearGradient(0f, 0f, width, height,
                    new int[]{alpha(baseColor, a), alpha(accentColor, Math.min(255, a / 2))},
                    new float[]{0f, 1f}, Shader.TileMode.CLAMP);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            if (bounds.isEmpty()) return;
            paint.setColorFilter(filter);
            paint.setAlpha(drawableAlpha);
            paint.setShader(gradient);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawRoundRect(bounds.left, bounds.top, bounds.right, bounds.bottom, 16f * density, 16f * density, paint);
            paint.setShader(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, density));
            paint.setColor(alpha(highlightColor, 110));
            canvas.drawRoundRect(bounds.left, bounds.top, bounds.right, bounds.bottom, 16f * density, 16f * density, paint);
            paint.setStyle(Paint.Style.FILL);
        }

        @Override
        public void setAlpha(int alpha) {
            drawableAlpha = Math.max(0, Math.min(255, alpha));
            invalidateSelf();
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            filter = colorFilter;
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
