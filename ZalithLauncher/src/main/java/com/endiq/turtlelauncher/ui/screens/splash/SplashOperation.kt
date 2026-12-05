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

package com.endiq.turtlelauncher.ui.screens.splash

/**
 * The phases of the startup sequence.
 *
 * A plain enum now that the splash screen is a single Activity with toggled views instead
 * of a Compose Navigation back stack.
 */
enum class SplashOperation {
    /** Preparing, nothing to show yet. */
    Loading,

    /** First run: asking the user to accept the agreement. */
    Welcome,

    /** Unpacking runtimes and launcher components. */
    Unpacking,

    /** The APK architecture does not match the device. */
    ArchMismatch
}
