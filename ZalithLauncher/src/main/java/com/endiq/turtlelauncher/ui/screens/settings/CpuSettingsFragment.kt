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
import com.endiq.turtlelauncher.setting.CpuSettings
import com.endiq.turtlelauncher.ui.settings.SettingsPageFragment
import com.endiq.turtlelauncher.ui.widget.SettingsEntry

/**
 * CPU and memory tuning page (the old launcher's "Phone settings").
 */
class CpuSettingsFragment : SettingsPageFragment() {

    override fun buildEntries(): List<SettingsEntry> = buildList {
        add(SettingsEntry.Header(R.string.xml_settings_cpu))

        add(
            SettingsEntry.Toggle(
                titleRes = R.string.xml_settings_auto_detect_cores,
                unit = CpuSettings.autoDetectCores
            )
        )
        add(
            SettingsEntry.Toggle(
                titleRes = R.string.xml_settings_manual_core_override,
                unit = CpuSettings.manualCoreOverride
            )
        )
        // Only meaningful when the override is on.
        if (CpuSettings.manualCoreOverride.getValue()) {
            add(
                SettingsEntry.IntSlider(
                    titleRes = R.string.xml_settings_core_count,
                    unit = CpuSettings.manualCoreCount,
                    from = 1,
                    to = 16
                )
            )
        }
        add(
            SettingsEntry.Toggle(
                titleRes = R.string.xml_settings_big_core_affinity,
                summaryRes = R.string.xml_settings_big_core_affinity_summary,
                unit = CpuSettings.bigCoreAffinity
            )
        )
        add(
            SettingsEntry.Toggle(
                titleRes = R.string.xml_settings_per_instance_cpu,
                unit = CpuSettings.perInstanceCpuOverride
            )
        )
        add(
            SettingsEntry.Toggle(
                titleRes = R.string.xml_settings_scheduler_tuning,
                unit = CpuSettings.schedulerTuning
            )
        )

        add(SettingsEntry.Header(R.string.xml_settings_memory))

        add(
            SettingsEntry.Toggle(
                titleRes = R.string.xml_settings_auto_ram,
                unit = CpuSettings.autoRamCalculator
            )
        )
        add(
            SettingsEntry.Toggle(
                titleRes = R.string.xml_settings_equal_heap,
                summaryRes = R.string.xml_settings_equal_heap_summary,
                unit = CpuSettings.equalHeapSizes
            )
        )
        add(
            SettingsEntry.Options(
                titleRes = R.string.xml_settings_ram_preset,
                unit = CpuSettings.ramPreset,
                options = listOf(
                    "low" to "Low",
                    "medium" to "Medium",
                    "high" to "High",
                    "extreme" to "Extreme"
                )
            )
        )
        add(
            SettingsEntry.Toggle(
                titleRes = R.string.xml_settings_memory_pressure_monitor,
                unit = CpuSettings.memoryPressureMonitor
            )
        )
        add(
            SettingsEntry.Toggle(
                titleRes = R.string.xml_settings_gc_statistics,
                unit = CpuSettings.gcStatistics
            )
        )
    }
}
