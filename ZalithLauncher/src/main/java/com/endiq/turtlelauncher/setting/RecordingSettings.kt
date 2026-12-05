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

package com.endiq.turtlelauncher.setting

/** Screen-recording options. */
object RecordingSettings : SettingsRegistry() {

    /** Frames per second of the capture. */
    val recordingFrameRate = intSetting("recordingFrameRate", 30, 15, 120)

    /** Encoder bitrate in megabits per second. */
    val recordingBitrateMbps = intSetting("recordingBitrateMbps", 8, 1, 50)

    /** Output resolution as a percentage of the screen. */
    val recordingResolutionScale = intSetting("recordingResolutionScale", 100, 25, 100)

    /** Hard stop after this many minutes; 0 means unlimited. */
    val recordingMaxDurationMin = intSetting("recordingMaxDurationMin", 0, 0, 240)

    /** Capture device audio alongside the game. */
    val recordingCaptureAudio = boolSetting("recordingCaptureAudio", true)
}
