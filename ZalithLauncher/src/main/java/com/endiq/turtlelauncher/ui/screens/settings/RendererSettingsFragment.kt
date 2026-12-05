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
import android.view.View
import android.view.ViewGroup
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.databinding.FragmentSettingsRendererBinding
import com.endiq.turtlelauncher.game.plugin.Plugin
import com.endiq.turtlelauncher.game.plugin.driver.DriverPluginManager
import com.endiq.turtlelauncher.game.renderer.ConfigurableRenderer
import com.endiq.turtlelauncher.game.renderer.Renderers
import com.endiq.turtlelauncher.game.renderer.config.ResolvedRendererConfig
import com.endiq.turtlelauncher.game.renderer.config.resolveRendererConfig
import com.endiq.turtlelauncher.game.version.installed.GraphicsApi
import com.endiq.turtlelauncher.setting.RendererSettings
import com.endiq.turtlelauncher.setting.enums.ResolutionRule
import com.endiq.turtlelauncher.ui.base.BaseScreenFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Renderer settings page.
 *
 * XML/View replacement for the Compose `RendererSettingsScreen`. The renderer list,
 * per-renderer configuration specs and the persisted values all still come from
 * [Renderers] / [RendererSettings]; only the presentation is XML now.
 *
 * MobileGlues is `supportsSfpewByDefault`, so the SFPEW rows below are what actually
 * turn SimpleFPEWrapper on for it; the renderer-config dialog exposes the rest of the
 * MobileGlues surface (ANGLE backend, MultiDraw order, reported GL version, ...).
 */
class RendererSettingsFragment : BaseScreenFragment() {

    private companion object {
        /** Sanity bound for user-entered render dimensions. */
        const val MAX_RESOLUTION = 16384
    }

    private lateinit var binding: FragmentSettingsRendererBinding

    /** Renderer currently selected by [RendererSettings.renderer]. */
    private val currentRenderer
        get() = Renderers.getCurrentRenderer()

    /** Resolved config of the current renderer, or null for non-configurable ones. */
    private var resolvedConfig: ResolvedRendererConfig? = null

    override fun createBinding(inflater: LayoutInflater, container: ViewGroup?) =
        FragmentSettingsRendererBinding.inflate(inflater, container, false).also { binding = it }

    override fun onViewReady(savedInstanceState: Bundle?) {
        resolvedConfig = (currentRenderer as? ConfigurableRenderer)?.let {
            resolveRendererConfig(it.getUniqueIdentifier(), it.configSpec)
        }

        bindRendererSelector()
        bindSfpew()
        bindVulkanDriver()
        bindGraphicsApi()
        bindResolution()
        bindDisplayBehaviour()
        bindRendererConfig()
    }

    // ---------------------------------------------------------------- renderer list

