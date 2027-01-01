package app.endiq.turtlelauncher.ui.miuix;

import android.content.Context;

import app.endiq.turtlelauncher.context.LauncherThemeManager;

/**
 * Miuix Design System theme tokens ported directly from
 * {@code top.yukonga.miuix.kmp.theme.Colors} and {@code ...theme.TextStyles}.
 * The selected launcher preset drives the live color scheme, exactly like the
 * source: every Miuix-drawn component renders in the active preset palette.
 */
public final class MiuixTheme {

    private MiuixTheme() {
    }

    public static final class MiuixColorScheme {
        public final int primary;
        public final int onPrimary;
        public final int primaryVariant;
        public final int onPrimaryVariant;
        public final int primaryContainer;
        public final int onPrimaryContainer;
        public final int disabledPrimary;
        public final int disabledOnPrimary;
        public final int disabledPrimaryButton;
        public final int disabledOnPrimaryButton;
        public final int disabledPrimarySlider;
        public final int secondary;
        public final int onSecondary;
        public final int secondaryVariant;
        public final int onSecondaryVariant;
        public final int disabledSecondary;
        public final int disabledOnSecondary;
        public final int disabledSecondaryVariant;
        public final int disabledOnSecondaryVariant;
        public final int secondaryContainer;
        public final int onSecondaryContainer;
        public final int secondaryContainerVariant;
        public final int onSecondaryContainerVariant;
        public final int tertiaryContainer;
        public final int onTertiaryContainer;
        public final int tertiaryContainerVariant;
        public final int background;
        public final int onBackground;
        public final int onBackgroundVariant;
        public final int surface;
        public final int onSurface;
        public final int surfaceVariant;
        public final int onSurfaceSecondary;
        public final int onSurfaceVariantSummary;
        public final int onSurfaceVariantActions;
        public final int disabledOnSurface;
        public final int surfaceContainer;
        public final int onSurfaceContainer;
        public final int surfaceContainerHigh;
        public final int onSurfaceContainerHigh;
        public final int surfaceContainerHighest;
        public final int onSurfaceContainerHighest;
        public final int outline;
        public final int dividerLine;
        public final int windowDimming;
        public final int error;
        public final int onError;
        public final int errorContainer;
        public final int onErrorContainer;
        public final int sliderKeyPoint;
        public final int sliderKeyPointForeground;
        public final int sliderBackground;

