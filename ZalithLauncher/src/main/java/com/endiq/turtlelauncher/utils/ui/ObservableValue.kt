/*
 * Turtle Launcher
 * Copyright (C) 2025-2026 Endiq
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.endiq.turtlelauncher.utils.ui

import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/**
 * A mutable value that notifies listeners when it changes.
 *
 * This is the View-system replacement for Compose's `mutableStateOf` / `mutableIntStateOf`
 * in domain classes: it supports the same `var x by observable(initial)` delegation while
 * letting Fragments register a callback instead of recomposing.
 */
class ObservableValue<T>(initial: T) : ReadWriteProperty<Any?, T> {

    private var current: T = initial
    private val listeners = java.util.concurrent.CopyOnWriteArrayList<(T) -> Unit>()

    /** The current value. */
    var value: T
        get() = current
        set(newValue) {
            if (current == newValue) return
            current = newValue
            listeners.forEach { it(newValue) }
        }

    override fun getValue(thisRef: Any?, property: KProperty<*>): T = current

    override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
        this.value = value
    }

    /** Register a listener; returns a handle that removes it when invoked. */
    fun observe(listener: (T) -> Unit): AutoCloseable {
        listeners.add(listener)
        return AutoCloseable { listeners.remove(listener) }
    }

    /** Read without subscribing. */
    fun peek(): T = current

    override fun toString(): String = "ObservableValue($current)"
}

/** Creates an [ObservableValue] delegate. */
fun <T> observable(initial: T) = ObservableValue(initial)

/** Int specialization, mirrors `mutableIntStateOf`. */
fun observableInt(initial: Int) = ObservableValue(initial)

/** Float specialization, mirrors `mutableFloatStateOf`. */
fun observableFloat(initial: Float) = ObservableValue(initial)

/** Boolean specialization. */
fun observableBool(initial: Boolean) = ObservableValue(initial)
