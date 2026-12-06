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

import android.app.Dialog
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.lifecycleScope
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.databinding.DialogRendererConfigBinding
import com.endiq.turtlelauncher.databinding.ItemSettingsHeaderBinding
import com.endiq.turtlelauncher.game.renderer.ConfigurableRenderer
import com.endiq.turtlelauncher.game.renderer.Renderers
import com.endiq.turtlelauncher.game.renderer.config.ConfigEntryState
import com.endiq.turtlelauncher.game.renderer.config.ConfigScalar
import com.endiq.turtlelauncher.game.renderer.config.ConfigText
import com.endiq.turtlelauncher.game.renderer.config.GlobalRendererConfigStore
import com.endiq.turtlelauncher.game.renderer.config.NumberEntry
import com.endiq.turtlelauncher.game.renderer.config.OrderedChoiceEntry
import com.endiq.turtlelauncher.game.renderer.config.RendererConfigSession
import com.endiq.turtlelauncher.game.renderer.config.SingleChoiceEntry
import com.endiq.turtlelauncher.game.renderer.config.SwitchEntry
import com.endiq.turtlelauncher.game.renderer.config.TextEntry
import com.endiq.turtlelauncher.game.renderer.config.VersionRendererConfigStore
import com.endiq.turtlelauncher.ui.widget.SettingsRowView
import com.endiq.turtlelauncher.utils.logging.Logger
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "RendererConfigDialog"

/**
 * Per-renderer configuration dialog.
 *
 * XML/View replacement for the Compose `RendererConfigDialog`. Because
 * [com.endiq.turtlelauncher.game.renderer.config.RendererConfigSpec] is fully declarative,
 * this single dialog renders the complete configuration surface of every renderer
 * (MobileGlues, Kopper/Zink, NG-GL4ES, VirGL, Freedreno, Panfrost) instead of needing
 * one bespoke screen per renderer. That is what makes MobileGlues + SimpleFPEWrapper a
 * drop-in pair here rather than a fork of the renderer framework.
 *
 * Values are edited into a [RendererConfigSession] and only written when the user
 * confirms, so dismissing the dialog leaves the stored config untouched.
 */
class RendererConfigDialogFragment : DialogFragment() {

    private lateinit var binding: DialogRendererConfigBinding

    /** Unique identifier of the renderer being edited. */
    private var rendererId: String? = null

    /** Absolute path of the version folder, or null for the global config scope. */
    private var versionPath: String? = null

