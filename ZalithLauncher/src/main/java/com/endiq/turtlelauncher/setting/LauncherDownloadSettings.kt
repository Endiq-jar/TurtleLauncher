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
 * Downloading, verification and update checks.
 *
 * Keys and defaults are copied verbatim from the old TurtleLauncher's AllSettings, so
 * existing user data carries over with no migration step.
 */
object LauncherDownloadSettings : SettingsRegistry() {

    val checkLibraries = boolSetting("checkLibraries", true)
    val verifyManifest = boolSetting("verifyManifest", true)
    val resourceImageCache = boolSetting("resourceImageCache", true)
    val addFullResourceName = boolSetting("addFullResourceName", true)
    val downloadSource = stringSetting("downloadSource", "default")
    val maxDownloadThreads = intSetting("maxDownloadThreads", 128)
    val enableLogOutput = boolSetting("enableLogOutput", false)
    val quitLauncher = boolSetting("quitLauncher", true)
    val acceptPreReleaseUpdates = boolSetting("acceptPreReleaseUpdates", false)
    val acceptPreReleaseUpdates = boolSetting("acceptPreReleaseUpdates", false)
    val autoCheckPluginUpdates = boolSetting("autoCheckPluginUpdates", true)
    val lastPluginUpdateCheck = longSetting("lastPluginUpdateCheck", 0L)
    val autoCheckForUpdates = boolSetting("autoCheckForUpdates", true)

}