    private fun bindRendererSelector() {
        binding.rowRendererName.setValueText(currentRenderer.getRendererName())
        binding.rowRendererName.setOnClickListener {
            val renderers = Renderers.getRenderers()
            if (renderers.isEmpty()) return@setOnClickListener

            val labels = renderers.map { renderer ->
                val version = renderer.getMinMCVersion(resolvedConfig)
                if (version == null) renderer.getRendererName()
                else "${renderer.getRendererName()} ($version+)"
            }.toTypedArray()
            val currentId = currentRenderer.getUniqueIdentifier()

            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.settings_renderer_global_renderer_title)
                .setSingleChoiceItems(
                    labels,
                    renderers.indexOfFirst { it.getUniqueIdentifier() == currentId }
                ) { dialog, which ->
                    val picked = renderers[which]
                    RendererSettings.renderer.save(picked.getRendererId())
                    Renderers.setCurrentRenderer(picked.getUniqueIdentifier())
                    dialog.dismiss()
                    // Re-enter so every dependent row reflects the new renderer.
                    onViewReady(null)
                }
                .setNegativeButton(R.string.generic_cancel, null)
                .show()
        }
    }

    // ---------------------------------------------------------------- SFPEW

    private fun bindSfpew() {
        val renderer = currentRenderer

        binding.rowRendererSfpewLayer.setChecked(RendererSettings.sfpewPluginLayer.getValue())
        binding.rowRendererSfpewLayer.onCheckedChange = { checked ->
            RendererSettings.sfpewPluginLayer.save(checked)
            updateSfpewRelaxedEnabled()
        }

        binding.rowRendererSfpewRelaxed.setChecked(RendererSettings.sfpewRelaxedContext.getValue())
        binding.rowRendererSfpewRelaxed.onCheckedChange = { checked ->
            RendererSettings.sfpewRelaxedContext.save(checked)
        }

        // The plugin-layer switch only means anything for renderer plugins that do not
        // declare SFPEW support themselves; built-in renderers (MobileGlues) always do.
        val supportsByDefault = renderer.supportsSfpewByDefault()
        binding.rowRendererSfpewLayer.isEnabled = !supportsByDefault || renderer is Plugin
        updateSfpewRelaxedEnabled()
    }

    private fun updateSfpewRelaxedEnabled() {
        binding.rowRendererSfpewRelaxed.isEnabled =
            RendererSettings.sfpewPluginLayer.getValue()
    }

    // ---------------------------------------------------------------- Vulkan driver

    private fun bindVulkanDriver() {
        val drivers = DriverPluginManager.getDriverList()
        val current = RendererSettings.vulkanDriver.getValue()

        binding.rowRendererVulkanDriver.setValueText(
            drivers.firstOrNull { it.name == current }?.name ?: current
        )
        binding.rowRendererVulkanDriver.setOnClickListener {
            val names = drivers.map { it.name }
            if (names.isEmpty()) return@setOnClickListener
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.settings_renderer_global_vulkan_driver_title)
                .setSingleChoiceItems(
                    names.toTypedArray(),
                    names.indexOf(current)
                ) { dialog, which ->
                    RendererSettings.vulkanDriver.save(names[which])
                    binding.rowRendererVulkanDriver.setValueText(names[which])
                    dialog.dismiss()
                }
                .setNegativeButton(R.string.generic_cancel, null)
                .show()
        }

        val systemDriver = RendererSettings.zinkPreferSystemDriver.getValue()
        binding.rowRendererZinkSystemDriver.setChecked(systemDriver)
        binding.rowRendererZinkSystemDriver.onCheckedChange = { checked ->
            if (checked) {
                // Same guard as the Compose screen: the system driver is broken on Adreno.
                if (isAdreno()) {
                    MaterialAlertDialogBuilder(requireContext())
                        .setMessage(R.string.settings_renderer_zink_driver_adreno)
                        .setPositiveButton(R.string.generic_confirm) { _, _ ->
                            RendererSettings.zinkPreferSystemDriver.save(true)
                            binding.rowRendererZinkSystemDriver.setChecked(true)
                        }
                        .setNegativeButton(R.string.generic_cancel) { _, _ ->
                            binding.rowRendererZinkSystemDriver.setChecked(false)
                        }
                        .setOnCancelListener {
                            binding.rowRendererZinkSystemDriver.setChecked(false)
                        }
                        .show()
                } else {
                    RendererSettings.zinkPreferSystemDriver.save(true)
                }
            } else {
                RendererSettings.zinkPreferSystemDriver.save(false)
            }
        }
    }

    private fun isAdreno(): Boolean =
        android.opengl.GLES20.glGetString(android.opengl.GLES20.GL_RENDERER)
            ?.contains("Adreno", ignoreCase = true) == true

    // ---------------------------------------------------------------- graphics API

    private fun bindGraphicsApi() {
        binding.rowGraphicsApi.setValueText(
            RendererSettings.graphicsApi.getValue().displayName.ifEmpty {
                getString(R.string.generic_default)
            }
        )
        binding.rowGraphicsApi.setOnClickListener {
            val entries = GraphicsApi.entries
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.settings_tab_renderer)
                .setSingleChoiceItems(
                    entries.map { it.displayName.ifEmpty { getString(R.string.generic_default) } }
                        .toTypedArray(),
                    entries.indexOf(RendererSettings.graphicsApi.getValue())
                ) { dialog, which ->
                    RendererSettings.graphicsApi.save(entries[which])
                    binding.rowGraphicsApi.setValueText(
                        entries[which].displayName.ifEmpty { getString(R.string.generic_default) }
                    )
                    dialog.dismiss()
                }
                .setNegativeButton(R.string.generic_cancel, null)
                .show()
        }
    }

    // ---------------------------------------------------------------- resolution

    private fun bindResolution() {
        binding.rowResolutionRule.setValueText(
            getString(RendererSettings.resolutionRule.getValue().nameRes)
        )
        binding.rowResolutionRule.setOnClickListener {
            val entries = ResolutionRule.entries
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.settings_renderer_resolution_rule_title)
                .setSingleChoiceItems(
                    entries.map { getString(it.nameRes) }.toTypedArray(),
                    entries.indexOf(RendererSettings.resolutionRule.getValue())
                ) { dialog, which ->
                    RendererSettings.resolutionRule.save(entries[which])
                    binding.rowResolutionRule.setValueText(getString(entries[which].nameRes))
                    dialog.dismiss()
                    updateResolutionRows()
                }
                .setNegativeButton(R.string.generic_cancel, null)
                .show()
        }

        // Percentage scale, persisted through RendererSettings.resolutionRatio.
        binding.rowResolutionScale.configureSlider(
            valueFrom = 25f,
            valueTo = 300f,
            step = 5f,
            value = RendererSettings.resolutionRatio.getValue().toFloat()
        )
        binding.rowResolutionScale.onSliderChange = { value ->
            val percent = value.toInt().coerceIn(25, 300)
            RendererSettings.resolutionRatio.save(percent)
            binding.rowResolutionScale.setText(null, "$percent%")
        }
        binding.rowResolutionScale.setText(null, "${RendererSettings.resolutionRatio.getValue()}%")

        updateResolutionRows()
    }

    /**
     * Only the row matching the active [ResolutionRule] is operative; the other is dimmed.
     */
    private fun updateResolutionRows() {
        val percentage = RendererSettings.resolutionRule.getValue() == ResolutionRule.PERCENTAGE
        binding.rowResolutionScale.isEnabled = percentage
        binding.rowResolutionScale.alpha = if (percentage) 1f else 0.5f
        binding.rowResolutionCustom.isEnabled = !percentage
        binding.rowResolutionCustom.alpha = if (percentage) 0.5f else 1f

        val width = RendererSettings.customResolutionWidth.getValue()
        val height = RendererSettings.customResolutionHeight.getValue()
        binding.rowResolutionCustom.setValueText(
            if (width > 0 && height > 0) "${width}x$height" else getString(R.string.generic_default)
        )
        binding.rowResolutionCustom.setOnClickListener {
            if (percentage) return@setOnClickListener
            showCustomResolutionDialog()
        }
    }

    private fun showCustomResolutionDialog() {
        val context = requireContext()
        val view = com.endiq.turtlelauncher.databinding.DialogCustomResolutionBinding
            .inflate(LayoutInflater.from(context), null, false)

        view.inputResolutionWidth.setText(
            RendererSettings.customResolutionWidth.getValue().takeIf { it > 0 }?.toString().orEmpty()
        )
        view.inputResolutionHeight.setText(
            RendererSettings.customResolutionHeight.getValue().takeIf { it > 0 }?.toString().orEmpty()
        )

        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.renderer_page_custom_resolution_title)
            .setView(view.root)
            .setPositiveButton(R.string.generic_confirm) { _, _ ->
                val width = view.inputResolutionWidth.text.toString().toIntOrNull()
                    ?.coerceIn(0, MAX_RESOLUTION)
                val height = view.inputResolutionHeight.text.toString().toIntOrNull()
                    ?.coerceIn(0, MAX_RESOLUTION)
                // A zero on either axis means "fall back to the percentage rule".
                RendererSettings.customResolutionWidth.save(width ?: 0)
                RendererSettings.customResolutionHeight.save(height ?: 0)
                updateResolutionRows()
            }
            .setNegativeButton(R.string.generic_cancel, null)
            .show()
    }

    // ---------------------------------------------------------------- display behaviour

    private fun bindDisplayBehaviour() {
        bindToggle(binding.rowRendererFullscreen, RendererSettings.gameFullScreen.getValue()) {
            RendererSettings.gameFullScreen.save(it)
        }
        bindToggle(binding.rowRendererSustained, RendererSettings.sustainedPerformance.getValue()) {
            RendererSettings.sustainedPerformance.save(it)
        }
        bindToggle(binding.rowRendererMaxRefresh, RendererSettings.requestMaxRefreshRate.getValue()) {
            RendererSettings.requestMaxRefreshRate.save(it)
        }
        bindToggle(binding.rowRendererVsyncZink, RendererSettings.vsyncInZink.getValue()) {
            RendererSettings.vsyncInZink.save(it)
        }
        bindToggle(binding.rowRendererDumpShaders, RendererSettings.dumpShaders.getValue()) {
            RendererSettings.dumpShaders.save(it)
        }
    }

    private fun bindToggle(
        row: com.endiq.turtlelauncher.ui.widget.SettingsRowView,
        initial: Boolean,
        onSave: (Boolean) -> Unit
    ) {
        row.setChecked(initial)
        row.onCheckedChange = onSave
    }

    // ---------------------------------------------------------------- per-renderer config

    private fun bindRendererConfig() {
        val configurable = currentRenderer as? ConfigurableRenderer
        binding.rowRendererConfig.isEnabled = configurable != null
        binding.rowRendererConfig.alpha = if (configurable != null) 1f else 0.5f
        binding.rowRendererConfig.setValueText(
            if (configurable == null) getString(R.string.generic_none)
            else "${configurable.configSpec.entries.size}"
        )
        binding.rowRendererConfig.setOnClickListener {
            if (configurable == null) return@setOnClickListener
            RendererConfigDialogFragment
                .newInstance(configurable.getUniqueIdentifier(), versionPath = null)
                .show(childFragmentManager, RendererConfigDialogFragment.TAG_DIALOG)
        }
    }
}
