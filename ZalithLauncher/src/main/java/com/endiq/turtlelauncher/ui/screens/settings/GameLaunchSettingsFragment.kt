/*
 * Turtle Launcher
 * Copyright (C) 2025-2026 Endiq
 * Based on Zalith Launcher 2, Copyright (C) 2025-2026 Movtery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.endiq.turtlelauncher.ui.screens.settings

import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.setting.GameLaunchSettings
import com.endiq.turtlelauncher.ui.settings.SettingsPageFragment
import com.endiq.turtlelauncher.ui.widget.SettingsEntry

/**
 * Game & Launch page, ported from the old TurtleLauncher.
 */
class GameLaunchSettingsFragment : SettingsPageFragment() {

    override fun buildEntries(): List<SettingsEntry> = listOf(
        SettingsEntry.Header(R.string.xml_game_launch_settings_launch_behaviour),
        SettingsEntry.Toggle(R.string.xml_setting_auto_set_game_language, GameLaunchSettings.autoSetGameLanguage),
        SettingsEntry.Toggle(R.string.xml_setting_game_language_overridden, GameLaunchSettings.gameLanguageOverridden),
        SettingsEntry.Text(R.string.xml_setting_set_game_language, GameLaunchSettings.setGameLanguage),
        SettingsEntry.Text(R.string.xml_setting_select_runtime_mode, GameLaunchSettings.selectRuntimeMode),
        SettingsEntry.Toggle(R.string.xml_setting_java_sandbox, GameLaunchSettings.javaSandbox),
        SettingsEntry.IntSlider(R.string.xml_setting_awt_canvas_size_cap, GameLaunchSettings.awtCanvasSizeCap, 0, 2880, step = 5),
        SettingsEntry.Toggle(R.string.xml_setting_local_skin_server_enabled, GameLaunchSettings.localSkinServerEnabled),
        SettingsEntry.Toggle(R.string.xml_setting_local_skin_server_lan_visible, GameLaunchSettings.localSkinServerLanVisible),
        SettingsEntry.Toggle(R.string.xml_setting_game_menu_show_memory, GameLaunchSettings.gameMenuShowMemory),
        SettingsEntry.Toggle(R.string.xml_setting_game_menu_show_native_memory, GameLaunchSettings.gameMenuShowNativeMemory),
        SettingsEntry.Toggle(R.string.xml_setting_game_menu_show_f_p_s, GameLaunchSettings.gameMenuShowFPS),
        SettingsEntry.Text(R.string.xml_setting_game_menu_memory_text, GameLaunchSettings.gameMenuMemoryText),
        SettingsEntry.Text(R.string.xml_setting_game_menu_location, GameLaunchSettings.gameMenuLocation),
        SettingsEntry.IntSlider(R.string.xml_setting_game_menu_info_refresh_rate, GameLaunchSettings.gameMenuInfoRefreshRate, 0, 1000, step = 5),
        SettingsEntry.IntSlider(R.string.xml_setting_game_menu_alpha, GameLaunchSettings.gameMenuAlpha, 0, 100, step = 5),
        SettingsEntry.Toggle(R.string.xml_setting_dark_mode_enabled, GameLaunchSettings.darkModeEnabled),
        SettingsEntry.Toggle(R.string.xml_setting_pvp_overlay_preset, GameLaunchSettings.pvpOverlayPreset),
    )
}
