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
     * Miuix `darkColorScheme()`, re-hued to the **Midnight Aurora** visual language:
     * a deep midnight-blue canvas with luminous teal primary (`#00E5C4`) and violet
     * secondary (`#8B7CF6`). These values mirror the `colors.xml` tokens so every
     * Miuix-drawn component (AnimButton, Switch, Slider, etc.) renders in the same
     * aurora palette as the XML layouts. `onPrimary` is dark ink on the teal primary
     * for readable contrast.
     */
    @JvmField
    val DarkColorScheme = MiuixColorScheme(
        primary = 0xFF00E5C4.toInt(),
        onPrimary = 0xFF06231E.toInt(),
        primaryVariant = 0xFF00B89A.toInt(),
        onPrimaryVariant = 0xFFB3F7EE.toInt(),
        primaryContainer = 0xFF103A36.toInt(),
        onPrimaryContainer = 0xFFB3F7EE.toInt(),
        disabledPrimary = 0x6600E5C4.toInt(),
        disabledOnPrimary = 0xFF4A566B.toInt(),
        disabledPrimaryButton = 0x6600E5C4.toInt(),
        disabledOnPrimaryButton = 0xFF4A566B.toInt(),
        disabledPrimarySlider = 0x4D00E5C4.toInt(),
        secondary = 0xFF8B7CF6.toInt(),
        onSecondary = 0xFF1A1340.toInt(),
        secondaryVariant = 0xFF162238.toInt(),
        onSecondaryVariant = 0xFF7B8AA3.toInt(),
        disabledSecondary = 0xFF162238.toInt(),
        disabledOnSecondary = 0xFF4A566B.toInt(),
        disabledSecondaryVariant = 0xFF162238.toInt(),
        disabledOnSecondaryVariant = 0xFF4A566B.toInt(),
        secondaryContainer = 0xFF241D4D.toInt(),
        onSecondaryContainer = 0xFFC9C0F8.toInt(),
        secondaryContainerVariant = 0xFF162238.toInt(),
        onSecondaryContainerVariant = 0xFF7B8AA3.toInt(),
        tertiaryContainer = 0xFF1C2A40.toInt(),
        onTertiaryContainer = 0xFFC9C0F8.toInt(),
        tertiaryContainerVariant = 0xFF162238.toInt(),
        background = 0xFF0A0E1A.toInt(),
        onBackground = 0xE6E8ECF4.toInt(),
        onBackgroundVariant = 0xFF7B8AA3.toInt(),
        surface = 0xFF101A2E.toInt(),
        onSurface = 0xFFE8ECF4.toInt(),
        surfaceVariant = 0xFF162238.toInt(),
        onSurfaceSecondary = 0xCCE8ECF4.toInt(),
        onSurfaceVariantSummary = 0x807B8AA3.toInt(),
        onSurfaceVariantActions = 0x667B8AA3.toInt(),
        disabledOnSurface = 0xFF4A566B.toInt(),
        surfaceContainer = 0xFF101A2E.toInt(),
        onSurfaceContainer = 0xE6E8ECF4.toInt(),
        surfaceContainerHigh = 0xFF132035.toInt(),
        onSurfaceContainerHigh = 0xFF4A566B.toInt(),
        surfaceContainerHighest = 0xFF162238.toInt(),
        onSurfaceContainerHighest = 0xFFE8ECF4.toInt(),
        outline = 0xFF1E2D45.toInt(),
        dividerLine = 0xFF1E2D45.toInt(),
        windowDimming = 0x99000000.toInt(),
        error = 0xFFF87171.toInt(),
        onError = 0xFF0A0E1A.toInt(),
        errorContainer = 0xFF3A1520.toInt(),
        onErrorContainer = 0xFFFFD5D9.toInt(),
        sliderKeyPoint = 0x4D00E5C4,
        sliderKeyPointForeground = 0xFFFFFFFF.toInt(),
        sliderBackground = 0x267B8AA3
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

    /** The selected launcher palette owns Miuix surfaces too, including custom-drawn views. */
    @JvmStatic
    fun isDarkMode(context: Context?): Boolean =
        context == null || !com.endiq.turtlelauncher.context.LauncherThemeManager.current(context).light

    @JvmStatic
    fun colors(context: Context?): MiuixColorScheme {
        // Null is used by resource-independent callers/tests and keeps the stable dark default.
        if (context == null) return DarkColorScheme
        val theme = com.endiq.turtlelauncher.context.LauncherThemeManager.current(context)
        val muted = theme.textSecondary
        val surface = theme.surface
        val elevated = theme.surfaceElevated
        val accentVariant = com.endiq.turtlelauncher.context.LauncherThemeManager.blend(theme.accent, theme.top, .22f)
        val accentContainer = com.endiq.turtlelauncher.context.LauncherThemeManager.blend(theme.accent, theme.top, .72f)
        val secondaryContainer = com.endiq.turtlelauncher.context.LauncherThemeManager.blend(theme.highlight, theme.top, .72f)
        return DarkColorScheme.copy(
            primary = theme.accent,
            onPrimary = theme.onAccent,
            primaryVariant = accentVariant,
            onPrimaryVariant = com.endiq.turtlelauncher.context.LauncherThemeManager.readableForeground(accentVariant),
            primaryContainer = accentContainer,
            onPrimaryContainer = theme.textPrimary,
            disabledPrimary = com.endiq.turtlelauncher.context.LauncherThemeManager.alpha(theme.accent, 102),
            disabledOnPrimary = muted,
            disabledPrimaryButton = com.endiq.turtlelauncher.context.LauncherThemeManager.alpha(theme.accent, 102),
            disabledOnPrimaryButton = muted,
            disabledSecondary = surface,
            disabledOnSecondary = muted,
            disabledSecondaryVariant = surface,
            disabledOnSecondaryVariant = muted,
            disabledOnSurface = muted,
            secondary = theme.highlight,
            onSecondary = com.endiq.turtlelauncher.context.LauncherThemeManager.readableForeground(theme.highlight),
            secondaryVariant = elevated,
            onSecondaryVariant = muted,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = theme.textPrimary,
            secondaryContainerVariant = surface,
            onSecondaryContainerVariant = muted,
            tertiaryContainer = elevated,
            onTertiaryContainer = theme.textPrimary,
            tertiaryContainerVariant = surface,
            background = theme.top,
            onBackground = theme.textPrimary,
            onBackgroundVariant = muted,
            surface = surface,
            onSurface = theme.textPrimary,
            surfaceVariant = elevated,
            onSurfaceSecondary = muted,
            onSurfaceVariantSummary = muted,
            onSurfaceVariantActions = muted,
            surfaceContainer = surface,
            onSurfaceContainer = theme.textPrimary,
            surfaceContainerHigh = elevated,
            onSurfaceContainerHigh = muted,
            surfaceContainerHighest = elevated,
            onSurfaceContainerHighest = theme.textPrimary,
            outline = theme.border,
            dividerLine = theme.border,
            sliderKeyPoint = com.endiq.turtlelauncher.context.LauncherThemeManager.alpha(theme.accent, 100),
            sliderKeyPointForeground = theme.onAccent,
            sliderBackground = com.endiq.turtlelauncher.context.LauncherThemeManager.alpha(muted, 45),
        )
    }

    @JvmStatic
    fun dpToPx(context: Context, dp: Float): Float {
        return dp * context.resources.displayMetrics.density
    }
}
