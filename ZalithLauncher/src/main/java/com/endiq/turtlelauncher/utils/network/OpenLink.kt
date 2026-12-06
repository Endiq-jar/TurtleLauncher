/*
 * Turtle Launcher
 * Copyright (C) 2025-2026 Endiq
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.endiq.turtlelauncher.utils.network

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.endiq.turtlelauncher.utils.logging.Logger

/** Opens [url] in the matching external app; failures are logged, never thrown. */
fun openLink(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }.onFailure {
        Logger.warning("OpenLink", "Failed to open $url", it)
    }
}
