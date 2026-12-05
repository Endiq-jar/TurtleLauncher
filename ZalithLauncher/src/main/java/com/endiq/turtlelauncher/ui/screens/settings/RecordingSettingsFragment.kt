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
import com.endiq.turtlelauncher.setting.RecordingSettings
import com.endiq.turtlelauncher.ui.settings.SettingsPageFragment
import com.endiq.turtlelauncher.ui.widget.SettingsEntry

/** Screen-recording options. */
class RecordingSettingsFragment : SettingsPageFragment() {

    override fun buildEntries(): List<SettingsEntry> = listOf(
        SettingsEntry.Header(R.string.xml_settings_recording),

        SettingsEntry.IntSlider(
            titleRes = R.string.xml_settings_recording_fps,
            unit = RecordingSettings.recordingFrameRate,
            from = 15,
            to = 120,
            step = 5,
            suffix = " fps"
        ),
        SettingsEntry.IntSlider(
            titleRes = R.string.xml_settings_recording_bitrate,
            unit = RecordingSettings.recordingBitrateMbps,
            from = 1,
            to = 50,
            suffix = " Mbps"
        ),
        SettingsEntry.IntSlider(
            titleRes = R.string.xml_settings_recording_scale,
            unit = RecordingSettings.recordingResolutionScale,
            from = 25,
            to = 100,
            step = 5,
            suffix = "%"
        ),
        SettingsEntry.IntSlider(
            titleRes = R.string.xml_settings_recording_max_duration,
            summaryRes = R.string.xml_settings_recording_max_duration_summary,
            unit = RecordingSettings.recordingMaxDurationMin,
            from = 0,
            to = 240,
            step = 5,
            suffix = " min"
        ),
        SettingsEntry.Toggle(
            titleRes = R.string.xml_settings_recording_audio,
            unit = RecordingSettings.recordingCaptureAudio
        )
    )
}