        public MiuixColorScheme(int primary, int onPrimary, int primaryVariant, int onPrimaryVariant,
                                int primaryContainer, int onPrimaryContainer, int disabledPrimary,
                                int disabledOnPrimary, int disabledPrimaryButton, int disabledOnPrimaryButton,
                                int disabledPrimarySlider, int secondary, int onSecondary, int secondaryVariant,
                                int onSecondaryVariant, int disabledSecondary, int disabledOnSecondary,
                                int disabledSecondaryVariant, int disabledOnSecondaryVariant, int secondaryContainer,
                                int onSecondaryContainer, int secondaryContainerVariant,
                                int onSecondaryContainerVariant, int tertiaryContainer, int onTertiaryContainer,
                                int tertiaryContainerVariant, int background, int onBackground,
                                int onBackgroundVariant, int surface, int onSurface, int surfaceVariant,
                                int onSurfaceSecondary, int onSurfaceVariantSummary, int onSurfaceVariantActions,
                                int disabledOnSurface, int surfaceContainer, int onSurfaceContainer,
                                int surfaceContainerHigh, int onSurfaceContainerHigh, int surfaceContainerHighest,
                                int onSurfaceContainerHighest, int outline, int dividerLine, int windowDimming,
                                int error, int onError, int errorContainer, int onErrorContainer,
                                int sliderKeyPoint, int sliderKeyPointForeground, int sliderBackground) {
            this.primary = primary;
            this.onPrimary = onPrimary;
            this.primaryVariant = primaryVariant;
            this.onPrimaryVariant = onPrimaryVariant;
            this.primaryContainer = primaryContainer;
            this.onPrimaryContainer = onPrimaryContainer;
            this.disabledPrimary = disabledPrimary;
            this.disabledOnPrimary = disabledOnPrimary;
            this.disabledPrimaryButton = disabledPrimaryButton;
            this.disabledOnPrimaryButton = disabledOnPrimaryButton;
            this.disabledPrimarySlider = disabledPrimarySlider;
            this.secondary = secondary;
            this.onSecondary = onSecondary;
            this.secondaryVariant = secondaryVariant;
            this.onSecondaryVariant = onSecondaryVariant;
            this.disabledSecondary = disabledSecondary;
            this.disabledOnSecondary = disabledOnSecondary;
            this.disabledSecondaryVariant = disabledSecondaryVariant;
            this.disabledOnSecondaryVariant = disabledOnSecondaryVariant;
            this.secondaryContainer = secondaryContainer;
            this.onSecondaryContainer = onSecondaryContainer;
            this.secondaryContainerVariant = secondaryContainerVariant;
            this.onSecondaryContainerVariant = onSecondaryContainerVariant;
            this.tertiaryContainer = tertiaryContainer;
            this.onTertiaryContainer = onTertiaryContainer;
            this.tertiaryContainerVariant = tertiaryContainerVariant;
            this.background = background;
            this.onBackground = onBackground;
            this.onBackgroundVariant = onBackgroundVariant;
            this.surface = surface;
            this.onSurface = onSurface;
            this.surfaceVariant = surfaceVariant;
            this.onSurfaceSecondary = onSurfaceSecondary;
            this.onSurfaceVariantSummary = onSurfaceVariantSummary;
            this.onSurfaceVariantActions = onSurfaceVariantActions;
            this.disabledOnSurface = disabledOnSurface;
            this.surfaceContainer = surfaceContainer;
            this.onSurfaceContainer = onSurfaceContainer;
            this.surfaceContainerHigh = surfaceContainerHigh;
            this.onSurfaceContainerHigh = onSurfaceContainerHigh;
            this.surfaceContainerHighest = surfaceContainerHighest;
            this.onSurfaceContainerHighest = onSurfaceContainerHighest;
            this.outline = outline;
            this.dividerLine = dividerLine;
            this.windowDimming = windowDimming;
            this.error = error;
            this.onError = onError;
            this.errorContainer = errorContainer;
            this.onErrorContainer = onErrorContainer;
            this.sliderKeyPoint = sliderKeyPoint;
            this.sliderKeyPointForeground = sliderKeyPointForeground;
            this.sliderBackground = sliderBackground;
        }
    }

    /**
     * Miuix darkColorScheme defaults. {@link #colors(Context)} replaces most roles
     * from the active launcher preset; this remains the null-context fallback.
     */
    public static final MiuixColorScheme DARK_COLOR_SCHEME = new MiuixColorScheme(
            0xFF00E5C4, 0xFF06231E, 0xFF00B89A, 0xFFB3F7EE,
            0xFF103A36, 0xFFB3F7EE, 0x6600E5C4,
            0xFF4A566B, 0x6600E5C4, 0xFF4A566B,
            0x4D00E5C4, 0xFF8B7CF6, 0xFF1A1340, 0xFF162238,
            0xFF7B8AA3, 0xFF162238, 0xFF4A566B,
            0xFF162238, 0xFF4A566B, 0xFF241D4D,
            0xFFC9C0F8, 0xFF162238, 0xFF7B8AA3,
            0xFF1C2A40, 0xFFC9C0F8, 0xFF162238,
            0xFF0A0E1A, 0xE6E8ECF4, 0xFF7B8AA3,
            0xFF101A2E, 0xFFE8ECF4, 0xFF162238,
            0xCCE8ECF4, 0x807B8AA3, 0x667B8AA3,
            0xFF4A566B, 0xFF101A2E, 0xE6E8ECF4,
            0xFF132035, 0xFF4A566B, 0xFF162238,
            0xFFE8ECF4, 0xFF1E2D45, 0xFF1E2D45,
            0x99000000, 0xFFF87171, 0xFF0A0E1A,
            0xFF3A1520, 0xFFFFD5D9, 0x4D00E5C4,
            0xFFFFFFFF, 0x267B8AA3);

