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
 * Shizuku / Sui integration.
 *
 * Shizuku is entirely optional: when it is absent the launcher runs exactly as before and
 * every privileged action is skipped.
 */
object ShizukuSettings : SettingsRegistry() {

    /** Master switch for the integration. */
    val shizukuEnabled = boolSetting("shizukuEnabled", true)

    /** Apply the keep-alive / priority tweaks automatically before each launch. */
    val shizukuAutoPerformance = boolSetting("shizukuAutoPerformance", true)
}
