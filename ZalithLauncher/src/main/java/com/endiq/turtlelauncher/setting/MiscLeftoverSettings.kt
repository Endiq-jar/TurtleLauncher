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

package com.endiq.turtlelauncher.setting

/**
 * Remaining old-launcher preferences.
 *
 * Keys and defaults are copied verbatim from the old TurtleLauncher's AllSettings, so
 * existing user data carries over with no migration step.
 */
object MiscLeftoverSettings : SettingsRegistry() {

    val javaArgs = stringSetting(
        "javaArgs",
        // No MaxGCPauseMillis here: PerformancePolicy supplies the pause target
        // (50/100ms) via the FPS-boost args. The old stock preset pinned 4ms,
        // which keeps G1 cycling almost constantly (CPU burn + heat, worst on
        // low-end chips), and forced AlwaysPreTouch unconditionally, bypassing
        // the isPreTouchSafe() heap-share guard the framePacing toggle applies.
        "-XX:+UseG1GC -XX:G1HeapRegionSize=32M " +
            "-XX:+UnlockExperimentalVMOptions -XX:G1NewSizePercent=40 -XX:G1ReservePercent=15 " +
            "-XX:+DisableExplicitGC -XX:+PerfDisableSharedMem -XX:+UseStringDeduplication"
    )
    val hudAlpha = intSetting("hudAlpha", 100)
    // The old launcher defaulted these to TurtleAiGemini.hasBuildKey(); feature/ai
    // has not been ported yet, so no build here ships a key — default them off.
    val aiAssistantCloudBrain = boolSetting("aiAssistantCloudBrain", false)
    val aiWebSearchEnabled = boolSetting("aiWebSearchEnabled", false)

}
