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
 * CPU and memory tuning, ported from the old launcher's "Phone Settings" group.
 *
 * These only describe intent: the actual affinity / governor changes are applied through
 * [com.endiq.turtlelauncher.feature.shizuku.ShizukuActions], and are silently skipped when
 * Shizuku is unavailable.
 */
object CpuSettings : SettingsRegistry() {

    // ---- CPU ----

    /** Read the core topology from the device instead of guessing. */
    val autoDetectCores = boolSetting("autoDetectCores", true)

    /** Ignore the detected topology and use [manualCoreCount]. */
    val manualCoreOverride = boolSetting("manualCoreOverride", false)

    /** Number of cores to expose to the JVM when overriding. */
    val manualCoreCount = intSetting("manualCoreCount", 8)

    /** Pin the JVM to the big cores while a game runs. */
    val bigCoreAffinity = boolSetting("bigCoreAffinity", false)

    /** Let each instance override the core count. */
    val perInstanceCpuOverride = boolSetting("perInstanceCpuOverride", false)

    /** Show the advanced tuning rows. */
    val advancedCpuTuning = boolSetting("advancedCpuTuning", false)

    /** Apply scheduler hints to the game process. */
    val schedulerTuning = boolSetting("schedulerTuning", true)

    // ---- Memory ----

    /** Derive the heap size from installed RAM instead of asking. */
    val autoRamCalculator = boolSetting("autoRamCalculator", true)

    /** Use identical initial and maximum heap sizes. */
    val equalHeapSizes = boolSetting("equalHeapSizes", true)

    /** Coarse memory preset used when [autoRamCalculator] is off. */
    val ramPreset = stringSetting("ramPreset", "high")

    /** Watch for memory pressure and trim caches. */
    val memoryPressureMonitor = boolSetting("memoryPressureMonitor", false)

    /** Collect GC statistics for the diagnostics screen. */
    val gcStatistics = boolSetting("gcStatistics", false)
}
