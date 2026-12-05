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
import com.endiq.turtlelauncher.setting.PerformanceSettings
import com.endiq.turtlelauncher.ui.settings.SettingsPageFragment
import com.endiq.turtlelauncher.ui.widget.SettingsEntry

/**
 * Performance page: frame rate, latency and the "FPS capped" fix.
 */
class PerformanceSettingsFragment : SettingsPageFragment() {

    override fun buildEntries(): List<SettingsEntry> = listOf(
        SettingsEntry.Header(R.string.xml_settings_performance),

        SettingsEntry.Toggle(
            titleRes = R.string.xml_settings_unlimited_fps,
            summaryRes = R.string.xml_settings_unlimited_fps_summary,
            unit = PerformanceSettings.unlimitedFps
        ),
        SettingsEntry.Toggle(
            titleRes = R.string.xml_settings_low_latency,
            summaryRes = R.string.xml_settings_low_latency_summary,
            unit = PerformanceSettings.lowLatencyRendering
        ),
        SettingsEntry.Toggle(
            titleRes = R.string.xml_settings_frame_pacing,
            unit = PerformanceSettings.framePacing
        ),
        SettingsEntry.Toggle(
            titleRes = R.string.xml_settings_frame_skipping,
            unit = PerformanceSettings.frameSkipping
        ),
        SettingsEntry.Toggle(
            titleRes = R.string.xml_settings_adaptive_frame_timing,
            unit = PerformanceSettings.adaptiveFrameTiming
        ),
        SettingsEntry.Toggle(
            titleRes = R.string.xml_settings_max_refresh_rate,
            summaryRes = R.string.xml_settings_max_refresh_rate_summary,
            unit = PerformanceSettings.requestMaxRefreshRate
        ),

        SettingsEntry.Header(R.string.xml_settings_memory),
        SettingsEntry.Toggle(
            titleRes = R.string.xml_settings_auto_memory_cleanup,
            unit = PerformanceSettings.autoMemoryCleanup
        )
    )
}
