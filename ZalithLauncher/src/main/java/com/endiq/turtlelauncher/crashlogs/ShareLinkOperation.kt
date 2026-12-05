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

package com.endiq.turtlelauncher.crashlogs

/**
 * State machine for uploading a crash log and sharing the resulting link.
 *
 * The UI half (dialogs) lives in `ui/screens/main/crashlogs`; this model is UI free so the
 * ViewModel and the View-based dialogs can both use it.
 */
sealed interface ShareLinkOperation {
    data object None : ShareLinkOperation

    /** Show the "do you want to upload?" prompt. */
    data object Tip : ShareLinkOperation

    /** Uploading; [apiRoot] is shown for transparency. */
    data class Uploading(val apiRoot: String) : ShareLinkOperation

    /** Upload failed. */
    data class Error(val error: Throwable) : ShareLinkOperation
}
