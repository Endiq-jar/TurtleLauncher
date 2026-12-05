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
import com.endiq.turtlelauncher.databinding.FragmentSettingsRendererBinding
import com.endiq.turtlelauncher.game.renderer.Renderers
import com.endiq.turtlelauncher.setting.RendererSettings
import com.endiq.turtlelauncher.ui.base.BaseScreenFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Renderer settings page.
 *
 * XML/View replacement for the Compose settings "Renderer" tab. The renderer list and the
 * persisted values still come from [Renderers] / [RendererSettings]; only the presentation
 * is XML now.
 */
class RendererSettingsFragment : BaseScreenFragment() {

    private lateinit var binding: FragmentSettingsRendererBinding

    override fun createBinding(inflater: LayoutInflater, container: ViewGroup?) =
        FragmentSettingsRendererBinding.inflate(inflater, container, false).also { binding = it }

    override fun onViewReady(savedInstanceState: Bundle?) {
        binding.rowRendererName.setValueText(
            Renderers.getCurrentRenderer().getRendererId().ifBlank { "—" }
        )
        binding.rowRendererName.setOnClickListener { showRendererDialog() }

        // Resolution scale: persisted as a percentage in RendererSettings.resolutionRatio.
        binding.rowResolutionScale.configureSlider(
            valueFrom = 25f,
            valueTo = 300f,
            step = 5f,
            value = RendererSettings.resolutionRatio.getValue().toFloat()
        )
        binding.rowResolutionScale.setText(null, "${RendererSettings.resolutionRatio.getValue()}%")
        binding.rowResolutionScale.onSliderChange = { value ->
            RendererSettings.resolutionRatio.save(value.toInt())
            binding.rowResolutionScale.setText(null, "${value.toInt()}%")
        }

        binding.rowRendererSfpewLayer.setChecked(RendererSettings.sfpewPluginLayer.getValue())
        binding.rowRendererSfpewLayer.onCheckedChange = { checked ->
            RendererSettings.sfpewPluginLayer.save(checked)
        }

        binding.rowRendererSustained.setChecked(RendererSettings.sustainedPerformance.getValue())
        binding.rowRendererSustained.onCheckedChange = { checked ->
            RendererSettings.sustainedPerformance.save(checked)
        }

        binding.rowRendererFullscreen.setChecked(RendererSettings.gameFullScreen.getValue())
        binding.rowRendererFullscreen.onCheckedChange = { checked ->
            RendererSettings.gameFullScreen.save(checked)
        }

        binding.rowGraphicsApi.setValueText(RendererSettings.graphicsApi.getValue().name)
        binding.rowGraphicsApi.setOnClickListener { showGraphicsApiDialog() }
    }

    private fun showGraphicsApiDialog() {
        val entries = com.endiq.turtlelauncher.setting.enums.GraphicsApi.entries
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Graphics API")
            .setSingleChoiceItems(
                entries.map { it.name }.toTypedArray(),
                entries.indexOf(RendererSettings.graphicsApi.getValue())
            ) { dialog, which ->
                RendererSettings.graphicsApi.save(entries[which])
                binding.rowGraphicsApi.setValueText(entries[which].name)
                dialog.dismiss()
            }
            .setNegativeButton(R.string.generic_cancel, null)
            .show()
    }

    private fun showRendererDialog() {
        val renderers = Renderers.getRenderers()
        if (renderers.isEmpty()) return

        val labels = renderers.map { it.getRendererId() }.toTypedArray()
        val currentId = Renderers.getCurrentRenderer().getUniqueIdentifier()

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.settings_tab_renderer)
            .setSingleChoiceItems(
                labels,
                renderers.indexOfFirst { it.getUniqueIdentifier() == currentId }
            ) { dialog, which ->
                RendererSettings.renderer.save(renderers[which].getRendererId())
                binding.rowRendererName.setValueText(renderers[which].getRendererId())
                dialog.dismiss()
            }
            .setNegativeButton(R.string.generic_cancel, null)
            .show()
    }
}
