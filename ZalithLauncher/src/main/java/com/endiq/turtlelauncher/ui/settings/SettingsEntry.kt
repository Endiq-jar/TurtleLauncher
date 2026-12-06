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

package com.endiq.turtlelauncher.ui.widget

import android.content.Context
import android.text.InputType
import android.view.View
import android.widget.LinearLayout
import androidx.annotation.StringRes
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.setting.unit.AbstractSettingUnit
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText

/**
 * A single row on a settings page.
 *
 * The page declares these; [SettingsPageView] renders them and keeps them in sync with
 * their backing [AbstractSettingUnit]. This is the View-side equivalent of the old
 * launcher's `SettingsWrapper` hierarchy, but declarative: a page is a list of
 * [SettingsEntry] values rather than one hand-written fragment per category.
 */
sealed class SettingsEntry {

    /** Title shown as the row label. */
    @get:StringRes
    abstract val titleRes: Int

    /** Optional secondary line. */
    @StringRes
    open val summaryRes: Int? = null

    /** Optional leading icon. */
    open val iconRes: Int? = null

    /** @return the text shown on the right of the row, if any. */
    open fun valueText(context: Context): CharSequence? = null

    /**
     * Section heading. Ignore every other field.
     */
    data class Header(
        @StringRes override val titleRes: Int
    ) : SettingsEntry()

    /**
     * On/off switch bound to a boolean setting.
     */
    data class Toggle(
        @StringRes override val titleRes: Int,
        val unit: AbstractSettingUnit<Boolean>,
        @StringRes override val summaryRes: Int? = null,
        override val iconRes: Int? = null
    ) : SettingsEntry()

    /**
     * Slider bound to a numeric setting.
     *
     * @param steps number of discrete stops; 0 means continuous.
     */
    data class Slider(
        @StringRes override val titleRes: Int,
        val unit: AbstractSettingUnit<Float>,
        val from: Float,
        val to: Float,
        val steps: Int = 0,
        @StringRes override val summaryRes: Int? = null,
        override val iconRes: Int? = null,
        val format: (Float) -> String = { it.toInt().toString() }
    ) : SettingsEntry() {
        override fun valueText(context: Context) = format(unit.getValue())
    }

    /**
     * Int-valued slider; adapts an `IntSettingUnit` to the float slider.
     */
    data class IntSlider(
        @StringRes override val titleRes: Int,
        /** Accepts both IntSettingUnit (Int) and NullableIntSettingUnit (Int?). */
        val unit: AbstractSettingUnit<*>,
        val from: Int,
        val to: Int,
        val step: Int = 1,
        @StringRes override val summaryRes: Int? = null,
        override val iconRes: Int? = null,
        val suffix: String = ""
    ) : SettingsEntry() {
        override fun valueText(context: Context): CharSequence =
            ((unit.getValue() as? Int) ?: from).toString() + suffix
    }

    /**
     * Opens a single-choice dialog backed by an enum setting.
     */
    data class Choice<E : Enum<E>>(
        @StringRes override val titleRes: Int,
        val unit: AbstractSettingUnit<E>,
        /** Maps an enum constant to its display label. */
        val label: (E) -> CharSequence,
        @StringRes override val summaryRes: Int? = null,
        override val iconRes: Int? = null
    ) : SettingsEntry() {
        override fun valueText(context: Context) = label(unit.getValue())
    }

    /**
     * Opens a single-choice dialog over free-form string options.
     */
    data class Options(
        @StringRes override val titleRes: Int,
        val unit: AbstractSettingUnit<String>,
        val options: List<Pair<String, CharSequence>>,
        @StringRes override val summaryRes: Int? = null,
        override val iconRes: Int? = null
    ) : SettingsEntry() {
        override fun valueText(context: Context): CharSequence? {
            val current = unit.getValue()
            return options.firstOrNull { it.first == current }?.second ?: current.ifBlank { null }
        }
    }

