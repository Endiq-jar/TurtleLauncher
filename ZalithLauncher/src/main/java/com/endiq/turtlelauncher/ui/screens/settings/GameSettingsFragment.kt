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
import com.endiq.turtlelauncher.databinding.FragmentSettingsGameBinding
import com.endiq.turtlelauncher.game.path.getGameHome
import com.endiq.turtlelauncher.setting.GameSettings
import com.endiq.turtlelauncher.ui.base.BaseScreenFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Game settings page (Java runtime, memory, JVM arguments, game directory).
 */
class GameSettingsFragment : BaseScreenFragment() {

    private lateinit var binding: FragmentSettingsGameBinding

    override fun createBinding(inflater: LayoutInflater, container: ViewGroup?) =
        FragmentSettingsGameBinding.inflate(inflater, container, false).also { binding = it }

    override fun onViewReady(savedInstanceState: Bundle?) {
        // Java runtime
        binding.rowJavaRuntime.setValueText(
            GameSettings.javaRuntime.getValue().ifBlank { "Auto" }
        )
        binding.rowJavaRuntime.setOnClickListener { showJavaRuntimeDialog() }

        // Memory allocation, capped by what the device can actually give us.
        val maxRam = com.endiq.turtlelauncher.utils.platform.getMaxMemoryForSettings(requireContext())
        val currentRam = GameSettings.ramAllocation.getValue() ?: 2048
        binding.rowMemory.configureSlider(
            valueFrom = 256f,
            valueTo = maxRam.toFloat(),
            step = 256f,
            value = currentRam.toFloat()
        )
        binding.rowMemory.setText(null, "$currentRam MB")
        binding.rowMemory.onSliderChange = { value ->
            GameSettings.ramAllocation.save(value.toInt())
            binding.rowMemory.setText(null, "${value.toInt()} MB")
        }

        // JVM arguments
        binding.rowJvmArgs.setValueText(
            GameSettings.jvmArgs.getValue().ifBlank { "Default" }
        )
        binding.rowJvmArgs.setOnClickListener { showJvmArgsDialog() }

        // Game directory
        binding.rowGameDirectory.setValueText(getGameHome().absolutePath)
    }

    private fun showJavaRuntimeDialog() {
        val runtimes = com.endiq.turtlelauncher.components.jre.Jre.entries
        val labels = (listOf("Auto") + runtimes.map { it.jreName }).toTypedArray()
        val current = GameSettings.javaRuntime.getValue()
        val checked = labels.indexOfFirst { it == current }.coerceAtLeast(0)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.settings_tab_java_manage)
            .setSingleChoiceItems(labels, checked) { dialog, which ->
                val value = if (which == 0) "" else runtimes[which - 1].jreName
                GameSettings.javaRuntime.save(value)
                binding.rowJavaRuntime.setValueText(labels[which])
                dialog.dismiss()
            }
            .setNegativeButton(R.string.generic_cancel, null)
            .show()
    }

    private fun showJvmArgsDialog() {
        val input = com.google.android.material.textfield.TextInputEditText(requireContext())
        input.setText(GameSettings.jvmArgs.getValue())
        input.hint = "-XX:+UseG1GC ..."
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("JVM arguments")
            .setView(input)
            .setPositiveButton(R.string.generic_save) { _, _ ->
                val value = input.text?.toString().orEmpty()
                GameSettings.jvmArgs.save(value)
                binding.rowJvmArgs.setValueText(value.ifBlank { "Default" })
            }
            .setNegativeButton(R.string.generic_cancel, null)
            .show()
    }
}
