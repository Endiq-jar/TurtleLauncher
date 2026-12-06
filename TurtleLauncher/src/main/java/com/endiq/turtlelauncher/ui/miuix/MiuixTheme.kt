package com.endiq.turtlelauncher.ui.miuix

import android.content.Context
import androidx.annotation.ColorInt

/**
 * Miuix Design System theme tokens ported directly from
 * `top.yukonga.miuix.kmp.theme.Colors` and `top.yukonga.miuix.kmp.theme.TextStyles`
 * (https://github.com/compose-miuix-ui/miuix).
 */
data class MiuixColorScheme(
    @ColorInt val primary: Int,
    @ColorInt val onPrimary: Int,
    @ColorInt val primaryVariant: Int,
    @ColorInt val onPrimaryVariant: Int,
    @ColorInt val primaryContainer: Int,
    @ColorInt val onPrimaryContainer: Int,
    @ColorInt val disabledPrimary: Int,
    @ColorInt val disabledOnPrimary: Int,
    @ColorInt val disabledPrimaryButton: Int,
    @ColorInt val disabledOnPrimaryButton: Int,
    @ColorInt val disabledPrimarySlider: Int,
    @ColorInt val secondary: Int,
    @ColorInt val onSecondary: Int,
    @ColorInt val secondaryVariant: Int,
    @ColorInt val onSecondaryVariant: Int,
    @ColorInt val disabledSecondary: Int,
    @ColorInt val disabledOnSecondary: Int,
    @ColorInt val disabledSecondaryVariant: Int,
    @ColorInt val disabledOnSecondaryVariant: Int,
    @ColorInt val secondaryContainer: Int,
    @ColorInt val onSecondaryContainer: Int,
    @ColorInt val secondaryContainerVariant: Int,
    @ColorInt val onSecondaryContainerVariant: Int,
    @ColorInt val tertiaryContainer: Int,
    @ColorInt val onTertiaryContainer: Int,
    @ColorInt val tertiaryContainerVariant: Int,
    @ColorInt val background: Int,
    @ColorInt val onBackground: Int,
    @ColorInt val onBackgroundVariant: Int,
    @ColorInt val surface: Int,
    @ColorInt val onSurface: Int,
    @ColorInt val surfaceVariant: Int,
    @ColorInt val onSurfaceSecondary: Int,
    @ColorInt val onSurfaceVariantSummary: Int,
    @ColorInt val onSurfaceVariantActions: Int,
    @ColorInt val disabledOnSurface: Int,
    @ColorInt val surfaceContainer: Int,
    @ColorInt val onSurfaceContainer: Int,
    @ColorInt val surfaceContainerHigh: Int,
    @ColorInt val onSurfaceContainerHigh: Int,
    @ColorInt val surfaceContainerHighest: Int,
    @ColorInt val onSurfaceContainerHighest: Int,
    @ColorInt val outline: Int,
    @ColorInt val dividerLine: Int,
    @ColorInt val windowDimming: Int,
    @ColorInt val error: Int,
    @ColorInt val onError: Int,
    @ColorInt val errorContainer: Int,
    @ColorInt val onErrorContainer: Int,
    @ColorInt val sliderKeyPoint: Int,
    @ColorInt val sliderKeyPointForeground: Int,
    @ColorInt val sliderBackground: Int
)