    private var session: RendererConfigSession? = null
    private var rendererName: String = ""

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        rendererId = savedInstanceState?.getString(KEY_RENDERER)
            ?: requireArguments().getString(KEY_RENDERER)
        versionPath = savedInstanceState?.getString(KEY_VERSION)
            ?: requireArguments().getString(KEY_VERSION)
        binding = DialogRendererConfigBinding.inflate(LayoutInflater.from(requireContext()))

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.settings_renderer_config_title)
            .setView(binding.root)
            .setPositiveButton(R.string.generic_confirm) { _, _ ->
                val s = session ?: return@setPositiveButton
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) { s.save() }
                }
            }
            .setNegativeButton(R.string.generic_cancel, null)
            .create()

        binding.buttonRendererConfigReset.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.generic_reset)
                .setMessage(
                    getString(
                        if (versionPath != null) R.string.versions_config_renderer_reset_global_message
                        else R.string.settings_renderer_config_reset_message,
                        rendererName
                    )
                )
                .setPositiveButton(R.string.generic_confirm) { _, _ ->
                    session?.resetAll()
                    buildContent()
                }
                .setNegativeButton(R.string.generic_cancel, null)
                .show()
        }

        loadSession()
        return dialog
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = binding.root

    private fun loadSession() {
        val id = rendererId ?: run {
            Logger.warning(TAG, "Dialog opened without a renderer id")
            return
        }
        binding.progressRendererConfig.visibility = View.VISIBLE
        binding.containerRendererConfig.visibility = View.GONE

        lifecycleScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                val renderer = Renderers.getRenderers()
                    .firstOrNull { it.getUniqueIdentifier() == id } as? ConfigurableRenderer
                    ?: return@withContext null
                val store = versionPath?.let {
                    VersionRendererConfigStore(File(it), Renderers.getLegacyRendererIds())
                } ?: GlobalRendererConfigStore
                Loaded(
                    session = RendererConfigSession(id, renderer.configSpec, store),
                    name = renderer.getRendererName()
                )
            }
            if (loaded == null) {
                Logger.warning(TAG, "No configurable renderer for id=$id")
                dismissAllowingStateLoss()
                return@launch
            }
            session = loaded.session
            rendererName = loaded.name
            buildContent()
        }
    }

    private data class Loaded(
        val session: RendererConfigSession,
        val name: String
    )

    /**
     * Renders every [ConfigEntry] of the active spec into the dialog container.
     */
    private fun buildContent() {
        val s = session ?: return
        val container = binding.containerRendererConfig
        container.removeAllViews()

        if (s.states.isEmpty()) {
            container.addView(
                sectionHeader(getString(R.string.renderer_version_support))
            )
            container.addView(
                TextView(requireContext()).apply {
                    setText(R.string.settings_renderer_global_renderer_summary)
                    alpha = 0.7f
                    setPadding(0, 0, 0, dp(8))
                }
            )
        }

        s.states.forEach { state ->
            container.addView(createRow(state))
        }

        binding.progressRendererConfig.visibility = View.GONE
        container.visibility = View.VISIBLE
        binding.buttonRendererConfigReset.isEnabled = s.hasOverrides
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun sectionHeader(text: CharSequence): View {
        val header = ItemSettingsHeaderBinding.inflate(
            LayoutInflater.from(requireContext()),
            binding.containerRendererConfig,
            false
        )
        header.root.text = text
        return header.root
    }

    private fun resolveText(text: ConfigText?): CharSequence? = when (text) {
        null -> null
        is ConfigText.Resource -> getString(text.resId)
        is ConfigText.Dynamic -> text.value
    }

    /**
     * Builds one settings row for [state], wiring the write-back to the config session.
     */
    private fun createRow(state: ConfigEntryState): View {
        val entry = state.entry
        val row = SettingsRowView(requireContext())
        row.setLayoutParams(
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        val title = resolveText(entry.title) ?: entry.id
        val summary = resolveText(entry.description)
        row.setText(title, summary)

        when (entry) {
            is SwitchEntry -> {
                row.rowType = SettingsRowView.RowType.TOGGLE
                row.setChecked(
                    (state.value as? ConfigScalar.BooleanValue)?.value == true
                )
                row.onCheckedChange = { checked ->
                    state.saveValue(ConfigScalar.BooleanValue(checked))
                    row.setChecked(checked)
                }
            }

            is SingleChoiceEntry -> {
                row.rowType = SettingsRowView.RowType.VALUE
                row.setValueText(labelFor(entry, state.value))
                row.setOnClickListener {
                    val labels = entry.options.map { option ->
                        (resolveText(option.label) ?: option.value.asString()).toString()
                    }.toTypedArray()
                    val checked = entry.options.indexOfFirst {
                        it.value.asString() == state.value.asString()
                    }
                    MaterialAlertDialogBuilder(requireContext())
                        .setTitle(title)
                        .setSingleChoiceItems(labels, checked) { dialog, which ->
                            state.saveValue(entry.options[which].value)
                            row.setValueText(labelFor(entry, state.value))
                            dialog.dismiss()
                        }
                        .setNegativeButton(R.string.generic_cancel, null)
                        .show()
                }
            }

            is OrderedChoiceEntry -> {
                row.rowType = SettingsRowView.RowType.VALUE
                row.setValueText(orderedSummary(entry, state.value))
                row.setOnClickListener {
                    showOrderedChoice(entry, state, row, title)
                }
            }

            is NumberEntry -> {
                row.rowType = SettingsRowView.RowType.VALUE
                row.setValueText(state.value.asString().ifEmpty { "—" })
                row.setOnClickListener {
                    showNumberEditor(entry, state, row, title)
                }
            }

            is TextEntry -> {
                row.rowType = SettingsRowView.RowType.VALUE
                row.setValueText(state.value.asString().ifEmpty { "—" })
                row.setOnClickListener {
                    showTextEditor(state, row, title)
                }
            }
        }
        return row
    }

    private fun labelFor(entry: SingleChoiceEntry, value: ConfigScalar): String {
        val option = entry.options.firstOrNull {
            it.value.asString() == value.asString()
        } ?: return value.asString()
        return (resolveText(option.label) ?: return option.value.asString()).toString()
    }

    private fun orderedSummary(entry: OrderedChoiceEntry, value: ConfigScalar): String {
        val selected = value.asString().split(',').filter { it.isNotEmpty() }
        return if (selected.isEmpty()) "—" else selected.size.toString()
    }

    /**
     * Ordered choices are a multi-select whose order matters, so the checkbox order of
     * [MaterialAlertDialogBuilder] is read back as the priority order.
     */
    private fun showOrderedChoice(
        entry: OrderedChoiceEntry,
        state: ConfigEntryState,
        row: SettingsRowView,
        title: CharSequence
    ) {
        val keys = entry.options.map { it.value.asString() }
        val labels = entry.options.map { option ->
            (resolveText(option.label) ?: option.value.asString()).toString()
        }.toTypedArray()
        val active = state.value.asString().split(',')
            .filter { it.isNotEmpty() }
            .toSet()
        val selected = BooleanArray(keys.size) { keys[it] in active }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(title)
            .setMultiChoiceItems(labels, selected) { _, which, isChecked ->
                selected[which] = isChecked
            }
            .setPositiveButton(R.string.generic_confirm) { _, _ ->
                val ordered = keys.filterIndexed { index, _ -> selected[index] }
                state.saveValue(ConfigScalar.StringValue(ordered.joinToString(",")))
                row.setValueText(orderedSummary(entry, state.value))
            }
            .setNegativeButton(R.string.generic_cancel, null)
            .show()
    }

    private fun showNumberEditor(
        entry: NumberEntry,
        state: ConfigEntryState,
        row: SettingsRowView,
        title: CharSequence
    ) {
        val input = EditText(requireContext()).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or
                    if (entry.integerOnly) 0 else InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(state.value.asString())
            setSelection(text.length)
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(title)
            .setView(input)
            .setPositiveButton(R.string.generic_confirm) { _, _ ->
                entry.parse(input.text.toString())?.let { parsed ->
                    state.saveValue(parsed)
                    row.setValueText(state.value.asString().ifEmpty { "—" })
                }
            }
            .setNegativeButton(R.string.generic_cancel, null)
            .show()
    }

    private fun showTextEditor(
        state: ConfigEntryState,
        row: SettingsRowView,
        title: CharSequence
    ) {
        val input = EditText(requireContext()).apply {
            setText(state.value.asString())
            setSelection(text.length)
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(title)
            .setView(input)
            .setPositiveButton(R.string.generic_confirm) { _, _ ->
                state.saveValue(ConfigScalar.StringValue(input.text.toString()))
                row.setValueText(state.value.asString().ifEmpty { "—" })
            }
            .setNegativeButton(R.string.generic_cancel, null)
            .show()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        rendererId?.let { outState.putString(KEY_RENDERER, it) }
        versionPath?.let { outState.putString(KEY_VERSION, it) }
    }

    companion object {
        private const val KEY_RENDERER = "renderer_id"
        private const val KEY_VERSION = "version_path"
        const val TAG_DIALOG = "RendererConfigDialog"

        /**
         * @param rendererId [com.endiq.turtlelauncher.game.renderer.RendererInterface.getUniqueIdentifier]
         * @param versionPath version folder for a per-version override, or null for global
         */
        fun newInstance(rendererId: String, versionPath: String?): RendererConfigDialogFragment =
            RendererConfigDialogFragment().apply {
                arguments = Bundle().apply {
                    putString(KEY_RENDERER, rendererId)
                    versionPath?.let { putString(KEY_VERSION, it) }
                }
            }
    }
}
