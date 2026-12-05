/*
 * Turtle Launcher
 * Copyright (C) 2025-2026 Endiq
 * Based on Zalith Launcher 2, Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.endiq.turtlelauncher.ui.screens.settings

import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.setting.AccessibilitySettings
import com.endiq.turtlelauncher.ui.settings.SettingsPageFragment
import com.endiq.turtlelauncher.ui.widget.SettingsEntry

/** Display and input accessibility. */
class AccessibilitySettingsFragment : SettingsPageFragment() {

    override fun buildEntries(): List<SettingsEntry> = listOf(
        SettingsEntry.Header(R.string.xml_settings_accessibility),

        SettingsEntry.Toggle(
            titleRes = R.string.xml_settings_compact_mode,
            unit = AccessibilitySettings.compactMode
        ),
        SettingsEntry.Toggle(
            titleRes = R.string.xml_settings_left_handed,
            unit = AccessibilitySettings.leftHandedMode
        ),
        SettingsEntry.IntSlider(
            titleRes = R.string.xml_settings_font_scale,
            unit = AccessibilitySettings.fontScale,
            from = 75,
            to = 200,
            step = 5,
            suffix = "%"
        ),
        SettingsEntry.Toggle(
            titleRes = R.string.xml_settings_high_contrast,
            unit = AccessibilitySettings.highContrastMode
        ),
        SettingsEntry.Options(
            titleRes = R.string.xml_settings_font_family,
            unit = AccessibilitySettings.fontFamily,
            options = listOf(
                "default" to "System default",
                "sans" to "Sans serif",
                "serif" to "Serif",
                "mono" to "Monospace"
            )
        )
    )
}
