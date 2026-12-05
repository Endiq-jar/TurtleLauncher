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

/**
 * FPS / latency controls.
 *
 * Ported from the old TurtleLauncher's "FPS Boost" group. `unlimitedFps` is the switch
 * behind the "Fix Fps Capped" fix: when on, the launcher stops imposing a swap interval
 * on the renderer and honours the display's peak refresh rate.
 */
object PerformanceSettings : SettingsRegistry() {

    /** Do not cap the frame rate at the display's nominal 60 Hz. */
    val unlimitedFps = boolSetting("unlimitedFps", false)

    /** Prefer lowest-latency swap behaviour over throughput. */
    val lowLatencyRendering = boolSetting("lowLatencyRendering", false)

    /** Spread frame delivery evenly instead of as fast as possible. */
    val framePacing = boolSetting("framePacing", false)

    /** Allow the renderer to drop frames to keep input latency down. */
    val frameSkipping = boolSetting("frameSkipping", false)

    /** Adapt frame timing to the measured frame time. */
    val adaptiveFrameTiming = boolSetting("adaptiveFrameTiming", true)

    /** Release unused native buffers periodically. */
    val autoMemoryCleanup = boolSetting("autoMemoryCleanup", false)

    /** Request the display's peak refresh rate while a game is in the foreground. */
    val requestMaxRefreshRate = boolSetting("requestMaxRefreshRate", false)
}
