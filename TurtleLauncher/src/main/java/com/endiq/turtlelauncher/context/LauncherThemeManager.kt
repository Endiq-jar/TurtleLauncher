package com.endiq.turtlelauncher.context

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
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
        val top: Int get() = if (light) blend(rawTop, color("#E8ECE9"), .12f) else blend(rawTop, color("#333940"), .58f)
        val bottom: Int get() = if (light) blend(rawBottom, color("#D8DEDB"), .12f) else blend(rawBottom, color("#383E45"), .46f)
        val accent: Int get() = softenTone(rawAccent, .34f)
        val highlight: Int get() = softenTone(rawHighlight, .38f)
        val textPrimary: Int get() = if (light) color("#303A40") else color("#D5DBE0")
        val textSecondary: Int get() = if (light) color("#66737A") else color("#AEB8C1")
        val surface: Int get() = blend(top, bottom, .48f)
        val surfaceElevated: Int get() = blend(top, bottom, .70f)
        val border: Int get() = alpha(highlight, if (light) 64 else 82)
        val onAccent: Int get() = if (luminance(accent) > .55) color("#26302E") else color("#E6E8E5")
    }

    /** Every saved selector value has a concrete palette; no selection falls back to a no-op. */
    val presets = listOf(
        Preset("system", "System", color("#0A0E1A"), color("#15223A"), color("#00CDB0"), color("#65F2D8"), Motif.SOLAR_TURTLE),
        Preset("light", "Light", color("#EDF4F1"), color("#D7E6E0"), color("#087B68"), color("#13A88D"), Motif.SOLAR_TURTLE, light = true),
        Preset("dark", "Dark", color("#090E18"), color("#131F32"), color("#00CDB0"), color("#65F2D8"), Motif.SOLAR_TURTLE),
        Preset("reward_blood_moon", "Blood Moon", color("#100D20"), color("#351326"), color("#A8233B"), color("#F06B63"), Motif.BLOOD_MOON),
        Preset("reward_halloween_king", "Halloween King", color("#140E20"), color("#35172A"), color("#A94719"), color("#F1A447"), Motif.PUMPKIN_CROWN),
        Preset("reward_christmas", "Christmas", color("#081B1D"), color("#123A32"), color("#17684D"), color("#E4C773"), Motif.EVERGREEN),
        Preset("reward_solar_turtle", "Solar Turtle", color("#171626"), color("#38261C"), color("#8A5A13"), color("#FFD15C"), Motif.SOLAR_TURTLE),
        Preset("reward_nine_powers", "Nine Powers", color("#1C1024"), color("#401936"), color("#853052"), color("#F18AB5"), Motif.NINE_PETALS),
        Preset("reward_evil_slayer", "Evil Slayer", color("#160D1B"), color("#3A1524"), color("#8D2635"), color("#F07145"), Motif.EVIL_SLAYER),
        Preset("reward_festival_of_lights", "Festival of Lights", color("#1A1221"), color("#47271D"), color("#98501B"), color("#FFD66E"), Motif.DIYA),
        Preset("reward_sea_guardian", "Sea Guardian", color("#071722"), color("#10394B"), color("#125D78"), color("#59D5D0"), Motif.SEA_GUARDIAN),
        Preset("reward_final_countdown", "Final Countdown", color("#0C1026"), color("#20264C"), color("#4C438F"), color("#F1C56E"), Motif.COUNTDOWN),
    )
    private val byKey = presets.associateBy { it.key }

    private val freeThemeKeys = setOf("system", "light", "dark")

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

    /** Applies the selected palette to the view tree and keeps the voxel wallpaper visible. */
    fun applyToView(view: View) {
        val preset = current(view.context)
        view.background = ThemeBackdropDrawable(preset)
        applyTextAndIconPalette(view, preset)

        val density = view.resources.displayMetrics.density
        val stroke = density.toInt().coerceAtLeast(1)
        view.rootView.findViewById<ImageView>(R.id.background_view)?.let { backgroundView ->
            // BackgroundManager resets the ImageView to a ColorDrawable before loading a
            // wallpaper. Replace that fallback every time, but never discard a user's photo.
            val image = backgroundView.drawable
            backgroundView.background = ThemeBackdropDrawable(preset)
            if (image == null || image is ColorDrawable || image is ThemeBackdropDrawable) {
                backgroundView.setImageDrawable(ThemeBackdropDrawable(preset))
                backgroundView.alpha = 1f
            }
            backgroundView.imageAlpha = 255
        }
        findOptionalView(view, "sidebar_panel")?.background = surfaceDrawable(preset, density, 0.90f)
        findOptionalView(view, "top_layout")?.background = surfaceDrawable(preset, density, 0.90f)
        (findOptionalView(view, "app_title_text") as? TextView)?.setTextColor(preset.textPrimary)
        listOf("download_button", "setting_button").forEach { name ->
            (findOptionalView(view, name) as? ImageView)?.imageTintList = ColorStateList.valueOf(preset.accent)
        }
        listOf(
            "sidebar_home_button", "sidebar_versions_button", "sidebar_downloads_button",
            "sidebar_library_button", "sidebar_friends_button", "sidebar_tools_button",
            "sidebar_run_jar_button", "sidebar_import_modpack_button",
            "sidebar_share_logs_button", "sidebar_settings_button",
            "sidebar_about_button", "sidebar_help_button",
        ).forEach { name ->
            findOptionalView(view, name)?.let { item ->
                item.background = if (item.isSelected) GradientDrawable().apply {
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
        ).forEach { name -> findOptionalView(view, name)?.background = surfaceDrawable(preset, density, .78f) }
        findOptionalView(view, "launcher_main_panel")?.setBackgroundColor(Color.TRANSPARENT)
        view.findViewById<View>(R.id.home_top_bar)?.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(blend(preset.surface, preset.accent, .18f), blend(preset.surfaceElevated, preset.accent, .24f)),
        ).apply {
            cornerRadius = 26f * density
            setStroke(stroke, alpha(preset.highlight, 90))
        }
        view.findViewById<View>(R.id.launcher_footer)?.background = surfaceDrawable(preset, density, .88f)
        view.findViewById<View>(R.id.play_layout)?.background = surfaceDrawable(preset, density, .90f)
        listOf(R.id.stats_card, R.id.terracotta_button, R.id.last_log_card, R.id.version, R.id.manager_profile_button)
            .forEach { id -> view.findViewById<View>(id)?.background = surfaceDrawable(preset, density, .90f) }
        view.findViewById<View>(R.id.play_button)?.apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(preset.accent, blend(preset.accent, preset.highlight, .3f)),
            ).apply {
                cornerRadius = 18f * density
                setStroke(stroke, alpha(preset.highlight, 104))
            }
            if (this is TextView) setTextColor(preset.onAccent)
        }
    }

    private fun surfaceDrawable(preset: Preset, density: Float, opacity: Float) = GradientDrawable(
        GradientDrawable.Orientation.TL_BR,
        intArrayOf(alpha(preset.surface, (255 * opacity).toInt()), alpha(preset.surfaceElevated, (255 * opacity).toInt())),
    ).apply {
        cornerRadius = 16f * density
        setStroke((density).toInt().coerceAtLeast(1), preset.border)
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
        map(primaryText, preset.textPrimary)
        map(secondaryText, preset.textSecondary)
        map(accents, preset.accent)
        map(highlights, preset.highlight)
        map(surfaces, preset.surfaceElevated)
        map(backgrounds, preset.top)
        map(topSurfaces, preset.surface)
        map(borders, preset.border)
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

            node.backgroundTintList?.defaultColor?.let(::remap)?.let { node.backgroundTintList = ColorStateList.valueOf(it) }
            when (val bg = node.background) {
                is ColorDrawable -> remap(bg.color)?.let(bg::setColor)
                is GradientDrawable -> bg.color?.defaultColor?.let(::remap)?.let(bg::setColor)
            }
            val isSurface = node is ViewGroup && listOf("card", "panel", "row", "item", "chip", "section", "surface")
                .any(resourceName::contains)
            if (isSurface) {
                node.backgroundTintList = ColorStateList.valueOf(
                    if (node.isSelected) alpha(preset.accent, 44) else preset.surface,
                )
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
    private fun luminance(color: Int): Float =
        (Color.red(color) * .2126f + Color.green(color) * .7152f + Color.blue(color) * .0722f) / 255f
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

/** Soft, themed wallpaper with a low-contrast isometric voxel landscape. */
private class ThemeBackdropDrawable(private val theme: LauncherThemeManager.Preset) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val motifPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var gradient: LinearGradient? = null
    private var glow: RadialGradient? = null
    private var cachedBounds = Rect()
    private var drawableAlpha = 255
    private var filter: ColorFilter? = null

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        cachedBounds = Rect(bounds)
        val w = bounds.width().toFloat().coerceAtLeast(1f)
        val h = bounds.height().toFloat().coerceAtLeast(1f)
        gradient = LinearGradient(0f, 0f, w, h, theme.top, theme.bottom, Shader.TileMode.CLAMP)
        glow = RadialGradient(w * .78f, h * .72f, min(w, h) * .72f,
            intArrayOf(LauncherThemeManager.run { alpha(theme.highlight, 32) },
                LauncherThemeManager.run { alpha(theme.accent, 16) }, Color.TRANSPARENT),
            floatArrayOf(0f, .46f, 1f), Shader.TileMode.CLAMP)
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        val save = canvas.save()
        canvas.translate(b.left.toFloat(), b.top.toFloat())
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        paint.shader = gradient
        paint.alpha = drawableAlpha
        paint.colorFilter = filter
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = glow
        paint.alpha = drawableAlpha
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        drawVoxelBackdrop(canvas, w, h)

        // A subtle lower vignette preserves readable text over the artwork.
        paint.shader = LinearGradient(0f, h * .38f, 0f, h,
            intArrayOf(Color.TRANSPARENT, LauncherThemeManager.run { alpha(theme.top, 48) }),
            floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, h * .38f, w, h, paint)
        paint.shader = null
        canvas.restoreToCount(save)
    }

    private fun drawVoxelBackdrop(canvas: Canvas, width: Float, height: Float) {
        val unit = min(width / 7.8f, height / 3.8f).coerceAtLeast(24f)
        val halfWidth = unit * .5f
        val halfHeight = unit * .25f
        val depth = unit * .34f
        val rows = 5
        val columns = (width / halfWidth).toInt() + 2
        val lastDiagonal = columns + rows - 2
        val firstY = maxOf(height * .20f, height * .66f - lastDiagonal * halfHeight * .5f)
        val seed = theme.key.hashCode()

        // The small shrine sits behind the terrain and is built from the same voxel faces.
        val landmarkX = width * .79f
        val landmarkTop = height * .40f
        for (tier in 0..2) {
            val size = unit * (1.02f - tier * .16f)
            val faceH = size * .25f
            val faceD = size * .36f
            val top = landmarkTop - tier * (faceH * 2f + faceD)
            drawIsoCube(
                canvas, landmarkX, top, size * .5f, faceH, faceD,
                LauncherThemeManager.run { alpha(blend(theme.surface, theme.highlight, .34f), 122 - tier * 18) },
                LauncherThemeManager.run { alpha(blend(theme.top, Color.BLACK, .18f), 116 - tier * 18) },
                LauncherThemeManager.run { alpha(blend(theme.surface, theme.top, .30f), 126 - tier * 18) },
            )
        }
        // A few suspended cubes add depth, but stay low contrast behind the launcher panels.
        listOf(
            Triple(width * .18f, height * .32f, .34f),
            Triple(width * .37f, height * .47f, .22f),
            Triple(width * .91f, height * .28f, .26f),
        ).forEach { (x, y, scale) ->
            val size = unit * scale
            drawIsoCube(
                canvas, x, y, size * .5f, size * .25f, size * .30f,
                LauncherThemeManager.run { alpha(blend(theme.surface, theme.accent, .22f), 62) },
                LauncherThemeManager.run { alpha(blend(theme.top, Color.BLACK, .18f), 58) },
                LauncherThemeManager.run { alpha(blend(theme.surface, theme.top, .28f), 64) },
            )
        }

        // Isometric grid is painter-sorted along its diagonals so the side faces overlap naturally.
        for (diagonal in 0..lastDiagonal) {
            for (row in 0 until rows) {
                val column = diagonal - row
                if (column !in 0 until columns) continue
                val x = width * .5f + (column - (columns - 1) * .5f) * halfWidth -
                    (row - (rows - 1) * .5f) * halfWidth
                val y = firstY + (column + row) * halfHeight
                if (y < height * .14f || y > height + unit) continue
                val variation = ((column * 17 + row * 29 + seed) and 3)
                val lift = variation * unit * .035f
                val topColor = LauncherThemeManager.run {
                    alpha(blend(theme.surface, if ((column + row) % 5 == 0) theme.highlight else theme.accent, .16f), 116)
                }
                val leftColor = LauncherThemeManager.run {
                    alpha(blend(theme.top, Color.BLACK, .22f + variation * .025f), 118)
                }
                val rightColor = LauncherThemeManager.run {
                    alpha(blend(theme.surface, theme.top, .30f), 126)
                }
                drawIsoCube(canvas, x, y - lift, halfWidth, halfHeight, depth, topColor, leftColor, rightColor)
            }
        }
    }

    private fun drawIsoCube(
        canvas: Canvas,
        centerX: Float,
        topY: Float,
        halfWidth: Float,
        halfHeight: Float,
        depth: Float,
        topColor: Int,
        leftColor: Int,
        rightColor: Int,
    ) {
        val top = Path().apply {
            moveTo(centerX, topY)
            lineTo(centerX + halfWidth, topY + halfHeight)
            lineTo(centerX, topY + halfHeight * 2f)
            lineTo(centerX - halfWidth, topY + halfHeight)
            close()
        }
        val left = Path().apply {
            moveTo(centerX - halfWidth, topY + halfHeight)
            lineTo(centerX, topY + halfHeight * 2f)
            lineTo(centerX, topY + halfHeight * 2f + depth)
            lineTo(centerX - halfWidth, topY + halfHeight + depth)
            close()
        }
        val right = Path().apply {
            moveTo(centerX + halfWidth, topY + halfHeight)
            lineTo(centerX, topY + halfHeight * 2f)
            lineTo(centerX, topY + halfHeight * 2f + depth)
            lineTo(centerX + halfWidth, topY + halfHeight + depth)
            close()
        }
        motifPaint.style = Paint.Style.FILL
        motifPaint.colorFilter = filter
        motifPaint.color = withDrawableAlpha(leftColor)
        canvas.drawPath(left, motifPaint)
        motifPaint.color = withDrawableAlpha(rightColor)
        canvas.drawPath(right, motifPaint)
        motifPaint.color = withDrawableAlpha(topColor)
        canvas.drawPath(top, motifPaint)
        motifPaint.style = Paint.Style.STROKE
        motifPaint.strokeWidth = (halfWidth * .018f).coerceAtLeast(.7f)
        motifPaint.color = withDrawableAlpha(LauncherThemeManager.run { alpha(theme.highlight, 30) })
        canvas.drawPath(top, motifPaint)
        motifPaint.style = Paint.Style.FILL
    }

    private fun withDrawableAlpha(color: Int): Int = LauncherThemeManager.alpha(
        color,
        (Color.alpha(color) * drawableAlpha / 255).coerceIn(0, 255),
    )

    private fun drawMotif(canvas: Canvas) {
        val outline = LauncherThemeManager.run { alpha(theme.highlight, 80) }
        val ink = LauncherThemeManager.run { alpha(theme.accent, 70) }
        val glow = LauncherThemeManager.run { alpha(theme.highlight, 24) }
        motifPaint.colorFilter = filter
        motifPaint.alpha = drawableAlpha
        motifPaint.style = Paint.Style.FILL
        motifPaint.color = glow
        canvas.drawCircle(0f, 0f, 49f, motifPaint)
        motifPaint.color = outline
        motifPaint.style = Paint.Style.STROKE
        motifPaint.strokeWidth = 2.4f
        canvas.drawCircle(0f, 0f, 44f, motifPaint)
        canvas.drawCircle(0f, 0f, 49f, motifPaint)
        motifPaint.style = Paint.Style.FILL
        motifPaint.color = ink

        when (theme.motif) {
            LauncherThemeManager.Motif.BLOOD_MOON -> drawMoon(canvas)
            LauncherThemeManager.Motif.PUMPKIN_CROWN -> drawPumpkin(canvas)
            LauncherThemeManager.Motif.EVERGREEN -> drawEvergreen(canvas)
            LauncherThemeManager.Motif.SOLAR_TURTLE -> drawTurtleSun(canvas)
            LauncherThemeManager.Motif.NINE_PETALS -> drawNinePetals(canvas)
            LauncherThemeManager.Motif.EVIL_SLAYER -> drawSlayer(canvas)
            LauncherThemeManager.Motif.DIYA -> drawDiya(canvas)
            LauncherThemeManager.Motif.SEA_GUARDIAN -> drawAnchor(canvas)
            LauncherThemeManager.Motif.COUNTDOWN -> drawClock(canvas)
        }
    }

    private fun drawMoon(canvas: Canvas) {
        motifPaint.style = Paint.Style.FILL
        motifPaint.color = LauncherThemeManager.run { alpha(theme.accent, 105) }
        canvas.drawCircle(-7f, -4f, 31f, motifPaint)
        motifPaint.color = LauncherThemeManager.run { alpha(theme.top, 220) }
        canvas.drawCircle(8f, -13f, 29f, motifPaint)
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 135) }
        for ((x, y, r) in listOf(Triple(-25f, -19f, 4f), Triple(-9f, 9f, 5f), Triple(-30f, 15f, 2.5f))) {
            canvas.drawCircle(x, y, r, motifPaint)
        }
        drawSpark(canvas, 26f, -26f, 5f)
        drawSpark(canvas, -36f, 30f, 3f)
    }

    private fun drawPumpkin(canvas: Canvas) {
        motifPaint.style = Paint.Style.FILL
        motifPaint.color = LauncherThemeManager.run { alpha(theme.accent, 145) }
        canvas.drawOval(-34f, -20f, 34f, 29f, motifPaint)
        motifPaint.style = Paint.Style.STROKE
        motifPaint.strokeWidth = 2.8f
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 145) }
        canvas.drawArc(-28f, -20f, 28f, 29f, 270f, 180f, false, motifPaint)
        canvas.drawArc(-15f, -20f, 15f, 29f, 270f, 180f, false, motifPaint)
        motifPaint.style = Paint.Style.FILL
        motifPaint.color = LauncherThemeManager.run { alpha(theme.top, 230) }
        val face = Path().apply {
            moveTo(-21f, -1f); lineTo(-12f, -14f); lineTo(-5f, -1f); close()
            moveTo(7f, -1f); lineTo(15f, -14f); lineTo(22f, -1f); close()
            moveTo(-20f, 9f); lineTo(21f, 9f); lineTo(14f, 20f); lineTo(-12f, 20f); close()
        }
        canvas.drawPath(face, motifPaint)
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 170) }
        val crown = Path().apply {
            moveTo(-28f, -23f); lineTo(-25f, -42f); lineTo(-12f, -31f); lineTo(0f, -46f)
            lineTo(12f, -31f); lineTo(25f, -42f); lineTo(28f, -23f); close()
        }
        canvas.drawPath(crown, motifPaint)
        canvas.drawRoundRect(-28f, -26f, 28f, -20f, 3f, 3f, motifPaint)
        drawSpark(canvas, 34f, -39f, 4f)
    }

    private fun drawEvergreen(canvas: Canvas) {
        motifPaint.color = LauncherThemeManager.run { alpha(theme.accent, 145) }
        val tree = Path().apply {
            moveTo(0f, -43f); lineTo(-20f, -16f); lineTo(-10f, -16f); lineTo(-29f, 9f)
            lineTo(-16f, 9f); lineTo(-34f, 31f); lineTo(34f, 31f); lineTo(16f, 9f)
            lineTo(29f, 9f); lineTo(10f, -16f); lineTo(20f, -16f); close()
        }
        canvas.drawPath(tree, motifPaint)
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 170) }
        canvas.drawRect(-5f, 28f, 5f, 42f, motifPaint)
        for ((x, y) in listOf(-13f to -10f, 12f to -1f, -6f to 11f, 17f to 20f, -18f to 19f)) {
            canvas.drawCircle(x, y, 3f, motifPaint)
        }
        drawSnowflake(canvas, -38f, -30f, 5f)
        drawSnowflake(canvas, 40f, 4f, 4f)
    }

    private fun drawTurtleSun(canvas: Canvas) {
        motifPaint.style = Paint.Style.STROKE
        motifPaint.strokeWidth = 2.5f
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 145) }
        for (angle in 0 until 360 step 45) {
            val rad = Math.toRadians(angle.toDouble())
            canvas.drawLine((35 * kotlin.math.cos(rad)).toFloat(), (35 * kotlin.math.sin(rad)).toFloat(),
                (45 * kotlin.math.cos(rad)).toFloat(), (45 * kotlin.math.sin(rad)).toFloat(), motifPaint)
        }
        motifPaint.style = Paint.Style.FILL
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 115) }
        canvas.drawCircle(0f, 0f, 28f, motifPaint)
        motifPaint.color = LauncherThemeManager.run { alpha(theme.accent, 185) }
        canvas.drawOval(-28f, -13f, 24f, 21f, motifPaint)
        canvas.drawCircle(27f, -7f, 10f, motifPaint)
        canvas.drawOval(-43f, -12f, -25f, 0f, motifPaint)
        canvas.drawOval(-34f, 12f, -18f, 28f, motifPaint)
        canvas.drawOval(3f, 14f, 19f, 30f, motifPaint)
        canvas.drawOval(5f, -25f, 20f, -10f, motifPaint)
        motifPaint.style = Paint.Style.STROKE
        motifPaint.strokeWidth = 2f
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 145) }
        canvas.drawOval(-17f, -8f, 13f, 16f, motifPaint)
        canvas.drawLine(-2f, -8f, -2f, 16f, motifPaint)
    }

    private fun drawNinePetals(canvas: Canvas) {
        motifPaint.style = Paint.Style.FILL
        motifPaint.color = LauncherThemeManager.run { alpha(theme.accent, 145) }
        for (i in 0 until 9) {
            val angle = Math.toRadians((i * 40 - 90).toDouble())
            val x = (26 * kotlin.math.cos(angle)).toFloat()
            val y = (26 * kotlin.math.sin(angle)).toFloat()
            canvas.save(); canvas.rotate((i * 40).toFloat(), x, y)
            canvas.drawOval(x - 8f, y - 14f, x + 8f, y + 14f, motifPaint)
            canvas.restore()
        }
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 185) }
        canvas.drawCircle(0f, 0f, 12f, motifPaint)
        motifPaint.color = LauncherThemeManager.run { alpha(theme.top, 180) }
        canvas.drawCircle(0f, 0f, 5f, motifPaint)
        drawSpark(canvas, -40f, -8f, 4f); drawSpark(canvas, 40f, 9f, 4f)
    }

    private fun drawSlayer(canvas: Canvas) {
        motifPaint.style = Paint.Style.STROKE
        motifPaint.strokeWidth = 4f
        motifPaint.strokeCap = Paint.Cap.ROUND
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 155) }
        canvas.drawArc(-37f, -40f, 37f, 40f, -70f, 250f, false, motifPaint)
        motifPaint.style = Paint.Style.FILL
        motifPaint.color = LauncherThemeManager.run { alpha(theme.accent, 190) }
        val blade = Path().apply {
            moveTo(7f, 30f); lineTo(29f, -36f); lineTo(14f, -13f); lineTo(-2f, 11f); close()
        }
        canvas.drawPath(blade, motifPaint)
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 190) }
        canvas.drawRoundRect(-16f, 8f, 16f, 13f, 2f, 2f, motifPaint)
        canvas.drawRect(-3f, 12f, 3f, 34f, motifPaint)
        drawSpark(canvas, -34f, -31f, 4f); drawSpark(canvas, 37f, 27f, 4f)
    }

    private fun drawDiya(canvas: Canvas) {
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 165) }
        val flame = Path().apply {
            moveTo(0f, -42f); cubicTo(19f, -24f, 15f, -9f, 0f, -3f)
            cubicTo(-15f, -9f, -16f, -25f, 0f, -42f); close()
        }
        canvas.drawPath(flame, motifPaint)
        motifPaint.color = LauncherThemeManager.run { alpha(theme.top, 205) }
        canvas.drawOval(-5f, -24f, 5f, -7f, motifPaint)
        motifPaint.color = LauncherThemeManager.run { alpha(theme.accent, 195) }
        val bowl = Path().apply {
            moveTo(-37f, 1f); cubicTo(-25f, 11f, -25f, 32f, 0f, 38f)
            cubicTo(25f, 32f, 25f, 11f, 37f, 1f); close()
        }
        canvas.drawPath(bowl, motifPaint)
        motifPaint.style = Paint.Style.STROKE
        motifPaint.strokeWidth = 2f
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 180) }
        canvas.drawLine(-35f, 2f, 35f, 2f, motifPaint)
        motifPaint.style = Paint.Style.FILL
        drawSpark(canvas, -39f, -27f, 4f); drawSpark(canvas, 39f, -27f, 4f)
    }

    private fun drawAnchor(canvas: Canvas) {
        motifPaint.style = Paint.Style.STROKE
        motifPaint.strokeWidth = 5f
        motifPaint.strokeCap = Paint.Cap.ROUND
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 155) }
        canvas.drawLine(0f, -33f, 0f, 25f, motifPaint)
        canvas.drawLine(-23f, -15f, 23f, -15f, motifPaint)
        canvas.drawArc(-34f, -5f, 34f, 47f, 0f, 180f, false, motifPaint)
        canvas.drawCircle(0f, -35f, 8f, motifPaint)
        val left = Path().apply { moveTo(-34f, 25f); lineTo(-32f, 45f); lineTo(-13f, 36f) }
        val right = Path().apply { moveTo(34f, 25f); lineTo(32f, 45f); lineTo(13f, 36f) }
        canvas.drawPath(left, motifPaint); canvas.drawPath(right, motifPaint)
        motifPaint.strokeWidth = 2.4f
        canvas.drawArc(-47f, 20f, -7f, 42f, 190f, 145f, false, motifPaint)
        canvas.drawArc(7f, 20f, 47f, 42f, 205f, 145f, false, motifPaint)
    }

    private fun drawClock(canvas: Canvas) {
        motifPaint.style = Paint.Style.STROKE
        motifPaint.strokeWidth = 4f
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 175) }
        canvas.drawCircle(0f, 0f, 32f, motifPaint)
        motifPaint.strokeWidth = 2f
        for (angle in 0 until 360 step 30) {
            val rad = Math.toRadians(angle.toDouble())
            val inner = if (angle % 90 == 0) 26f else 28f
            canvas.drawLine((inner * kotlin.math.cos(rad)).toFloat(), (inner * kotlin.math.sin(rad)).toFloat(),
                (36 * kotlin.math.cos(rad)).toFloat(), (36 * kotlin.math.sin(rad)).toFloat(), motifPaint)
        }
        motifPaint.strokeWidth = 4f
        canvas.drawLine(0f, 0f, 0f, -20f, motifPaint)
        canvas.drawLine(0f, 0f, 17f, 8f, motifPaint)
        motifPaint.style = Paint.Style.FILL
        motifPaint.color = LauncherThemeManager.run { alpha(theme.accent, 165) }
        canvas.drawCircle(0f, 0f, 5f, motifPaint)
        for ((x, y) in listOf(-44f to -34f, 44f to -33f, 45f to 35f, -45f to 36f)) drawSpark(canvas, x, y, 5f)
    }

    private fun drawSpark(canvas: Canvas, x: Float, y: Float, radius: Float) {
        motifPaint.style = Paint.Style.FILL
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 165) }
        val path = Path().apply {
            moveTo(x, y - radius); lineTo(x + radius * .24f, y - radius * .24f)
            lineTo(x + radius, y); lineTo(x + radius * .24f, y + radius * .24f)
            lineTo(x, y + radius); lineTo(x - radius * .24f, y + radius * .24f)
            lineTo(x - radius, y); lineTo(x - radius * .24f, y - radius * .24f); close()
        }
        canvas.drawPath(path, motifPaint)
    }

    private fun drawSnowflake(canvas: Canvas, x: Float, y: Float, r: Float) {
        motifPaint.style = Paint.Style.STROKE
        motifPaint.strokeWidth = 1.8f
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 150) }
        canvas.drawLine(x - r, y, x + r, y, motifPaint)
        canvas.drawLine(x, y - r, x, y + r, motifPaint)
        canvas.drawLine(x - r * .7f, y - r * .7f, x + r * .7f, y + r * .7f, motifPaint)
        canvas.drawLine(x - r * .7f, y + r * .7f, x + r * .7f, y - r * .7f, motifPaint)
        motifPaint.style = Paint.Style.FILL
    }

    override fun setAlpha(alpha: Int) { drawableAlpha = alpha.coerceIn(0, 255); invalidateSelf() }
    override fun setColorFilter(colorFilter: ColorFilter?) { filter = colorFilter; invalidateSelf() }
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
