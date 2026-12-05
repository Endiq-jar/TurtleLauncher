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
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import com.endiq.turtlelauncher.R
import com.google.android.material.button.MaterialButton

/**
 * Reusable "nothing here yet" block with an optional call to action.
 * XML replacement for the Compose empty-state composable used across lists.
 */
class EmptyStateView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private val iconView: ImageView
    private val titleView: TextView
    private val summaryView: TextView
    private val actionView: MaterialButton

    init {
        orientation = VERTICAL
        gravity = android.view.Gravity.CENTER_HORIZONTAL
        LayoutInflater.from(context).inflate(R.layout.view_empty_state, this, true)

        iconView = findViewById(R.id.empty_icon)
        titleView = findViewById(R.id.empty_title)
        summaryView = findViewById(R.id.empty_summary)
        actionView = findViewById(R.id.empty_action)

        val typed = context.obtainStyledAttributes(attrs, R.styleable.EmptyStateView)
        try {
            typed.getResourceId(R.styleable.EmptyStateView_emptyIcon, 0)
                .takeIf { it != 0 }?.let(iconView::setImageResource)
            titleView.text = typed.getString(R.styleable.EmptyStateView_emptyTitle)
            summaryView.text = typed.getString(R.styleable.EmptyStateView_emptySummary)
            val action = typed.getString(R.styleable.EmptyStateView_emptyActionText)
            actionView.text = action
            actionView.isVisible = !action.isNullOrEmpty()
        } finally {
            typed.recycle()
        }
    }

    fun setOnActionClickListener(listener: () -> Unit) {
        actionView.setOnClickListener { listener() }
    }

    fun setContent(title: CharSequence?, summary: CharSequence?) {
        titleView.text = title
        summaryView.text = summary
    }
}
