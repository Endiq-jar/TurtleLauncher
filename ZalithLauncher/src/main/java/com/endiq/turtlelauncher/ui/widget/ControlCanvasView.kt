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
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.map
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.utils.ui.Point2D
import com.endiq.turtlelauncher.viewmodel.EditorViewModel
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Editing canvas for the in-game control layout.
 *
 * View replacement for the Compose `ControlEditor` surface. It draws every widget of the
 * current layer, lets the user pick one, drag it, and resize it from the bottom-right
 * handle. All mutations go through [EditorViewModel] so the normal save path is reused.
 *
 * The widget geometry below intentionally mirrors the Compose renderer's handling of
 * normalised coordinates (0..1 relative to the canvas) so an edited layout round-trips.
 */
class ControlCanvasView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    /** Bound editor state; the canvas is inert until [bind] is called. */
    private var editor: EditorViewModel? = null
    private val viewScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var redrawJob: Job? = null

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2f)
    }
    private val selectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2f)
    }
    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    private val widgetFill = ContextCompat.getColor(context, R.color.tl_widget_fill)
    private val widgetStroke = ContextCompat.getColor(context, R.color.tl_widget_stroke)
    private val accent = ContextCompat.getColor(context, R.color.tl_accent)

    private val selectionRect = RectF()
    private val handleRect = RectF()

    /** Index of the widget being manipulated, or -1. */
    private var activeIndex = -1
    private var dragMode = DragMode.NONE
    private var dragStart = Point2D.Zero
    private var dragOrigin = RectF()

    private enum class DragMode { NONE, MOVE, RESIZE }

    /** Snapshot of the widgets currently drawn, in canvas coordinates. */
    private val widgetBounds = mutableListOf<RectF>()

    init {
        isClickable = true
        isFocusable = true
    }

    /** Attaches the editor state and starts observing it. */
    fun bind(viewModel: EditorViewModel) {
        editor = viewModel
        redrawJob?.cancel()
        redrawJob = merge(
            viewModel.revision,
            viewModel.observableLayout.layers.map { 0 }
        ).onEach { postInvalidate() }.launchIn(viewScope)
        invalidate()
    }

    override fun onDetachedFromWindow() {
        redrawJob?.cancel()
        redrawJob = null
        super.onDetachedFromWindow()
    }

    // ---------------------------------------------------------------- drawing

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        widgetBounds.clear()

        val viewModel = editor ?: return
        // The grid is drawn first so widgets sit on top of it.
        drawGrid(canvas)

        val widgets = viewModel.layoutWidgets()
        for (index in widgets.indices) {
            val widget = widgets[index]
            val bounds = RectF(
                widget.left * width,
                widget.top * height,
                (widget.left + widget.width) * width,
                (widget.top + widget.height) * height
            )
            widgetBounds.add(bounds)

            fillPaint.color = widgetFill
            canvas.drawRoundRect(bounds, dp(12f), dp(12f), fillPaint)

            strokePaint.color = if (index == activeIndex) accent else widgetStroke
            strokePaint.strokeWidth = dp(if (index == activeIndex) 3f else 1.5f)
            canvas.drawRoundRect(bounds, dp(12f), dp(12f), strokePaint)

            // Label the widget with its type so the editor is legible without icons.
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = widgetStroke
                textSize = dp(11f)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(
                widget.label,
                bounds.centerX(),
                bounds.centerY() + labelPaint.textSize / 3f,
                labelPaint
            )
        }

        if (activeIndex in widgetBounds.indices) {
            drawSelection(canvas, widgetBounds[activeIndex])
        }
    }

    private fun drawGrid(canvas: Canvas) {
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = widgetStroke
            alpha = 40
            strokeWidth = dp(1f)
        }
        val step = width / 16f
        var x = 0f
        while (x <= width) {
            canvas.drawLine(x, 0f, x, height.toFloat(), gridPaint)
            x += step
        }
        val stepY = height / 9f
        var y = 0f
        while (y <= height) {
            canvas.drawLine(0f, y, width.toFloat(), y, gridPaint)
            y += stepY
        }
    }

    private fun drawSelection(canvas: Canvas, bounds: RectF) {
        selectionPaint.color = accent
        canvas.drawRoundRect(bounds, dp(12f), dp(12f), selectionPaint)

        // Bottom-right resize handle.
        val size = dp(HANDLE_SIZE_DP)
        handleRect.set(
            bounds.right - size / 2f,
            bounds.bottom - size / 2f,
            bounds.right + size / 2f,
            bounds.bottom + size / 2f
        )
        handlePaint.color = accent
        canvas.drawCircle(handleRect.centerX(), handleRect.centerY(), size / 2f, handlePaint)
    }

    // ---------------------------------------------------------------- input

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val viewModel = editor ?: return false
        val position = Point2D(event.x, event.y)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val hit = hitTest(event.x, event.y)
                if (hit == -1) {
                    activeIndex = -1
                    dragMode = DragMode.NONE
                    invalidate()
                    return true
                }
                activeIndex = hit
                viewModel.selectWidget(hit)
                dragStart = position
                dragOrigin = RectF(widgetBounds[hit])
                dragMode = if (isOnHandle(event.x, event.y)) DragMode.RESIZE else DragMode.MOVE
                invalidate()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (activeIndex == -1 || dragMode == DragMode.NONE) return false
                val dx = (position.x - dragStart.x) / width
                val dy = (position.y - dragStart.y) / height
                when (dragMode) {
                    DragMode.MOVE -> viewModel.moveWidget(
                        index = activeIndex,
                        left = dragOrigin.left / width + dx,
                        top = dragOrigin.top / height + dy
                    )
                    DragMode.RESIZE -> viewModel.resizeWidget(
                        index = activeIndex,
                        width = (dragOrigin.width() / width + dx).coerceAtLeast(MIN_SIZE),
                        height = (dragOrigin.height() / height + dy).coerceAtLeast(MIN_SIZE)
                    )
                    DragMode.NONE -> Unit
                }
                invalidate()
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragMode = DragMode.NONE
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    /** @return the index of the widget under ([x], [y]), topmost first, or -1. */
    private fun hitTest(x: Float, y: Float): Int {
        for (index in widgetBounds.indices.reversed()) {
            if (widgetBounds[index].contains(x, y)) return index
        }
        return -1
    }

    private fun isOnHandle(x: Float, y: Float): Boolean =
        activeIndex in widgetBounds.indices && handleRect.contains(x, y)

    // ---------------------------------------------------------------- helpers

    private fun dp(value: Float): Float = value * resources.displayMetrics.density

    /** Smallest widget size, in normalised canvas units. */
    private val MIN_SIZE = 0.03f

    private companion object {
        const val HANDLE_SIZE_DP = 14f
    }
}