    /**
     * Free-text field.
     */
    data class Text(
        @StringRes override val titleRes: Int,
        val unit: AbstractSettingUnit<String>,
        @StringRes override val summaryRes: Int? = null,
        override val iconRes: Int? = null,
        val hint: String? = null,
        val inputType: Int = InputType.TYPE_CLASS_TEXT,
        val blankLabel: String? = null
    ) : SettingsEntry() {
        override fun valueText(context: Context): CharSequence? =
            unit.getValue().ifBlank { blankLabel }
    }

    /**
     * Multi-select over string values (e.g. feature flag lists).
     */
    data class MultiSelect(
        @StringRes override val titleRes: Int,
        val unit: AbstractSettingUnit<List<String>>,
        val options: List<Pair<String, CharSequence>>,
        @StringRes override val summaryRes: Int? = null,
        override val iconRes: Int? = null
    ) : SettingsEntry() {
        override fun valueText(context: Context): CharSequence? {
            val selected = unit.getValue()
            return if (selected.isEmpty()) null else selected.size.toString()
        }
    }

    /**
     * Plain navigation row; the page supplies the click action.
     */
    data class Action(
        @StringRes override val titleRes: Int,
        val onSelect: () -> Unit,
        @StringRes override val summaryRes: Int? = null,
        override val iconRes: Int? = null
    ) : SettingsEntry()

    /**
     * Informational row with no interaction.
     */
    data class Info(
        @StringRes override val titleRes: Int,
        val value: (Context) -> CharSequence,
        @StringRes override val summaryRes: Int? = null,
        override val iconRes: Int? = null
    ) : SettingsEntry() {
        override fun valueText(context: Context) = value(context)
    }
}

/**
 * Renders a [SettingsEntry] list into a container.
 *
 * Bind once; every mutation is written straight through to the backing setting unit, so
 * there is no separate "save" step.
 */
object SettingsRenderer {

    /** Inflates and binds every entry into [container]. */
    fun render(container: LinearLayout, entries: List<SettingsEntry>) {
        container.removeAllViews()
        val context = container.context
        entries.forEach { entry ->
            container.addView(createRow(context, entry), rowParams(context))
        }
    }

