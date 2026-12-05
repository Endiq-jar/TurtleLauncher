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

package com.endiq.turtlelauncher.ui.control.input

import com.endiq.turtlelauncher.utils.ui.Point2D
import com.endiq.turtlelauncher.utils.ui.observable
import com.endiq.turtlelauncher.utils.ui.observableBool
import com.endiq.turtlelauncher.utils.ui.observableFloat

/** Smallest zoom factor of the input magnifier. */
private const val MIN_MAGNIFIER_ZOOM = 1.0f

/**
 * State of the text-input magnifier shown over the game surface.
 *
 * Compose-free: the flags are observable properties so a View can subscribe instead of
 * re-composing.
 */
class InputMagnifierState {
    var isVisible: Boolean by observableBool(false)
    var dismissedForInput: Boolean by observableBool(false)
        private set
    var zoom: Float by observableFloat(MIN_MAGNIFIER_ZOOM)
        private set
    var sourceCenter: Point2D by observable(Point2D(0f, 1f))
        private set

    /** Hides the magnifier and stops it reappearing for the current input session. */
    fun close() {
        isVisible = false
        dismissedForInput = true
    }

    /** Re-enables the magnifier for a fresh input session. */
    fun reset() {
        isVisible = false
        dismissedForInput = false
        zoom = MIN_MAGNIFIER_ZOOM
    }
}
