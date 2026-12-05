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

    val javaArgs = stringSetting("javaArgs", // No MaxGCPauseMillis here: PerformancePolicy supplies the pause target
            // (50/100ms)
    val hudAlpha = intSetting("hudAlpha", 100)
    val aiAssistantCloudBrain = boolSetting("aiAssistantCloudBrain", com.endiq.turtlelauncher.feature.ai.TurtleAiGemini.hasBuildKey()
    val aiWebSearchEnabled = boolSetting("aiWebSearchEnabled", com.endiq.turtlelauncher.feature.ai.TurtleAiGemini.hasBuildKey()

}
