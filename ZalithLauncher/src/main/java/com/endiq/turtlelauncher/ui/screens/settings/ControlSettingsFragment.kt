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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.databinding.FragmentSettingsControlBinding
import com.endiq.turtlelauncher.game.control.ControlManager
import com.endiq.turtlelauncher.setting.ControlSettings
import com.endiq.turtlelauncher.ui.base.BaseScreenFragment
import kotlinx.coroutines.launch

/**
 * Control settings page: control layout selection, virtual mouse, gamepad and gyroscope.
 */
class ControlSettingsFragment : BaseScreenFragment() {

    private lateinit var binding: FragmentSettingsControlBinding

    override fun createBinding(inflater: LayoutInflater, container: ViewGroup?) =
        FragmentSettingsControlBinding.inflate(inflater, container, false).also { binding = it }

    override fun onViewReady(savedInstanceState: Bundle?) {
        binding.rowControlLayout.setOnClickListener { showLayoutDialog() }

        binding.rowVirtualMouse.setChecked(ControlSettings.physicalMouseMode.getValue())
        binding.rowVirtualMouse.onCheckedChange = { checked ->
            ControlSettings.physicalMouseMode.save(checked)
        }

        binding.rowGamepadSettings.setOnClickListener {
            showGamepadInfo()
        }

        binding.rowGyro.setChecked(ControlSettings.gyroscopeControl.getValue())
        binding.rowGyro.onCheckedChange = { checked ->
            ControlSettings.gyroscopeControl.save(checked)
        }

        observeLayouts()
    }

    private fun observeLayouts() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    ControlManager.selectedLayout.collect { layout ->
                        binding.rowControlLayout.setValueText(
                            layout?.file?.name ?: "Default layout"
                        )
                    }
                }
            }
        }
    }

    private fun showLayoutDialog() {
        val layouts = ControlManager.dataList.value
        if (layouts.isEmpty()) return
        val labels = layouts.map { it.file.name }.toTypedArray()
        val currentName = ControlManager.selectedLayout.value?.file?.name

        com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.settings_tab_control_manage)
            .setSingleChoiceItems(labels, labels.indexOf(currentName)) { dialog, which ->
                ControlManager.selectControl(layouts[which])
                binding.rowControlLayout.setValueText(layouts[which].file.name)
                dialog.dismiss()
            }
            .setNegativeButton(R.string.generic_cancel, null)
            .show()
    }

    private fun showGamepadInfo() {
        com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.settings_tab_gamepad)
            .setMessage("Connected controllers are detected automatically. Use the in-game " +
                    "remapper to bind buttons.")
            .setPositiveButton(R.string.generic_got_it, null)
            .show()
    }
}
