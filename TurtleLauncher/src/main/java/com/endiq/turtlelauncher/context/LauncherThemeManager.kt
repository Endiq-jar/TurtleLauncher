package com.endiq.turtlelauncher.context

import android.content.Context
import android.content.res.Configuration
import android.app.ActivityManager
import android.os.Build
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.content.res.ColorStateList
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.feature.rewards.RedeemApi
import com.endiq.turtlelauncher.setting.AllSettings
import kotlin.math.min

/** Dark, reward-inspired launcher skins. Stable values are saved in launcherTheme. */
object LauncherThemeManager {
    enum class Motif {
        BLOOD_MOON, PUMPKIN_CROWN, EVERGREEN, SOLAR_TURTLE, NINE_PETALS,
        EVIL_SLAYER, DIYA, SEA_GUARDIAN, COUNTDOWN,
    }

    data class Preset(
        val key: String,
        val title: String,
        private val rawTop: Int,
        private val rawBottom: Int,
        private val rawAccent: Int,
        private val rawHighlight: Int,
        val motif: Motif,
        val light: Boolean = false,
    ) {
        // Pull the campaign colors toward soft neutral surfaces so long sessions are calmer.
        val top: Int get() = if (light) blend(rawTop, color("#EFF2ED"), .12f) else blend(rawTop, color("#303833"), .58f)
        val bottom: Int get() = if (light) blend(rawBottom, color("#E1E7E0"), .12f) else blend(rawBottom, color("#343C37"), .46f)
        val accent: Int get() = softenTone(rawAccent, .46f)
        val highlight: Int get() = softenTone(rawHighlight, .50f)
        val textPrimary: Int get() = if (light) color("#354039") else color("#E1E7E2")
        val textSecondary: Int get() = if (light) color("#59645C") else color("#B0BBB3")
        val surface: Int get() = blend(top, bottom, .48f)
        val surfaceElevated: Int get() = blend(top, bottom, .70f)
        val border: Int get() = alpha(highlight, if (light) 64 else 82)
        val onAccent: Int get() = readableForeground(accent)
    }

    /** Every saved selector value has a concrete palette; no selection falls back to a no-op. */
    val presets = listOf(
        Preset("system", "System", color("#111816"), color("#1A2420"), color("#648B72"), color("#A7C0AE"), Motif.SOLAR_TURTLE),
        Preset("light", "Light", color("#F1F3EE"), color("#E2E8E0"), color("#426B52"), color("#698D76"), Motif.SOLAR_TURTLE, light = true),
        Preset("dark", "Dark", color("#111816"), color("#1A2420"), color("#648B72"), color("#A7C0AE"), Motif.SOLAR_TURTLE),
        Preset("liquid_glass", "Liquid Glass", color("#101B32"), color("#070C18"), color("#68D6EA"), color("#D4F8FF"), Motif.SOLAR_TURTLE),
        Preset("reward_blood_moon", "Blood Moon", color("#100D20"), color("#351326"), color("#A8233B"), color("#F06B63"), Motif.BLOOD_MOON),
        Preset("reward_halloween_king", "Halloween King", color("#140E20"), color("#35172A"), color("#A94719"), color("#F1A447"), Motif.PUMPKIN_CROWN),
        Preset("reward_christmas", "Christmas", color("#081B1D"), color("#123A32"), color("#17684D"), color("#E4C773"), Motif.EVERGREEN),
        Preset("reward_solar_turtle", "Solar Turtle", color("#171626"), color("#38261C"), color("#8A5A13"), color("#FFD15C"), Motif.SOLAR_TURTLE),
        Preset("reward_nine_powers", "Nine Powers", color("#1C1024"), color("#401936"), color("#853052"), color("#F18AB5"), Motif.NINE_PETALS),
        Preset("reward_evil_slayer", "Evil Slayer", color("#160D1B"), color("#3A1524"), color("#8D2635"), color("#F07145"), Motif.EVIL_SLAYER),
        Preset("reward_festival_of_lights", "Festival of Lights", color("#1A1221"), color("#47271D"), color("#98501B"), color("#FFD66E"), Motif.DIYA),
        Preset("reward_sea_guardian", "Sea Guardian", color("#071722"), color("#10394B"), color("#125D78"), color("#59D5D0"), Motif.SEA_GUARDIAN),
        Preset("reward_final_countdown", "Final Countdown", color("#0C1026"), color("#20264C"), color("#4C438F"), color("#F1C56E"), Motif.COUNTDOWN),
        Preset("reward_anniversary", "Anniversary Celebration", color("#0C1027"), color("#29152F"), color("#A987DB"), color("#F2CD73"), Motif.COUNTDOWN),
    )
    private val byKey = presets.associateBy { it.key }

