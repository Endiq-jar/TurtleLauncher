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
import androidx.navigation.fragment.findNavController
import com.endiq.turtlelauncher.BuildConfig
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.databinding.FragmentSettingsBinding
import com.endiq.turtlelauncher.setting.LauncherSettings
import com.endiq.turtlelauncher.setting.enums.DarkMode
import com.endiq.turtlelauncher.ui.base.BaseScreenFragment
import com.endiq.turtlelauncher.ui.base.ThemeController
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Settings hub.
 *
 * XML/View replacement for the Compose `SettingsScreen` landing page. Every row is a
 * [com.endiq.turtlelauncher.ui.widget.SettingsRowView] declared in `fragment_settings.xml`.
 */
class SettingsFragment : BaseScreenFragment() {

    private lateinit var binding: FragmentSettingsBinding

    override fun createBinding(inflater: LayoutInflater, container: ViewGroup?) =
        FragmentSettingsBinding.inflate(inflater, container, false).also { binding = it }

    override fun onViewReady(savedInstanceState: Bundle?) {
        // ---- Appearance -------------------------------------------------------
        binding.rowDarkMode.setValueText(
            getString(
                when (LauncherSettings.launcherDarkMode.getValue()) {
                    DarkMode.Enable -> R.string.generic_enable
                    DarkMode.Disable -> R.string.generic_disable
                    DarkMode.FollowSystem -> R.string.generic_follow_system
                }
            )
        )
        binding.rowDarkMode.setOnClickListener { showDarkModeDialog() }

        binding.rowColorTheme.setValueText(
            LauncherSettings.launcherColorTheme.getValue().name
        )
        binding.rowColorTheme.setOnClickListener { showColorThemeDialog() }

        binding.rowLanguage.setValueText(
            LauncherSettings.launcherLanguage.getValue().name
        )

        // ---- Launcher ---------------------------------------------------------
        binding.rowFullscreen.setChecked(LauncherSettings.launcherFullScreen.getValue())
        binding.rowFullscreen.onCheckedChange = { checked ->
            LauncherSettings.launcherFullScreen.save(checked)
        }

        binding.rowRenderer.setOnClickListener {
            findNavController().navigate(R.id.action_settings_to_renderer)
        }
        binding.rowGame.setOnClickListener {
            findNavController().navigate(R.id.action_settings_to_game)
        }
        binding.rowControl.setOnClickListener {
            findNavController().navigate(R.id.action_settings_to_control)
        }
        binding.rowLauncherOptions.setOnClickListener {
            findNavController().navigate(R.id.action_settings_to_launcher)
        }

        // ---- Pages ported from the old TurtleLauncher ----
        binding.rowPerformance.setOnClickListener {
            findNavController().navigate(R.id.action_settings_to_performance)
        }
        binding.rowCpu.setOnClickListener {
            findNavController().navigate(R.id.action_settings_to_cpu)
        }
        binding.rowHud.setOnClickListener {
            findNavController().navigate(R.id.action_settings_to_hud)
        }
        binding.rowRecording.setOnClickListener {
            findNavController().navigate(R.id.action_settings_to_recording)
        }
        binding.rowAccessibility.setOnClickListener {
            findNavController().navigate(R.id.action_settings_to_accessibility)
        }
        binding.rowAppearance.setOnClickListener {
            findNavController().navigate(R.id.action_settings_to_appearance)
        }
        binding.rowExperimental.setOnClickListener {
            findNavController().navigate(R.id.action_settings_to_experimental)
        }
        binding.rowShizuku.setOnClickListener {
            findNavController().navigate(R.id.action_settings_to_shizuku)
        }
        binding.rowDiscordMusic.setOnClickListener {
            findNavController().navigate(R.id.action_settings_to_discord_music)
        }
        binding.rowAi.setOnClickListener {
            findNavController().navigate(R.id.action_settings_to_ai)
        }
        binding.rowGameLaunch.setOnClickListener {
            findNavController().navigate(R.id.action_settings_to_game_launch)
        }
        binding.rowMiscAdvanced.setOnClickListener {
            findNavController().navigate(R.id.action_settings_to_misc_advanced)
        }
        binding.rowDownloadUpdate.setOnClickListener {
            findNavController().navigate(R.id.action_settings_to_download_update)
        }

        // ---- About ------------------------------------------------------------
        binding.rowVersion.setValueText(BuildConfig.VERSION_NAME)
        binding.rowAbout.setOnClickListener {
            findNavController().navigate(R.id.action_settings_to_about)
        }
    }

    private fun showDarkModeDialog() {
        val options = arrayOf(
            getString(R.string.generic_follow_system),
            getString(R.string.generic_enable),
            getString(R.string.generic_disable)
        )
        val current = when (LauncherSettings.launcherDarkMode.getValue()) {
            DarkMode.FollowSystem -> 0
            DarkMode.Enable -> 1
            DarkMode.Disable -> 2
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.xml_settings_dark_mode)
            .setSingleChoiceItems(options, current) { dialog, which ->
                LauncherSettings.launcherDarkMode.save(
                    when (which) {
                        1 -> DarkMode.Enable
                        2 -> DarkMode.Disable
                        else -> DarkMode.FollowSystem
                    }
                )
                ThemeController.applyMode()
                dialog.dismiss()
                requireActivity().recreate()
            }
            .setNegativeButton(R.string.generic_cancel, null)
            .show()
    }

    private fun showColorThemeDialog() {
        val types = com.endiq.turtlelauncher.ui.theme.ColorThemeType.entries
        val labels = types.map { it.name.replace('_', ' ').lowercase()
            .replaceFirstChar { c -> c.uppercase() } }.toTypedArray()
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.xml_settings_color_theme)
            .setSingleChoiceItems(
                labels,
                types.indexOf(LauncherSettings.launcherColorTheme.getValue())
            ) { dialog, which ->
                LauncherSettings.launcherColorTheme.save(types[which])
                dialog.dismiss()
                requireActivity().recreate()
            }
            .setNegativeButton(R.string.generic_cancel, null)
            .show()
    }
}
