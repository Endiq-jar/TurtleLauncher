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

package com.endiq.turtlelauncher.ui.code_editor

import io.github.rosemoe.sora.text.Content

/**
 * Content state of the in-app code editor.
 */
sealed interface EditorState {
    data object Loading : EditorState

    /** The file was read; [content] is the live editor buffer. */
    data class Success(val content: Content) : EditorState
}