    // Static R references keep every generated backdrop in release APKs when resource shrinking
    // is enabled. A getIdentifier("theme_bg_$key") lookup works in debug, but the shrinker can't
    // prove those string-based assets are used and can silently remove them from release builds.
    private val themeWallpaperResources = mapOf(
        "light" to R.drawable.theme_bg_light,
        "dark" to R.drawable.theme_bg_dark,
        "liquid_glass" to R.drawable.theme_bg_liquid_glass,
        "reward_blood_moon" to R.drawable.theme_bg_reward_blood_moon,
        "reward_halloween_king" to R.drawable.theme_bg_reward_halloween_king,
        "reward_christmas" to R.drawable.theme_bg_reward_christmas,
        "reward_solar_turtle" to R.drawable.theme_bg_reward_solar_turtle,
        "reward_nine_powers" to R.drawable.theme_bg_reward_nine_powers,
        "reward_evil_slayer" to R.drawable.theme_bg_reward_evil_slayer,
        "reward_festival_of_lights" to R.drawable.theme_bg_reward_festival_of_lights,
        "reward_sea_guardian" to R.drawable.theme_bg_reward_sea_guardian,
        "reward_final_countdown" to R.drawable.theme_bg_reward_final_countdown,
        "reward_anniversary" to R.drawable.theme_bg_reward_anniversary,
    )

    private val freeThemeKeys = setOf("system", "light", "dark", "liquid_glass")

    fun availableThemes(context: Context): List<Preset> = presets.filter { preset ->
        preset.key in freeThemeKeys || RedeemApi.ownsTheme(context, preset.key)
    }

    fun current(context: Context? = null): Preset {
        val requestedKey = runCatching { AllSettings.launcherTheme.getValue() }.getOrDefault("dark")
        val isAvailable = requestedKey in freeThemeKeys ||
            (context != null && RedeemApi.ownsTheme(context, requestedKey))
        val key = if (isAvailable) requestedKey else "dark"
        if (key == "system" && context != null) {
            val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            return byKey.getValue(if (night == Configuration.UI_MODE_NIGHT_YES) "dark" else "light")
        }
        return byKey[key] ?: byKey.getValue("dark")
    }

    /** Apply theme text, icon and control colors without replacing a custom dialog surface. */
    fun applyPaletteToDialog(view: View) {
        applyTextAndIconPalette(view, current(view.context))
    }

