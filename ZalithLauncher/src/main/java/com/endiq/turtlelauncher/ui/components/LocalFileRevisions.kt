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

package com.endiq.turtlelauncher.ui.components

import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Revision table for locally written image files.
 *
 * Any operation that overwrites or deletes a local image must call [notifyChanged] once
 * the write completes, otherwise views already showing that file keep the stale bitmap.
 *
 * Replaces the Compose snapshot-state version with plain concurrent state plus an
 * observer list, since View-based image widgets re-read on demand.
 */
object LocalFileRevisions {
    private val revisions = ConcurrentHashMap<String, Long>()
    private val revalidation = AtomicLong(0)
    private val listeners = mutableSetOf<() -> Unit>()

    /** Generation counter bumped by [revalidateAll]; changing it invalidates every image. */
    val revalidationGeneration: Long get() = revalidation.get()

    /** @return the change generation for [file]; 0 the first time it is read. */
    fun revisionOf(file: File): Long = revisions[file.absolutePath] ?: 0L

    /** Declares that the given files' contents changed. */
    fun notifyChanged(vararg files: File?) {
        if (files.isEmpty()) return
        val generation = System.nanoTime()
        files.filterNotNull().forEach { revisions[it.absolutePath] = generation }
        dispatch()
    }

    /** Forces every observer to re-read its file metadata. */
    fun revalidateAll() {
        revalidation.incrementAndGet()
        revisions.clear()
        dispatch()
    }

    /** Registers a callback fired on any revision change. */
    fun addListener(listener: () -> Unit) {
        synchronized(listeners) { listeners.add(listener) }
    }

    /** Removes a previously registered callback. */
    fun removeListener(listener: () -> Unit) {
        synchronized(listeners) { listeners.remove(listener) }
    }

    private fun dispatch() {
        val snapshot = synchronized(listeners) { listeners.toList() }
        snapshot.forEach { it() }
    }
}
