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
import com.endiq.turtlelauncher.setting.HudSettings
import com.endiq.turtlelauncher.ui.settings.SettingsPageFragment
import com.endiq.turtlelauncher.ui.widget.SettingsEntry

/**
 * In-game HUD modules.
 */
class HudSettingsFragment : SettingsPageFragment() {

    override fun buildEntries(): List<SettingsEntry> = listOf(
        SettingsEntry.Header(R.string.xml_settings_hud_modules),

        SettingsEntry.Toggle(R.string.xml_settings_hud_cps, HudSettings.showCpsHud),
        SettingsEntry.Toggle(R.string.xml_settings_hud_keystrokes, HudSettings.showKeystrokesHud),
        SettingsEntry.Toggle(R.string.xml_settings_hud_mousestrokes, HudSettings.showMousestrokesHud),
        SettingsEntry.Toggle(R.string.xml_settings_hud_stopwatch, HudSettings.showStopwatchHud),
        SettingsEntry.Toggle(R.string.xml_settings_hud_playtime, HudSettings.showPlaytimeHud),
        SettingsEntry.Toggle(R.string.xml_settings_hud_resources, HudSettings.showSystemResourcesHud),
        SettingsEntry.Toggle(R.string.xml_settings_hud_time, HudSettings.showTimeHud),
        SettingsEntry.Toggle(R.string.xml_settings_hud_ram_graph, HudSettings.showRamGraphHud),
        SettingsEntry.Toggle(R.string.xml_settings_hud_ping, HudSettings.showPingHud),
        SettingsEntry.Toggle(R.string.xml_settings_hud_screenshot, HudSettings.showScreenshotButtonHud),

        SettingsEntry.Header(R.string.xml_settings_hud_scale),
        SettingsEntry.IntSlider(
            titleRes = R.string.xml_settings_hud_scale,
            unit = HudSettings.hudModuleScale,
            from = 50,
            to = 200,
            step = 5,
            suffix = "%"
        )
    )
}