object MiuixTheme {
    /**
     * Miuix `darkColorScheme()`, re-hued to Turtle's new premium magenta-pink/cyan.
     * `onPrimary` is dark ink on the magenta primary for readable contrast.
     */
    @JvmField
    val DarkColorScheme = MiuixColorScheme(
        primary = 0xFFFF3D7F.toInt(),
        onPrimary = 0xFF0F1419.toInt(),
        primaryVariant = 0xFFE5346B.toInt(),
        onPrimaryVariant = 0xFFFFE0F0.toInt(),
        primaryContainer = 0xFFFFA0D0.toInt(),
        onPrimaryContainer = 0xFF0F1419.toInt(),
        disabledPrimary = 0xFF6B2D55.toInt(),
        disabledOnPrimary = 0xFF8B9BB4.toInt(),
        disabledPrimaryButton = 0xFF6B2D55.toInt(),
        disabledOnPrimaryButton = 0xFF8B9BB4.toInt(),
        disabledPrimarySlider = 0x4D00D9FF.toInt(),
        secondary = 0xFF232E3A.toInt(),
        onSecondary = 0xFFF5F7FA.toInt(),
        secondaryVariant = 0xFF1A232E.toInt(),
        onSecondaryVariant = 0xFF8B9BB4.toInt(),
        disabledSecondary = 0xFF232E3A.toInt(),
        disabledOnSecondary = 0xFF5A6B80.toInt(),
        disabledSecondaryVariant = 0xFF232E3A.toInt(),
        disabledOnSecondaryVariant = 0xFF5A6B80.toInt(),
        secondaryContainer = 0xFF1A232E.toInt(),
        onSecondaryContainer = 0xFF8B9BB4.toInt(),
        secondaryContainerVariant = 0xFF232E3A.toInt(),
        onSecondaryContainerVariant = 0xFF8B9BB4.toInt(),
        tertiaryContainer = 0xFF2A3845.toInt(),
        onTertiaryContainer = 0xFFFFC0E0.toInt(),
        tertiaryContainerVariant = 0xFF232E3A.toInt(),
        background = 0xFF0F1419.toInt(),
        onBackground = 0xE6F5F7FA.toInt(),
        onBackgroundVariant = 0xFF8B9BB4.toInt(),
        surface = 0xFF1A232E.toInt(),
        onSurface = 0xFFF5F7FA.toInt(),
        surfaceVariant = 0xFF232E3A.toInt(),
        onSurfaceSecondary = 0xCCF5F7FA.toInt(),
        onSurfaceVariantSummary = 0x80F5F7FA.toInt(),
        onSurfaceVariantActions = 0x66F5F7FA.toInt(),
        disabledOnSurface = 0xFF5A6B80.toInt(),
        surfaceContainer = 0xFF1A232E.toInt(),
        onSurfaceContainer = 0xE6F5F7FA.toInt(),
        surfaceContainerHigh = 0xFF1A232E.toInt(),
        onSurfaceContainerHigh = 0xFF5A6B80.toInt(),
        surfaceContainerHighest = 0xFF232E3A.toInt(),
        onSurfaceContainerHighest = 0xFFE9E9E9.toInt(),
        outline = 0xFF232E3A.toInt(),
        dividerLine = 0xFF2A3845.toInt(),
        windowDimming = 0x99000000.toInt(),
        error = 0xFFFF4757.toInt(),
        onError = 0xFFF5F7FA.toInt(),
        errorContainer = 0xFF3A1520.toInt(),
        onErrorContainer = 0xFFFFD5D9.toInt(),
        sliderKeyPoint = 0x4D00D9FF,
        sliderKeyPointForeground = 0xFFFFA0D0.toInt(),
        sliderBackground = 0x26F5F7FA
    )

    /**
     * Typography sizes in sp from `top.yukonga.miuix.kmp.theme.TextStyles`.
     */
    object TextSizesSp {
        const val MAIN = 17f
        const val PARAGRAPH = 17f
        const val BODY1 = 16f
        const val BODY2 = 14f
        const val BUTTON = 17f
        const val FOOTNOTE1 = 13f
        const val FOOTNOTE2 = 11f
        const val HEADLINE1 = 17f
        const val HEADLINE2 = 16f
        const val SUBTITLE = 14f
        const val TITLE1 = 32f
        const val TITLE2 = 24f
        const val TITLE3 = 20f
        const val TITLE4 = 18f
    }

    /**
     * Standard Miuix component corner radii in dp.
     */
    object CornerRadiiDp {
        const val CARD = 16f
        const val BUTTON = 16f
        const val TEXT_FIELD = 16f
        const val TAB_ROW = 12f
        const val TAB_INDICATOR = 8f
        const val DIALOG = 32f
        const val POPUP = 20f
    }

    /**
     * Standard Miuix indication overlay alphas from `MiuixIndication.kt`.
     */
    object IndicationAlpha {
        const val HOVER = 0.06f
        const val FOCUS = 0.08f
        const val PRESS = 0.10f
        const val HOLD_DOWN = 0.10f
    }

    /**
     * The launcher is a dark-only app (see `TurtleApplication` /
     * `TurtleStartupInitializer`: `MODE_NIGHT_YES` is forced before any Activity is
     * created). This answers `true` unconditionally so programmatically drawn Miuix
     * surfaces never fall back to the light scheme on a light-mode device or under an
     * OEM "force light" setting.
     */
    @JvmStatic
    @Suppress("UNUSED_PARAMETER")
    fun isDarkMode(context: Context?): Boolean = true

    /** Always the dark scheme - the app has no light palette at runtime. */
    @JvmStatic
    @Suppress("UNUSED_PARAMETER")
    fun colors(context: Context?): MiuixColorScheme = DarkColorScheme

    @JvmStatic
    fun dpToPx(context: Context, dp: Float): Float {
        return dp * context.resources.displayMetrics.density
    }
}
