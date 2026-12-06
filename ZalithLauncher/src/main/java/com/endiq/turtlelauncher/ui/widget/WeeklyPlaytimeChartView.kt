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
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.content.withStyledAttributes
import com.endiq.turtlelauncher.R

/**
 * Seven-bar playtime chart for the home dashboard.
 *
 * Ported from the old TurtleLauncher's `WeeklyPlaytimeChartView`, with its
 * `MiuixTheme` colour lookups replaced by Material 3 theme attributes so it works
 * with Compose removed. The drawing model is unchanged: a muted track behind each
 * bar, the bar itself in the accent colour, value labels above and day labels below.
 */
class WeeklyPlaytimeChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private companion object {
        val DAY_LABELS = arrayOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    }

    /** Hours per day, oldest (Monday) first. Always seven entries. */
    private var hoursPerDay = FloatArray(7)

    private val accentColor = resolveThemeColor(com.google.android.material.R.attr.colorPrimary)
    private val trackColor = resolveThemeColor(com.google.android.material.R.attr.colorSurfaceVariant)
    private val labelColor =
        resolveThemeColor(com.google.android.material.R.attr.colorOnSurfaceVariant)

    private val density = resources.displayMetrics.density
    private val scaledDensity = resources.displayMetrics.scaledDensity

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = trackColor
        style = Paint.Style.FILL
    }
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accentColor
        style = Paint.Style.FILL
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = labelColor
        textAlign = Paint.Align.CENTER
        textSize = scaledDensity * 10.5f
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = labelColor
        textAlign = Paint.Align.CENTER
        textSize = scaledDensity * 10.5f
    }

    private val barWidthPx = density * 6f
    private val barMaxHeightPx = density * 46f
    private val barMinHeightPx = density * 4f
    private val cornerPx = density * 3f
    private val labelGapPx = density * 4f
    private val rect = RectF()

    init {
        withStyledAttributes(attrs, R.styleable.WeeklyPlaytimeChartView) {
        }
    }

    /**
     * @param hours exactly seven entries, oldest (Monday) first; anything else is
     *        treated as "no data" rather than throwing.
     */
    fun setData(hours: FloatArray) {
        hoursPerDay = if (hours.size == 7) hours.copyOf() else FloatArray(7)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return

        val columnWidth = width / 7f
        val maxHours = (hoursPerDay.maxOrNull() ?: 0f).coerceAtLeast(0.1f)
        val labelBand = labelPaint.textSize + labelGapPx * 2
        val baselineY = height - labelBand
        val valueBand = valuePaint.textSize + labelGapPx
        val usableHeight = (baselineY - valueBand).coerceAtLeast(barMinHeightPx)

        for (i in 0 until 7) {
            val centerX = columnWidth * i + columnWidth / 2f
            val ratio = (hoursPerDay[i] / maxHours).coerceIn(0f, 1f)
            val barHeight = (usableHeight * ratio).coerceAtLeast(barMinHeightPx)

            // Track: full column height so empty days still read as days.
            rect.set(
                centerX - barWidthPx / 2f,
                baselineY - usableHeight,
                centerX + barWidthPx / 2f,
                baselineY
            )
            canvas.drawRoundRect(rect, cornerPx, cornerPx, trackPaint)

            // Value bar.
            rect.set(
                centerX - barWidthPx / 2f,
                baselineY - barHeight,
                centerX + barWidthPx / 2f,
                baselineY
            )
            canvas.drawRoundRect(rect, cornerPx, cornerPx, barPaint)

            // Hours above the bar, but only when there is something to show.
            if (hoursPerDay[i] > 0f) {
                canvas.drawText(
                    formatHours(hoursPerDay[i]),
                    centerX,
                    (baselineY - barHeight - labelGapPx).coerceAtLeast(valuePaint.textSize),
                    valuePaint
                )
            }

            // Day label below the baseline.
            canvas.drawText(DAY_LABELS[i], centerX, height - labelGapPx, labelPaint)
        }
    }

    private fun formatHours(hours: Float): String = when {
        hours >= 10f -> hours.toInt().toString()
        else -> String.format(java.util.Locale.US, "%.1f", hours)
    }

    private fun resolveThemeColor(attr: Int): Int {
        val value = TypedValue()
        return if (context.theme.resolveAttribute(attr, value, true)) {
            if (value.resourceId != 0) ContextCompat.getColor(context, value.resourceId)
            else value.data
        } else {
            ContextCompat.getColor(context, R.color.home_icon_tint)
        }
    }
}
