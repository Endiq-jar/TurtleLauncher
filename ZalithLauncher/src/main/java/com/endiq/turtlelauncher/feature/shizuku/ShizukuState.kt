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

package com.endiq.turtlelauncher.feature.shizuku

/**
 * How far along the Shizuku/Sui setup this install currently is.
 *
 * Shizuku (a normal app, started over adb or as root) and Sui (a Magisk module) both
 * expose the same API, so nothing here distinguishes them — the only difference that
 * matters is the privilege level, reported as [ShizukuStatus.uid] (0 = root,
 * 2000 = the ADB shell user).
 */
enum class ShizukuState {
    /** No Shizuku and no Sui on the device at all. */
    NOT_INSTALLED,

    /** Shizuku is installed but its service has not been started since the last boot. */
    NOT_RUNNING,

    /** Service is up, but this app has not been granted (or was denied) access. */
    PERMISSION_DENIED,

    /** Service is up and we are authorized. Shell commands are possible. */
    READY
}

/** Snapshot of the Shizuku integration. */
data class ShizukuStatus(
    val state: ShizukuState = ShizukuState.NOT_INSTALLED,
    val version: Int = -1,
    val uid: Int = -1,
    val detail: String = ""
) {
    val isRoot: Boolean get() = uid == 0
}
