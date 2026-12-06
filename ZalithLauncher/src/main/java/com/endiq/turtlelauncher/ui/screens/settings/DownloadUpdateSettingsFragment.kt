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
import com.endiq.turtlelauncher.setting.LauncherDownloadSettings
import com.endiq.turtlelauncher.setting.ControlExtraSettings
import com.endiq.turtlelauncher.ui.settings.SettingsPageFragment
import com.endiq.turtlelauncher.ui.widget.SettingsEntry

/**
 * Downloads & Updates page, ported from the old TurtleLauncher.
 */
class DownloadUpdateSettingsFragment : SettingsPageFragment() {

    override fun buildEntries(): List<SettingsEntry> = listOf(
        SettingsEntry.Header(R.string.xml_download_update_settings_downloads),
        SettingsEntry.Toggle(R.string.xml_setting_check_libraries, LauncherDownloadSettings.checkLibraries),
        SettingsEntry.Toggle(R.string.xml_setting_verify_manifest, LauncherDownloadSettings.verifyManifest),
        SettingsEntry.Toggle(R.string.xml_setting_resource_image_cache, LauncherDownloadSettings.resourceImageCache),
        SettingsEntry.Toggle(R.string.xml_setting_add_full_resource_name, LauncherDownloadSettings.addFullResourceName),
        SettingsEntry.Text(R.string.xml_setting_download_source, LauncherDownloadSettings.downloadSource),
        SettingsEntry.IntSlider(R.string.xml_setting_max_download_threads, LauncherDownloadSettings.maxDownloadThreads, 0, 512, step = 5),
        SettingsEntry.Toggle(R.string.xml_setting_enable_log_output, LauncherDownloadSettings.enableLogOutput),
        SettingsEntry.Toggle(R.string.xml_setting_quit_launcher, LauncherDownloadSettings.quitLauncher),
        SettingsEntry.Toggle(R.string.xml_setting_accept_pre_release_updates, LauncherDownloadSettings.acceptPreReleaseUpdates),
        SettingsEntry.Toggle(R.string.xml_setting_auto_check_plugin_updates, LauncherDownloadSettings.autoCheckPluginUpdates),
        SettingsEntry.Info(
            R.string.xml_setting_last_plugin_update_check,
            value = { _ ->
                val timestamp = LauncherDownloadSettings.lastPluginUpdateCheck.getValue()
                if (timestamp <= 0L) "-"
                else java.text.DateFormat.getDateTimeInstance().format(java.util.Date(timestamp))
            }
        ),
        SettingsEntry.Toggle(R.string.xml_setting_auto_check_for_updates, LauncherDownloadSettings.autoCheckForUpdates),

        SettingsEntry.Header(R.string.xml_download_update_settings_gestures_controls),
        SettingsEntry.Toggle(R.string.xml_setting_disable_gestures, ControlExtraSettings.disableGestures),
        SettingsEntry.Toggle(R.string.xml_setting_disable_double_tap, ControlExtraSettings.disableDoubleTap),
        SettingsEntry.Toggle(R.string.xml_setting_control_switcher_enabled, ControlExtraSettings.controlSwitcherEnabled),
        SettingsEntry.IntSlider(R.string.xml_setting_time_long_press_trigger, ControlExtraSettings.timeLongPressTrigger, 0, 1200, step = 5),
        SettingsEntry.IntSlider(R.string.xml_setting_button_scale, ControlExtraSettings.buttonScale, 0, 100, step = 5),
        SettingsEntry.Toggle(R.string.xml_setting_button_all_caps, ControlExtraSettings.buttonAllCaps),
        SettingsEntry.IntSlider(R.string.xml_setting_mouse_scale, ControlExtraSettings.mouseScale, 0, 100, step = 5),
        SettingsEntry.IntSlider(R.string.xml_setting_mouse_speed, ControlExtraSettings.mouseSpeed, 0, 100, step = 5),
        SettingsEntry.Toggle(R.string.xml_setting_virtual_mouse_start, ControlExtraSettings.virtualMouseStart),
        SettingsEntry.Text(R.string.xml_setting_custom_mouse, ControlExtraSettings.customMouse),
    )
}
