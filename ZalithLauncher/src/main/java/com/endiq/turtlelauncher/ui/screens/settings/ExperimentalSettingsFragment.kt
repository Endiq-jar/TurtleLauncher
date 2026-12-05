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
import com.endiq.turtlelauncher.setting.ExperimentalSettings
import com.endiq.turtlelauncher.ui.settings.SettingsPageFragment
import com.endiq.turtlelauncher.ui.widget.SettingsEntry

/** Experimental switches that can break specific devices. */
class ExperimentalSettingsFragment : SettingsPageFragment() {

    override fun buildEntries(): List<SettingsEntry> = listOf(
        SettingsEntry.Header(R.string.xml_settings_experimental),

        SettingsEntry.Toggle(
            titleRes = R.string.xml_settings_dump_shaders,
            summaryRes = R.string.xml_settings_dump_shaders_summary,
            unit = ExperimentalSettings.dumpShaders
        ),
        SettingsEntry.Toggle(
            titleRes = R.string.xml_settings_fast_boot,
            unit = ExperimentalSettings.fastBoot
        ),
        SettingsEntry.Toggle(
            titleRes = R.string.xml_settings_background_prefetch,
            unit = ExperimentalSettings.backgroundAssetPrefetch
        ),
        SettingsEntry.Toggle(
            titleRes = R.string.xml_settings_smart_warm_start,
            unit = ExperimentalSettings.smartWarmStart
        ),
        SettingsEntry.Toggle(
            titleRes = R.string.xml_settings_offline_fallback,
            summaryRes = R.string.xml_settings_offline_fallback_summary,
            unit = ExperimentalSettings.offlineModeFallback
        ),

        SettingsEntry.Header(R.string.xml_settings_diagnostics),
        SettingsEntry.Toggle(
            titleRes = R.string.xml_settings_anr_detector,
            unit = ExperimentalSettings.anrDetectorEnabled
        ),
        SettingsEntry.IntSlider(
            titleRes = R.string.xml_settings_anr_timeout,
            unit = ExperimentalSettings.anrTimeoutMs,
            from = 1000,
            to = 20000,
            step = 500,
            suffix = " ms"
        )
    )
}
