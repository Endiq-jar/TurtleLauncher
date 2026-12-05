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

package com.endiq.turtlelauncher.ui.screens.content

/**
 * Which login sheet to open when the account manager is first entered.
 */
enum class FirstLoginMenu {
    /** Do not open anything. */
    NONE,

    /** Open the Microsoft login sheet. */
    MICROSOFT,

    /** Open the full login chooser. */
    NORMAL
}