    /** Typography sizes in sp from Miuix TextStyles. */
    public static final class TextSizesSp {
        public static final float MAIN = 17f;
        public static final float PARAGRAPH = 17f;
        public static final float BODY1 = 16f;
        public static final float BODY2 = 14f;
        public static final float BUTTON = 17f;
        public static final float FOOTNOTE1 = 13f;
        public static final float FOOTNOTE2 = 11f;
        public static final float HEADLINE1 = 17f;
        public static final float HEADLINE2 = 16f;
        public static final float SUBTITLE = 14f;
        public static final float TITLE1 = 32f;
        public static final float TITLE2 = 24f;
        public static final float TITLE3 = 20f;
        public static final float TITLE4 = 18f;

        private TextSizesSp() {
        }
    }

    /** Standard Miuix component corner radii in dp. */
    public static final class CornerRadiiDp {
        public static final float CARD = 16f;
        public static final float BUTTON = 16f;
        public static final float TEXT_FIELD = 16f;
        public static final float TAB_ROW = 12f;
        public static final float TAB_INDICATOR = 8f;
        public static final float DIALOG = 32f;
        public static final float POPUP = 20f;

        private CornerRadiiDp() {
        }
    }

    /** Standard Miuix indication overlay alphas. */
    public static final class IndicationAlpha {
        public static final float HOVER = 0.06f;
        public static final float FOCUS = 0.08f;
        public static final float PRESS = 0.10f;
        public static final float HOLD_DOWN = 0.10f;

        private IndicationAlpha() {
        }
    }

    public static boolean isDarkMode(Context context) {
        return context == null || !LauncherThemeManager.current(context).light;
    }

    public static MiuixColorScheme colors(Context context) {
        // Null is used by resource-independent callers/tests and keeps the stable dark default.
        if (context == null) {
            return DARK_COLOR_SCHEME;
        }
        LauncherThemeManager.Preset theme = LauncherThemeManager.current(context);
        int muted = theme.textSecondary;
        int surface = theme.surface;
        int elevated = theme.surfaceElevated;
        int accentVariant = LauncherThemeManager.blend(theme.accent, theme.top, .22f);
        int accentContainer = LauncherThemeManager.blend(theme.accent, theme.top, .72f);
        int secondaryContainer = LauncherThemeManager.blend(theme.highlight, theme.top, .72f);
        MiuixColorScheme d = DARK_COLOR_SCHEME;
        return new MiuixColorScheme(
                theme.accent,
                theme.onAccent,
                accentVariant,
                LauncherThemeManager.readableForeground(accentVariant),
                accentContainer,
                theme.textPrimary,
                LauncherThemeManager.alpha(theme.accent, 102),
                muted,
                LauncherThemeManager.alpha(theme.accent, 102),
                muted,
                d.disabledPrimarySlider,
                theme.highlight,
                LauncherThemeManager.readableForeground(theme.highlight),
                elevated,
                muted,
                surface,
                muted,
                surface,
                muted,
                secondaryContainer,
                theme.textPrimary,
                surface,
                muted,
                elevated,
                theme.textPrimary,
                surface,
                theme.top,
                theme.textPrimary,
                muted,
                surface,
                theme.textPrimary,
                elevated,
                muted,
                muted,
                muted,
                muted,
                surface,
                theme.textPrimary,
                elevated,
                muted,
                elevated,
                theme.textPrimary,
                theme.border,
                theme.border,
                d.windowDimming,
                d.error,
                d.onError,
                d.errorContainer,
                d.onErrorContainer,
                LauncherThemeManager.alpha(theme.accent, 100),
                theme.onAccent,
                LauncherThemeManager.alpha(muted, 45));
    }

    public static float dpToPx(Context context, float dp) {
        return dp * context.getResources().getDisplayMetrics().density;
    }
}
