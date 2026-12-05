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

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.databinding.FragmentSettingsLauncherBinding
import com.endiq.turtlelauncher.setting.LauncherSettings
import com.endiq.turtlelauncher.ui.base.BaseScreenFragment

/**
 * Launcher options page: background appearance and launcher behaviour.
 */
class LauncherSettingsFragment : BaseScreenFragment() {

    private lateinit var binding: FragmentSettingsLauncherBinding

    override fun createBinding(inflater: LayoutInflater, container: ViewGroup?) =
        FragmentSettingsLauncherBinding.inflate(inflater, container, false).also { binding = it }

    override fun onViewReady(savedInstanceState: Bundle?) {
        // ---- Background -------------------------------------------------------
        val opacity = LauncherSettings.launcherBackgroundOpacity.getValue()
        binding.rowBackgroundOpacity.configureSlider(
            valueFrom = 20f, valueTo = 100f, step = 5f, value = opacity.toFloat()
        )
        binding.rowBackgroundOpacity.setText(null, "$opacity%")
        binding.rowBackgroundOpacity.onSliderChange = { value ->
            LauncherSettings.launcherBackgroundOpacity.save(value.toInt())
            binding.rowBackgroundOpacity.setText(null, "${value.toInt()}%")
        }

        val blur = LauncherSettings.backgroundBlur.getValue()
        binding.rowBackgroundBlur.configureSlider(
            valueFrom = 0f, valueTo = 40f, step = 1f, value = blur.toFloat()
        )
        binding.rowBackgroundBlur.setText(null, "$blur dp")
        binding.rowBackgroundBlur.onSliderChange = { value ->
            LauncherSettings.backgroundBlur.save(value.toInt())
            binding.rowBackgroundBlur.setText(null, "${value.toInt()} dp")
        }

        // ---- Behaviour --------------------------------------------------------
        binding.rowAnimate.setChecked(LauncherSettings.launcherSwapAnimEnabled.getValue())
        binding.rowAnimate.onCheckedChange = { checked ->
            LauncherSettings.launcherSwapAnimEnabled.save(checked)
        }

        binding.rowFestival.setChecked(LauncherSettings.launcherFestivalEffects.getValue())
        binding.rowFestival.onCheckedChange = { checked ->
            LauncherSettings.launcherFestivalEffects.save(checked)
        }

        binding.rowLogRetention.setValueText(
            "${LauncherSettings.launcherLogRetentionDays.getValue()} days"
        )
    }
}
