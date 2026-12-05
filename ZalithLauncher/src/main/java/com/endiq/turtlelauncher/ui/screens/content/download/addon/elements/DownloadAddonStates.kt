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

package com.endiq.turtlelauncher.ui.screens.content.download.addon.elements

import com.endiq.turtlelauncher.ui.AndroidStringText

/** Loading state of an add-on (mod / resource pack / shader) detail download. */
sealed interface DownloadAddonState<T> {
    class Getting<T> : DownloadAddonState<T>
    data class Success<T>(val result: T) : DownloadAddonState<T>
    data class Error<T>(val message: AndroidStringText) : DownloadAddonState<T>
}

/** Paged-loading state of an add-on version list. */
sealed interface DownloadAddonVersionLoading {
    data object None : DownloadAddonVersionLoading

    /** A page load has been requested. */
    data object StartLoadPage : DownloadAddonVersionLoading

    /** Loading [chunk] of the list, page [page]. */
    data class LoadingPage(val chunk: Int, val page: Int) : DownloadAddonVersionLoading
}

/** Search result state of the add-on browser. */
sealed interface SearchAddonState {
    data object Searching : SearchAddonState
    data class Success(val page: AddonPage) : SearchAddonState
    data class Error(val message: AndroidStringText) : SearchAddonState
}