    /**
     * Applies the selected palette and its matching background image to the view tree.
     *
     * Fragment screens hosted by LauncherActivity must keep their root transparent: the
     * activity's persistent background_view is behind the FragmentContainerView, and an opaque
     * gradient on every fragment root would hide the selected wallpaper on every destination.
     */
    fun applyToView(view: View, revealHostWallpaper: Boolean = false) {
        val preset = current(view.context)
        val hasWallpaperView = view.rootView.findViewById<ImageView>(R.id.background_view) != null
        view.background = if (revealHostWallpaper || (preset.key == "liquid_glass" && hasWallpaperView)) {
            ColorDrawable(Color.TRANSPARENT)
        } else ThemeBackdropDrawable(preset)
        applyTextAndIconPalette(view, preset)

        val density = view.resources.displayMetrics.density
        val stroke = density.toInt().coerceAtLeast(1)
        view.rootView.findViewById<ImageView>(R.id.background_view)?.let { backgroundView ->
            // Keep a generated, theme-specific wallpaper behind the launcher. The keyed tag
            // identifies our own last drawable so changing themes refreshes it while a user's
            // imported wallpaper remains untouched.
            val image = backgroundView.drawable
            val previousThemeImage = backgroundView.getTag(R.id.launcher_theme_wallpaper_drawable)
            val isManagedThemeImage = image != null && image === previousThemeImage
            backgroundView.background = ThemeBackdropDrawable(preset)
            if (image == null || image is ColorDrawable || image is ThemeBackdropDrawable || isManagedThemeImage) {
                val wallpaper = themeWallpaperResources[preset.key]?.let { drawableId ->
                    view.context.getDrawable(drawableId)
                } ?: ThemeBackdropDrawable(preset)
                backgroundView.setImageDrawable(wallpaper)
                backgroundView.setTag(R.id.launcher_theme_wallpaper_drawable, wallpaper)
                // Theme art should read at full strength. The old partial alpha blended a
                // dark/white backing layer over the wallpaper, washing out every preset.
                backgroundView.alpha = 1f
            }
            backgroundView.imageAlpha = 255
            if (Build.VERSION.SDK_INT >= 31) {
                // Keep the wallpaper artwork crisp. Frosted-glass styling belongs on the
                // individual surfaces, never on the full-screen image behind every theme.
                // Also clear any effect left behind when switching away from older builds.
                backgroundView.setRenderEffect(null)
            }
        }
        findOptionalView(view, "sidebar_panel")?.background = surfaceDrawable(preset, density, 0.90f, view.context)
        findOptionalView(view, "top_layout")?.background = surfaceDrawable(preset, density, 0.90f, view.context)
        // Crash diagnostics are a first-class launcher destination too: keep the selected full-
        // screen wallpaper visible and use a theme-aware translucent surface for the log card.
        findOptionalView(view, "crash_card")?.background = surfaceDrawable(preset, density, 0.90f, view.context)
        (findOptionalView(view, "app_title_text") as? TextView)?.setTextColor(preset.textPrimary)
        listOf("download_button", "setting_button").forEach { name ->
            (findOptionalView(view, name) as? ImageView)?.imageTintList = ColorStateList.valueOf(preset.accent)
        }
        listOf(
            "sidebar_home_button", "sidebar_downloads_button",
            "sidebar_library_button", "sidebar_friends_button", "sidebar_tools_button",
            "sidebar_run_jar_button", "sidebar_import_modpack_button",
            "sidebar_share_logs_button", "sidebar_settings_button",
            "sidebar_about_button", "sidebar_help_button",
        ).forEach { name ->
            findOptionalView(view, name)?.let { item ->
                item.background = if (item.isSelected && preset.key == "liquid_glass") {
                    surfaceDrawable(preset, density, .9f, view.context)
                } else if (item.isSelected) GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 16f * density
                    setColor(alpha(preset.accent, 28))
                    setStroke(stroke, alpha(preset.highlight, 104))
                } else GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 16f * density
                    setColor(Color.TRANSPARENT)
                }
            }
        }
        listOf(
            "top_bar_logo_button", "top_bar_storage_button", "top_bar_download_button",
            "top_bar_tasks_button", "top_bar_music_button", "top_bar_cursor_button",
            "top_bar_ai_button", "top_bar_settings_button", "top_bar_account_chip",
        ).forEach { name -> findOptionalView(view, name)?.background = surfaceDrawable(preset, density, .78f, view.context) }
        findOptionalView(view, "launcher_main_panel")?.setBackgroundColor(Color.TRANSPARENT)
        view.findViewById<View>(R.id.home_top_bar)?.background = if (preset.key == "liquid_glass") {
            surfaceDrawable(preset, density, .88f, view.context)
        } else GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(blend(preset.surface, preset.accent, .18f), blend(preset.surfaceElevated, preset.accent, .24f)),
        ).apply {
            cornerRadius = 26f * density
            setStroke(stroke, alpha(preset.highlight, 90))
        }
        view.findViewById<View>(R.id.launcher_footer)?.background = surfaceDrawable(preset, density, .88f, view.context)
        view.findViewById<View>(R.id.play_layout)?.background = surfaceDrawable(preset, density, .90f, view.context)
        listOf(R.id.stats_card, R.id.terracotta_button, R.id.last_log_card, R.id.version, R.id.manager_profile_button)
            .forEach { id -> view.findViewById<View>(id)?.background = surfaceDrawable(preset, density, .90f, view.context) }
        view.findViewById<View>(R.id.play_button)?.apply {
            background = if (preset.key == "liquid_glass") {
                surfaceDrawable(preset, density, .96f, view.context)
            } else GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(preset.accent, blend(preset.accent, preset.highlight, .3f)),
            ).apply {
                cornerRadius = 18f * density
                setStroke(stroke, alpha(preset.highlight, 104))
            }
            if (this is TextView) setTextColor(if (preset.key == "liquid_glass") preset.textPrimary else preset.onAccent)
        }
    }

    private fun surfaceDrawable(preset: Preset, density: Float, opacity: Float, context: Context): Drawable {
        if (preset.key == "liquid_glass") {
            val lowRam = (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.isLowRamDevice ?: true
            val useAgsl = Build.VERSION.SDK_INT >= 33 && !lowRam
            return LiquidGlassSurfaceDrawable(
                density = density,
                opacity = opacity,
                useAgsl = useAgsl,
                baseColor = preset.surface,
                accentColor = preset.accent,
                highlightColor = preset.highlight,
            )
        }
        return GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(alpha(preset.surface, (255 * opacity).toInt()), alpha(preset.surfaceElevated, (255 * opacity).toInt())),
        ).apply {
            cornerRadius = 16f * density
            setStroke((density).toInt().coerceAtLeast(1), preset.border)
        }
    }

    private fun applyTextAndIconPalette(root: View, preset: Preset) {
        val context = root.context
        val primaryText = colorResources(context,
            "turtle_text_primary", "turtle_primary_text", "new_text_primary", "new_input_text",
            "menu_bar_text", "black_or_white", "turtle_icon_color", "miuix_on_primary",
            "miuix_on_secondary", "miuix_on_background", "miuix_on_surface",
            "new_button_secondary_text",
        )
        val secondaryText = colorResources(context,
            "turtle_text_secondary", "turtle_text_muted", "new_text_secondary", "new_text_muted",
            "new_text_disabled", "turtle_text_disabled", "new_nav_inactive_icon",
            "miuix_on_surface_variant_summary", "miuix_on_secondary_variant",
            "miuix_on_secondary_container", "miuix_on_background_variant",
        )
        val accents = colorResources(context,
            "accent_primary", "palette_primary", "settings_category", "button_background",
            "menu_progress", "turtle_accent", "turtle_accent_bright", "turtle_accent_glow",
            "turtle_text_terminal", "launch_button_color", "new_primary_blue",
            "new_primary_blue_hover", "new_primary_blue_pressed", "new_primary_blue_glow",
            "new_button_primary_background", "new_nav_active_icon", "new_input_focus_border",
            "new_version_card_selected_border", "new_border_selected", "turtle_border_focus",
            "icon_tint", "file_icon_tint",
            "miuix_primary", "miuix_primary_variant",
        )
        val highlights = colorResources(context,
            "palette_secondary", "accent_cyan", "turtle_accent_dim", "new_cyan_accent",
            "new_cyan_accent_hover", "new_cyan_accent_pressed", "miuix_secondary",
        )
        val surfaces = colorResources(context,
            "background_menu_element", "bg_card", "turtle_surface",
            "turtle_surface_variant", "turtle_bg_elevated", "new_background_secondary",
            "new_background_cards_panels", "new_background_elevated_cards", "new_input_background",
            "new_version_card_background", "new_button_secondary_background", "dialog_background",
            "panel_translucent", "miuix_secondary",
            "miuix_secondary_variant", "miuix_secondary_container", "miuix_surface",
            "miuix_surface_variant", "miuix_surface_container", "miuix_surface_container_highest",
        )
        val backgrounds = colorResources(context,
            "background_app", "background_app_error", "bg_deep", "turtle_bg_surface",
            "turtle_bg_sidebar", "new_background_main", "miuix_background",
        )
        val topSurfaces = colorResources(context,
            "background_menu_top", "background_menu_top_error", "turtle_bg_navbar",
            "new_background_sidebar_topbar", "miuix_secondary_variant",
        )
        val borders = colorResources(context,
            "turtle_divider", "turtle_border_subtle", "turtle_border_default", "turtle_stroke",
            "new_border_default", "new_border_hover", "new_input_border", "new_version_card_border",
            "miuix_outline", "miuix_divider_line",
        )
        val roleMap = HashMap<Int, Int>()
        fun map(colors: Set<Int>, replacement: Int) = colors.forEach { roleMap[it] = replacement }
        // Include every palette we may already have written into this live view tree. Reapplying
        // after a theme switch must be idempotent: old theme tints cannot be mistaken for neutral
        // text and then painted onto a card background.
        val oldPrimary = presets.map { it.textPrimary }.toSet()
        val oldSecondary = presets.map { it.textSecondary }.toSet()
        val oldAccents = presets.map { it.accent }.toSet()
        val oldHighlights = presets.map { it.highlight }.toSet()
        val oldSurfaces = presets.flatMap { listOf(it.surface, it.surfaceElevated) }.toSet()
        val oldBackgrounds = presets.flatMap { listOf(it.top, it.bottom) }.toSet()
        val oldBorders = presets.map { it.border }.toSet()
        map(primaryText + oldPrimary, preset.textPrimary)
        map(secondaryText + oldSecondary, preset.textSecondary)
        map(accents + oldAccents, preset.accent)
        map(highlights + oldHighlights, preset.highlight)
        map(surfaces + oldSurfaces, preset.surfaceElevated)
        map(backgrounds + oldBackgrounds, preset.top)
        map(topSurfaces + oldSurfaces, preset.surface)
        map(borders + oldBorders, preset.border)
        map(colorResources(context, "background_item_selected", "background_sponsor_advanced", "new_cyan_glow"), alpha(preset.highlight, 44))
        map(colorResources(context, "background_ripple_effect", "turtle_accent_ripple", "launch_button_ripple",
            "background_sponsor_intermediate", "text_background_fill"), alpha(preset.accent, 44))
        map(colorResources(context, "background_item_disabled"), alpha(preset.surface, 56))
        map(colorResources(context, "background_overlay", "turtle_overlay_scrim", "game_panel_overlay"), alpha(preset.top, 150))
        val onAccent = colorResources(context, "turtle_text_on_accent", "new_button_primary_text", "miuix_on_primary")
        onAccent.forEach { roleMap[it] = preset.onAccent }

        fun remap(color: Int): Int? = roleMap[color] ?: run {
            // Plain black/white/neutral grays are common inline XML colors; make those
            // follow every preset too, while leaving semantic red/green indicators intact.
            val red = Color.red(color); val green = Color.green(color); val blue = Color.blue(color)
            val spread = maxOf(red, green, blue) - minOf(red, green, blue)
            if (spread <= 18) {
                val lightness = (red + green + blue) / 3
                if (lightness < 52 || lightness > 218) preset.textPrimary else preset.textSecondary
            } else null
        }

        fun visit(node: View) {
            val resourceName = runCatching {
                if (node.id == View.NO_ID) "" else node.resources.getResourceEntryName(node.id)
            }.getOrDefault("").lowercase()
            if (node is TextView) {
                remap(node.textColors.defaultColor)?.let(node::setTextColor)
                if (node is android.widget.Button) {
                    node.backgroundTintList = ColorStateList.valueOf(preset.accent)
                    node.setTextColor(preset.onAccent)
                }
            }
            if (node is ImageView) {
                node.imageTintList?.defaultColor?.let(::remap)?.let { node.imageTintList = ColorStateList.valueOf(it) }
            }
            if (node is android.widget.ProgressBar) {
                node.indeterminateTintList = ColorStateList.valueOf(preset.accent)
                node.progressTintList = ColorStateList.valueOf(preset.accent)
                node.progressBackgroundTintList = ColorStateList.valueOf(alpha(preset.accent, 48))
            }
            if (node is android.widget.CompoundButton) {
                node.buttonTintList = ColorStateList.valueOf(preset.accent)
            }

            // Background tints use only semantic background roles. The neutral-color text
            // heuristic is intentionally excluded here so a light gray card never becomes the
            // theme's pale text color and destroys contrast.
            node.backgroundTintList?.defaultColor?.let(roleMap::get)?.let {
                node.backgroundTintList = ColorStateList.valueOf(it)
            }
            when (val bg = node.background) {
                is ColorDrawable -> roleMap[bg.color]?.let(bg::setColor)
                is GradientDrawable -> bg.color?.defaultColor?.let(roleMap::get)?.let(bg::setColor)
            }
            val surfaceNames = if (preset.key == "liquid_glass") {
                listOf("card", "panel", "section", "surface", "category")
            } else listOf("card", "panel", "row", "item", "chip", "section", "surface", "category")
            val isSurface = node is ViewGroup && surfaceNames.any(resourceName::contains)
            if (isSurface) {
                if (preset.key == "liquid_glass") {
                    node.backgroundTintList = null
                    node.background = surfaceDrawable(
                        preset,
                        node.resources.displayMetrics.density,
                        .78f,
                        context,
                    )
                } else {
                    node.backgroundTintList = ColorStateList.valueOf(
                        if (node.isSelected) alpha(preset.accent, 44) else preset.surface,
                    )
                }
            }
            if (node is ViewGroup) for (index in 0 until node.childCount) visit(node.getChildAt(index))
        }
        visit(root)
    }

    private fun colorResources(context: Context, vararg names: String): Set<Int> = names.mapNotNull { name ->
        val id = context.resources.getIdentifier(name, "color", context.packageName)
        if (id == 0) null else runCatching { context.resources.getColor(id, context.theme) }.getOrNull()
    }.toSet()

    private fun findOptionalView(root: View, name: String): View? {
        val id = root.resources.getIdentifier(name, "id", root.context.packageName)
        return if (id == 0) null else root.findViewById(id)
    }

    private fun color(value: String) = Color.parseColor(value)

    /** Choose black or white using WCAG relative luminance rather than an approximate brightness cutoff. */
    internal fun readableForeground(background: Int): Int =
        if (contrastRatio(Color.BLACK, background) >= contrastRatio(Color.WHITE, background)) Color.BLACK else Color.WHITE

    private fun contrastRatio(first: Int, second: Int): Double {
        val firstLuminance = relativeLuminance(first)
        val secondLuminance = relativeLuminance(second)
        val lighter = maxOf(firstLuminance, secondLuminance)
        val darker = minOf(firstLuminance, secondLuminance)
        return (lighter + .05) / (darker + .05)
    }

    private fun relativeLuminance(color: Int): Double {
        fun linear(channel: Int): Double {
            val value = channel / 255.0
            return if (value <= .04045) value / 12.92 else Math.pow((value + .055) / 1.055, 2.4)
        }
        return .2126 * linear(Color.red(color)) + .7152 * linear(Color.green(color)) + .0722 * linear(Color.blue(color))
    }

    internal fun alpha(color: Int, value: Int) = Color.argb(value, Color.red(color), Color.green(color), Color.blue(color))
    internal fun blend(a: Int, b: Int, amount: Float): Int = Color.rgb(
        (Color.red(a) * (1f - amount) + Color.red(b) * amount).toInt(),
        (Color.green(a) * (1f - amount) + Color.green(b) * amount).toInt(),
        (Color.blue(a) * (1f - amount) + Color.blue(b) * amount).toInt(),
    )
    private fun softenTone(source: Int, amount: Float): Int {
        val gray = (Color.red(source) * .2126f + Color.green(source) * .7152f + Color.blue(source) * .0722f).toInt()
        return blend(source, Color.rgb(gray, gray, gray), amount)
    }
}

