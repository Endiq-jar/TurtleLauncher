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
 * In-game HUD modules (CPS, keystrokes, mouse strokes, playtime…), ported from the old
 * launcher's HUD groups. The game-menu HUD settings live in [GameUiSettings].
 */
object HudSettings : SettingsRegistry() {

    /** Clicks per second counter. */
    val showCpsHud = boolSetting("showCpsHud", true)

    /** Keyboard visualiser. */
    val showKeystrokesHud = boolSetting("showKeystrokesHud", true)

    /** Mouse-button visualiser. */
    val showMousestrokesHud = boolSetting("showMousestrokesHud", true)

    /** Session stopwatch. */
    val showStopwatchHud = boolSetting("showStopwatchHud", false)

    /** Time spent in this world/session. */
    val showPlaytimeHud = boolSetting("showPlaytimeHud", false)

    /** CPU / RAM readout. */
    val showSystemResourcesHud = boolSetting("showSystemResourcesHud", false)

    /** Wall clock. */
    val showTimeHud = boolSetting("showTimeHud", false)

    /** RAM graph. */
    val showRamGraphHud = boolSetting("showRamGraphHud", false)

    /** Ping to the current server. */
    val showPingHud = boolSetting("showPingHud", false)

    /** Screenshot button. */
    val showScreenshotButtonHud = boolSetting("showScreenshotButtonHud", true)

    /** Scale of every HUD module, in percent. */
    val hudModuleScale = intSetting("hudModuleScale", 100, 50, 200)

    /** Per-module positions, serialised. */
    val hudModulePositions = stringSetting("hudModulePositions", "{}")

    /** Accumulated play time in milliseconds. */
    val totalPlaytimeMs = longSetting("totalPlaytimeMs", 0L)

    /** Per-day play time, serialised. */
    val dailyPlaytimeJson = stringSetting("dailyPlaytimeJson", "")
}