    private fun rowParams(context: Context) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )

    private fun createRow(context: Context, entry: SettingsEntry): View {
        val row = SettingsRowView(context)
        row.setText(
            context.getString(entry.titleRes),
            entry.summaryRes?.let(context::getString)
        )

        when (entry) {
            is SettingsEntry.Header -> {
                // Headers reuse the row widget but carry no interaction.
                row.rowType = SettingsRowView.RowType.NAVIGATE
                row.isClickable = false
                return row
            }

            is SettingsEntry.Toggle -> {
                row.rowType = SettingsRowView.RowType.TOGGLE
                row.setChecked(entry.unit.getValue())
                row.onCheckedChange = { checked -> entry.unit.save(checked) }
                // Tapping anywhere on the row flips the switch; onCheckedChange persists it.
                row.setOnClickListener { row.performToggle() }
            }

            is SettingsEntry.Slider -> {
                row.rowType = SettingsRowView.RowType.SLIDER
                row.configureSlider(
                    valueFrom = entry.from,
                    valueTo = entry.to,
                    step = if (entry.steps > 0) (entry.to - entry.from) / entry.steps else 0f,
                    value = entry.unit.getValue()
                )
                row.setValueText(entry.valueText(context))
                row.onSliderChange = { value ->
                    entry.unit.save(value)
                    row.setValueText(entry.format(value))
                }
            }

            is SettingsEntry.IntSlider -> {
                row.rowType = SettingsRowView.RowType.SLIDER
                val current = ((entry.unit.getValue() as? Int) ?: entry.from).toFloat()
                row.configureSlider(
                    valueFrom = entry.from.toFloat(),
                    valueTo = entry.to.toFloat(),
                    step = entry.step.toFloat(),
                    value = current
                )
                row.setValueText(entry.valueText(context))
                row.onSliderChange = { value ->
                    @Suppress("UNCHECKED_CAST")
                    (entry.unit as AbstractSettingUnit<Int>).save(value.toInt())
                    row.setValueText("${value.toInt()}${entry.suffix}")
                }
            }

            is SettingsEntry.Choice<*> -> {
                row.rowType = SettingsRowView.RowType.VALUE
                row.setValueText(entry.valueText(context))
                row.setOnClickListener { showEnumDialog(context, entry, row) }
            }

            is SettingsEntry.Options -> {
                row.rowType = SettingsRowView.RowType.VALUE
                row.setValueText(entry.valueText(context))
                row.setOnClickListener { showOptionsDialog(context, entry, row) }
            }

            is SettingsEntry.Text -> {
                row.rowType = SettingsRowView.RowType.VALUE
                row.setValueText(entry.valueText(context))
                row.setOnClickListener { showTextDialog(context, entry, row) }
            }

            is SettingsEntry.MultiSelect -> {
                row.rowType = SettingsRowView.RowType.VALUE
                row.setValueText(entry.valueText(context))
                row.setOnClickListener {
                    val keys = entry.options.map { it.first }
                    val labels = entry.options.map { it.second.toString() }.toTypedArray()
                    val checked = keys.map { it in entry.unit.getValue() }.toBooleanArray()
                    MaterialAlertDialogBuilder(context)
                        .setTitle(entry.titleRes)
                        .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                            val values = entry.unit.getValue().toMutableSet()
                            if (isChecked) values.add(keys[which]) else values.remove(keys[which])
                            entry.unit.save(values.toList())
                        }
                        .setPositiveButton(R.string.generic_done) { _, _ ->
                            row.setValueText(entry.valueText(context))
                        }
                        .show()
                }
            }

            is SettingsEntry.Action -> {
                row.rowType = SettingsRowView.RowType.NAVIGATE
                row.setOnClickListener { entry.onSelect() }
            }

            is SettingsEntry.Info -> {
                row.rowType = SettingsRowView.RowType.VALUE
                row.setValueText(entry.valueText(context))
                row.isClickable = false
            }
        }
        return row
    }

    private fun showEnumDialog(
        context: Context,
        entry: SettingsEntry.Choice<*>,
        row: SettingsRowView
    ) {
        @Suppress("UNCHECKED_CAST")
        val typed = entry as SettingsEntry.Choice<Enum<*>>
        val constants = typed.unit.defaultValue.javaClass.enumConstants ?: return
        val labels = constants.map { typed.label(it).toString() }.toTypedArray()
        val current = constants.indexOf(typed.unit.getValue()).coerceAtLeast(0)

        MaterialAlertDialogBuilder(context)
            .setTitle(entry.titleRes)
            .setSingleChoiceItems(labels, current) { dialog, which ->
                @Suppress("UNCHECKED_CAST")
                (typed.unit as AbstractSettingUnit<Enum<*>>).save(constants[which])
                row.setValueText(typed.label(constants[which]))
                dialog.dismiss()
            }
            .setNegativeButton(R.string.generic_cancel, null)
            .show()
    }

    private fun showOptionsDialog(
        context: Context,
        entry: SettingsEntry.Options,
        row: SettingsRowView
    ) {
        val keys = entry.options.map { it.first }
        val labels = entry.options.map { it.second.toString() }.toTypedArray()
        val current = keys.indexOf(entry.unit.getValue()).coerceAtLeast(0)

        MaterialAlertDialogBuilder(context)
            .setTitle(entry.titleRes)
            .setSingleChoiceItems(labels, current) { dialog, which ->
                entry.unit.save(keys[which])
                row.setValueText(entry.options[which].second)
                dialog.dismiss()
            }
            .setNegativeButton(R.string.generic_cancel, null)
            .show()
    }

    private fun showTextDialog(
        context: Context,
        entry: SettingsEntry.Text,
        row: SettingsRowView
    ) {
        val input = TextInputEditText(context).apply {
            setText(entry.unit.getValue())
            hint = entry.hint
            inputType = entry.inputType
        }
        val wrapped = LinearLayout(context).apply {
            setPadding(48, 24, 48, 0)
            addView(input, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))
        }

        MaterialAlertDialogBuilder(context)
            .setTitle(entry.titleRes)
            .setView(wrapped)
            .setPositiveButton(R.string.generic_save) { _, _ ->
                val value = input.text?.toString().orEmpty()
                entry.unit.save(value)
                row.setValueText(entry.valueText(context))
            }
            .setNegativeButton(R.string.generic_cancel, null)
            .show()
    }
}
