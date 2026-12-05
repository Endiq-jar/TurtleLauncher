/*
 * Turtle Launcher
 * Copyright (C) 2025-2026 Endiq
 * Based on Zalith Launcher 2, Copyright (C) 2025-2026 Movtery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.endiq.turtlelauncher.setting

/**
 * Backend and LWJGL compatibility switches.
 *
 * Keys and defaults are copied verbatim from the old TurtleLauncher's AllSettings, so
 * existing user data carries over with no migration step.
 */
object VideoExtraSettings : SettingsRegistry() {

    val driver = stringSetting("driver", "Turnip")
    val preferOpenGLBackend = boolSetting("preferOpenGLBackend", true)
    val lwjglCompatMode = stringSetting("lwjglCompatMode", "auto")
    val rendererShaderCacheEnabled = boolSetting("rendererShaderCacheEnabled", true)
    val rendererDebugLogging = boolSetting("rendererDebugLogging", false)
    val jniBatching = boolSetting("jniBatching", true)
    val jniCachedReferences = boolSetting("jniCachedReferences", true)
    val nativeObjectPooling = boolSetting("nativeObjectPooling", true)
    val reducedJniCalls = boolSetting("reducedJniCalls", true)
    val ignoreNotch = boolSetting("ignoreNotch", true)
    val ignoreNotchLauncher = boolSetting("ignoreNotchLauncher", true)
    val alternateSurface = boolSetting("alternate_surface", false)
    val forceVsync = boolSetting("force_vsync", false)
    val adaptiveVsync = boolSetting("adaptive_vsync", false)
    val lowLatencyFrontBuffer = boolSetting("low_latency_rendering", false)
    val autoSettingsOptimizer = boolSetting("autoSettingsOptimizer", true)
    val lastGraphicsBenchmark = stringSetting("lastGraphicsBenchmark", "")

}
