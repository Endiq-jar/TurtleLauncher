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

package com.endiq.turtlelauncher.setting

/**
 * Experimental switches. Each of these changes engine behaviour in ways that can break a
 * specific device or renderer, so none are on by default.
 */
object ExperimentalSettings : SettingsRegistry() {

    /** Write shaders to disk for inspection. */
    val dumpShaders = boolSetting("dumpShaders", false)

    /** Boot the JVM with a smaller class-data-sharing archive. */
    val fastBoot = boolSetting("fastBoot", true)

    /** Skip the launcher's own resource extraction pass when the files are present. */
    val backgroundAssetPrefetch = boolSetting("backgroundAssetPrefetch", true)

    /** Keep the JVM warm between launches. */
    val smartWarmStart = boolSetting("smartWarmStart", true)

    /** Detect ANR windows and report them. */
    val anrDetectorEnabled = boolSetting("anrDetectorEnabled", true)

    /** ANR threshold in milliseconds. */
    val anrTimeoutMs = intSetting("anrTimeoutMs", 5000, 1000, 20000)

    /** Fall back to offline mode when the auth servers are unreachable. */
    val offlineModeFallback = boolSetting("offlineModeFallback", true)
}
