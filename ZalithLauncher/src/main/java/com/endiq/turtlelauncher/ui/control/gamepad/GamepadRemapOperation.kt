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

package com.endiq.turtlelauncher.ui.control.gamepad

/**
 * Progress of the gamepad button remapping flow.
 */
sealed interface GamepadRemapOperation {
    data object None : GamepadRemapOperation

    /** Prompt shown before remapping starts. */
    data class Tip(val deviceName: String) : GamepadRemapOperation

    /** Waiting for the user to press a button on [deviceName]. */
    data class Remapping(val deviceName: String) : GamepadRemapOperation

    /** Remapping completed. */
    data object Finished : GamepadRemapOperation
}
