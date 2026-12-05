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
 * Mod auto-maintenance and installer behaviour, ported from the old launcher's
 * "Mod Auto-Maintenance" group.
 */
object GameMaintenanceSettings : SettingsRegistry() {

    /** Install a mod's declared dependencies automatically. */
    val autoDependencyInstall = boolSetting("autoDependencyInstall", true)

    /** Check installed mods for updates on launch. */
    val autoModUpdateCheck = boolSetting("autoModUpdateCheck", true)

    /** Detect known mod conflicts before launching. */
    val modConflictDetection = boolSetting("modConflictDetection", true)

    /** Detect Forge/NeoForge mixin conflicts. */
    val forgeConflictDetection = boolSetting("forgeConflictDetection", true)

    /** Include performance data in the per-version summary. */
    val performanceHeatmapEnabled = boolSetting("performanceHeatmapEnabled", true)

    /** Trim background services while a game runs. */
    val backgroundServiceOptimization = boolSetting("backgroundServiceOptimization", true)

    /** Clean the cache directory periodically. */
    val autoCleanupEnabled = boolSetting("autoCleanupEnabled", true)

    /** Timestamp of the last automatic cleanup. */
    val lastAutoCleanupTime = longSetting("lastAutoCleanupTime", 0L)
}
