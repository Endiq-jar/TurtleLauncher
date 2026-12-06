/*
 * Turtle Launcher
 * Copyright (C) 2025-2026 Endiq
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.endiq.turtlelauncher.ui.widget

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import com.endiq.turtlelauncher.R
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider

/**
 * A declarative settings row, the XML replacement for the Compose `SettingsCard` +
 * `TitleAndSummary` + trailing control combination.
 *
 * Declared in XML:
 * ```
 * <com.endiq.turtlelauncher.ui.widget.SettingsRowView
 *     android:id="@+id/row_dark_mode"
 *     android:layout_width="match_parent"
 *     android:layout_height="wrap_content"
 *     app:rowIcon="@drawable/ic_moon"
 *     app:rowTitle="@string/xml_settings_dark_mode"
 *     app:rowSummary="Follow the system setting"
 *     app:rowType="toggle" />
 * ```
 */
class SettingsRowView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    enum class RowType { NAVIGATE, TOGGLE, SLIDER, VALUE }

    private val iconView: ImageView
    private val titleView: TextView
    private val summaryView: TextView
    private lateinit var switchView: MaterialSwitch
    private val valueView: TextView
    private val chevronView: ImageView
    private val sliderView: Slider
    private val dividerView: View

    var rowType: RowType = RowType.NAVIGATE
        set(value) {
            field = value
            if (::switchView.isInitialized) applyRowType()
        }

    /** Listener fired when the switch is toggled (TOGGLE rows). */
    var onCheckedChange: ((Boolean) -> Unit)? = null

    /** Listener fired while the slider moves (SLIDER rows). */
    var onSliderChange: ((Float) -> Unit)? = null

    init {
        orientation = VERTICAL
        LayoutInflater.from(context).inflate(R.layout.view_settings_row, this, true)

        iconView = findViewById(R.id.row_icon)
        titleView = findViewById(R.id.row_title)
        summaryView = findViewById(R.id.row_summary)
        switchView = findViewById(R.id.row_switch)
        valueView = findViewById(R.id.row_value)
        chevronView = findViewById(R.id.row_chevron)
        sliderView = findViewById(R.id.row_slider)
        dividerView = findViewById(R.id.row_divider)

        val typed = context.obtainStyledAttributes(attrs, R.styleable.SettingsRowView)
        try {
            val icon = typed.getResourceId(R.styleable.SettingsRowView_rowIcon, 0)
            if (icon != 0) iconView.setImageResource(icon) else iconView.isVisible = false

            titleView.text = typed.getString(R.styleable.SettingsRowView_rowTitle)
            summaryView.text = typed.getString(R.styleable.SettingsRowView_rowSummary)
            summaryView.isVisible = !summaryView.text.isNullOrEmpty()

            rowType = when (typed.getInt(R.styleable.SettingsRowView_rowType, 0)) {
                1 -> RowType.TOGGLE
                2 -> RowType.SLIDER
                3 -> RowType.VALUE
                else -> RowType.NAVIGATE
            }
            dividerView.isVisible =
                typed.getBoolean(R.styleable.SettingsRowView_rowShowDivider, true)
        } finally {
            typed.recycle()
        }

        applyRowType()
        switchView.setOnCheckedChangeListener { _, checked -> onCheckedChange?.invoke(checked) }
        sliderView.addOnChangeListener { _, value, _ -> onSliderChange?.invoke(value) }
    }

    private fun applyRowType() {
        switchView.isVisible = rowType == RowType.TOGGLE
        sliderView.isVisible = rowType == RowType.SLIDER
        chevronView.isVisible = rowType == RowType.NAVIGATE
        valueView.isVisible = rowType == RowType.VALUE
        isClickable = rowType == RowType.NAVIGATE || rowType == RowType.TOGGLE
    }

    /** @return current switch state (TOGGLE rows). */
    fun isSwitchChecked(): Boolean = switchView.isChecked

    /**
     * Flips the switch and fires [onCheckedChange], as if the user tapped it.
     *
     * Used when the whole row is clickable for a TOGGLE entry.
     */
    fun performToggle() {
        switchView.isChecked = !switchView.isChecked
    }

    /** Programmatically update the trailing value label (VALUE rows). */
    fun setValueText(text: CharSequence?) {
        valueView.text = text
        valueView.isVisible = rowType == RowType.VALUE && !text.isNullOrEmpty()
    }

    /** Programmatically set the switch state without firing [onCheckedChange]. */
    fun setChecked(checked: Boolean) {
        switchView.setOnCheckedChangeListener(null)
        switchView.isChecked = checked
        switchView.setOnCheckedChangeListener { _, value -> onCheckedChange?.invoke(value) }
    }

    /** Configure the slider (SLIDER rows). */
    fun configureSlider(valueFrom: Float, valueTo: Float, step: Float, value: Float) {
        sliderView.valueFrom = valueFrom
        sliderView.valueTo = valueTo
        sliderView.stepSize = step
        sliderView.value = value.coerceIn(valueFrom, valueTo)
    }

    /** Update title/summary at runtime (e.g. localized text set from Kotlin). */
    fun setText(title: CharSequence?, summary: CharSequence?) {
        titleView.text = title
        summaryView.text = summary
        summaryView.isVisible = !summary.isNullOrEmpty()
    }
}
