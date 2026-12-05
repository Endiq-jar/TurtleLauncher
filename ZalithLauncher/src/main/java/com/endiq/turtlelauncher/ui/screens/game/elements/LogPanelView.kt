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

package com.endiq.turtlelauncher.ui.screens.game.elements

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.LinearLayout
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.setting.GameSettings
import com.endiq.turtlelauncher.ui.screens.game.elements.log_parser.LogHighlighter
import com.endiq.turtlelauncher.bridge.LoggerBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Collections
import kotlin.time.Duration.Companion.milliseconds

/** Maximum number of log lines kept in memory. */
private const val MAX_LOG_LINES = 2048

/**
 * Game log overlay.
 *
 * View replacement for the Compose `LogBox`: a RecyclerView fed by a buffered listener on
 * the launcher logger, with lines coloured by [LogHighlighter].
 */
class LogPanelView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    /** Currently requested log visibility. */
    var currentLogState: LogState = LogState.CLOSE
        set(value) {
            if (field == value) return
            field = value
            syncStreaming()
        }

    /** Invoked when the user closes the panel. */
    var onLogStateChange: (LogState) -> Unit = {}

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val buffer = Collections.synchronizedList(mutableListOf<String>())
    private val highlighter = LogHighlighter()
    private val adapter = LogLineAdapter(highlighter)
    private val refreshSignal = Channel<Unit>(capacity = Channel.CONFLATED)

    private val list: RecyclerView
    private var autoScroll = true
    private var streamJob: Job? = null

    init {
        orientation = VERTICAL
        LayoutInflater.from(context).inflate(R.layout.view_log_panel, this, true)

        list = findViewById(R.id.log_panel_list)
        list.layoutManager = LinearLayoutManager(context)
        list.adapter = adapter

        findViewById<android.view.View>(R.id.log_panel_close).setOnClickListener {
            currentLogState = LogState.CLOSE
            onLogStateChange(LogState.CLOSE)
        }

        findViewById<android.view.View>(R.id.log_panel_autoscroll).setOnClickListener {
            autoScroll = !autoScroll
            if (autoScroll) scrollToBottom()
        }

        syncStreaming()
    }

    /** Starts or stops consuming log lines depending on [currentLogState]. */
    private fun syncStreaming() {
        isVisible = currentLogState.value
        if (!currentLogState.value) {
            stopStreaming()
            return
        }
        if (streamJob?.isActive == true) return

        streamJob = scope.launch {
            val flushInterval = GameSettings.logBufferFlushInterval.getValue().toLong()
            // The native logger pushes every line to this listener.
            LoggerBridge.setListener { line -> buffer.add(line) }
            try {
                while (isActive) {
                    delay(flushInterval.milliseconds)
                    flushBuffer()
                }
            } finally {
                LoggerBridge.setListener(null)
            }
        }
    }

    private fun stopStreaming() {
        streamJob?.cancel()
        streamJob = null
        adapter.clear()
    }

    private fun flushBuffer() {
        if (buffer.isEmpty()) return
        val lines = synchronized(buffer) {
            val copy = buffer.toList()
            buffer.clear()
            copy
        }
        adapter.append(lines)
        post {
            if (autoScroll) scrollToBottom()
        }
    }

    private fun scrollToBottom() {
        val count = adapter.itemCount
        if (count > 0) list.scrollToPosition(count - 1)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        scope.cancel()
    }

    /**
     * Simple adapter holding the live log tail.
     */
    private class LogLineAdapter(
        private val highlighter: LogHighlighter
    ) : RecyclerView.Adapter<LogLineAdapter.Holder>() {

        private val lines = mutableListOf<String>()

        fun append(newLines: List<String>) {
            val start = lines.size
            lines.addAll(newLines)
            // Trim to the retention window.
            val overflow = lines.size - MAX_LOG_LINES
            if (overflow > 0) {
                lines.subList(0, overflow).clear()
                notifyDataSetChanged()
                return
            }
            notifyItemRangeInserted(start, newLines.size)
        }

        fun clear() {
            lines.clear()
            notifyDataSetChanged()
        }

        override fun getItemCount(): Int = lines.size

        override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): Holder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_log_line, parent, false)
            return Holder(view)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            holder.bind(highlighter.highlight(lines[position]))
        }

        class Holder(view: android.view.View) : RecyclerView.ViewHolder(view) {
            private val text: android.widget.TextView = view.findViewById(R.id.log_line_text)

            fun bind(content: CharSequence) {
                text.text = content
            }
        }
    }
}