/** Palette-matched gradient base beneath each separate theme wallpaper image. */
private class ThemeBackdropDrawable(private val theme: LauncherThemeManager.Preset) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var gradient: LinearGradient? = null
    private var glow: RadialGradient? = null
    private var vignette: LinearGradient? = null
    private var drawableAlpha = 255
    private var filter: ColorFilter? = null

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        val width = bounds.width().toFloat().coerceAtLeast(1f)
        val height = bounds.height().toFloat().coerceAtLeast(1f)
        gradient = LinearGradient(0f, 0f, width, height, theme.top, theme.bottom, Shader.TileMode.CLAMP)
        glow = RadialGradient(
            width * .76f, height * .58f, min(width, height) * .72f,
            intArrayOf(
                LauncherThemeManager.run { alpha(theme.highlight, 42) },
                LauncherThemeManager.run { alpha(theme.accent, 22) },
                Color.TRANSPARENT,
            ),
            floatArrayOf(0f, .48f, 1f), Shader.TileMode.CLAMP,
        )
        vignette = LinearGradient(
            0f, height * .48f, 0f, height,
            intArrayOf(Color.TRANSPARENT, LauncherThemeManager.run { alpha(theme.top, 82) }),
            floatArrayOf(0f, 1f), Shader.TileMode.CLAMP,
        )
    }

    override fun draw(canvas: Canvas) {
        val bounds = bounds
        if (bounds.isEmpty) return
        val save = canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        val width = bounds.width().toFloat()
        val height = bounds.height().toFloat()
        paint.colorFilter = filter
        paint.alpha = drawableAlpha
        paint.shader = gradient
        canvas.drawRect(0f, 0f, width, height, paint)
        paint.shader = glow
        canvas.drawRect(0f, 0f, width, height, paint)
        paint.shader = vignette
        canvas.drawRect(0f, height * .48f, width, height, paint)
        paint.shader = null
        canvas.restoreToCount(save)
    }

    override fun setAlpha(alpha: Int) {
        drawableAlpha = alpha.coerceIn(0, 255)
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        filter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
