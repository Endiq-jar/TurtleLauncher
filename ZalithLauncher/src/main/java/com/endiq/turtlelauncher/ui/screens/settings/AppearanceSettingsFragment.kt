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

import android.content.Intent
import androidx.appcompat.app.AppCompatDelegate
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.setting.AppearanceSettings
import com.endiq.turtlelauncher.ui.settings.SettingsPageFragment
import com.endiq.turtlelauncher.ui.widget.SettingsEntry

/**
 * Appearance: theme, transitions, backgrounds and icon pack.
 */
class AppearanceSettingsFragment : SettingsPageFragment() {

    override fun buildEntries(): List<SettingsEntry> = listOf(
        SettingsEntry.Header(R.string.xml_settings_theme),

        SettingsEntry.Options(
            titleRes = R.string.xml_settings_theme_mode,
            unit = AppearanceSettings.launcherTheme,
            options = listOf(
                "system" to "Follow system",
                "light" to "Light",
                "dark" to "Dark"
            )
        ),

        SettingsEntry.Header(R.string.xml_settings_transitions),

        SettingsEntry.Toggle(
            titleRes = R.string.xml_settings_animations,
            unit = AppearanceSettings.animation
        ),
        SettingsEntry.IntSlider(
            titleRes = R.string.xml_settings_animation_speed,
            unit = AppearanceSettings.animationSpeed,
            from = 100,
            to = 1000,
            step = 50,
            suffix = " ms"
        ),
        SettingsEntry.Options(
            titleRes = R.string.xml_settings_enter_animation,
            unit = AppearanceSettings.animationEnter,
            options = listOf(
                "slide_up" to "Slide up",
                "slide_down" to "Slide down",
                "bounce" to "Bounce",
                "fade" to "Fade",
                "zoom" to "Zoom"
            )
        ),
        SettingsEntry.Options(
            titleRes = R.string.xml_settings_exit_animation,
            unit = AppearanceSettings.animationExit,
            options = listOf(
                "slide_up" to "Slide up",
                "slide_down" to "Slide down",
                "bounce" to "Bounce",
                "fade" to "Fade",
                "zoom" to "Zoom"
            )
        ),
        SettingsEntry.IntSlider(
            titleRes = R.string.xml_settings_page_opacity,
            unit = AppearanceSettings.pageOpacity,
            from = 20,
            to = 100,
            step = 5,
            suffix = "%"
        ),

        SettingsEntry.Header(R.string.xml_settings_background),
        SettingsEntry.Text(
            titleRes = R.string.xml_settings_background_image,
            unit = AppearanceSettings.customBackgroundPath,
            blankLabel = "Default",
            hint = "/storage/emulated/0/Pictures/background.png"
        ),
        SettingsEntry.Toggle(
            titleRes = R.string.xml_settings_background_video,
            summaryRes = R.string.xml_settings_background_video_summary,
            unit = AppearanceSettings.customBackgroundIsVideo
        ),
        SettingsEntry.Text(
            titleRes = R.string.xml_settings_icon_pack,
            unit = AppearanceSettings.iconPackPath,
            blankLabel = "Bundled",
            hint = "/storage/emulated/0/Download/icons.zip"
        )
    )

    override fun onResume() {
        super.onResume()
        // Theme changes take effect immediately, without a relaunch.
        when (AppearanceSettings.launcherTheme.getValue()) {
            "light" -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            "dark" -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
            else -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        }
    }
}
