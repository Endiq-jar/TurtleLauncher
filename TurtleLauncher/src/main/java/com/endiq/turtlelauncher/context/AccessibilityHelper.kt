package com.endiq.turtlelauncher.context

import android.content.Context
import android.content.res.Configuration
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.setting.AllSettings

object AccessibilityHelper {
    @JvmStatic
    fun wrapContext(context: Context): Context {
        val percent = AllSettings.fontScale.getValue().coerceIn(50, 200)
        if (percent == 100) return context

        val configuration = Configuration(context.resources.configuration)
        configuration.fontScale = percent / 100f
        return context.createConfigurationContext(configuration)
    }

    @JvmStatic
    fun applyHighContrastOverlay(context: Context) {
        if (AllSettings.highContrastMode.getValue()) {
            context.theme.applyStyle(R.style.ThemeOverlay_Turtle_HighContrast, true)
        }
    }

    /**
     * Retained for call-site compatibility, but intentionally a no-op: 04b_30 is the
     * only font allowed in launcher UI, so a stored legacy `fontFamily` preference must
     * never swap in a system typeface again. BrandFont is applied imperatively after
     * inflation and therefore always wins over theme fontFamily attributes as well.
     */
    @JvmStatic
    fun applyFontFamilyOverride(context: Context) = Unit
}
