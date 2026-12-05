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

package com.endiq.turtlelauncher.ui.screens.content.elements

import com.endiq.turtlelauncher.R

/**
 * Sort order for the list screens.
 */
enum class SortByEnum(val textRes: Int) {
    /** Sort by display name. */
    Name(R.string.sort_by_name),

    /** Sort by file name. */
    FileName(R.string.sort_by_file_name),

    /** Sort by last modified time. */
    FileModifiedTime(R.string.sort_by_last_modified),

    /** Sort by last played time. */
    LastPlayed(R.string.sort_by_last_played)
}
