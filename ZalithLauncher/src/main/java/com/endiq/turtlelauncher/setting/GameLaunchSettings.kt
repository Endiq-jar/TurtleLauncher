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
 * Per-launch Java/ARG and in-game menu behaviour.
 *
 * Keys and defaults are copied verbatim from the old TurtleLauncher's AllSettings, so
 * existing user data carries over with no migration step.
 */
object GameLaunchSettings : SettingsRegistry() {

    val autoSetGameLanguage = boolSetting("autoSetGameLanguage", true)
    val gameLanguageOverridden = boolSetting("gameLanguageOverridden", false)
    val setGameLanguage = stringSetting("setGameLanguage", "system")
    val selectRuntimeMode = stringSetting("selectRuntimeMode", "auto")
    val javaSandbox = boolSetting("java_sandbox", true)
    val awtCanvasSizeCap = intSetting("awtCanvasSizeCap", 720)
    val localSkinServerEnabled = boolSetting("localSkinServerEnabled", true)
    val localSkinServerLanVisible = boolSetting("localSkinServerLanVisible", false)
    val gameMenuShowMemory = boolSetting("gameMenuShowMemory", false)
    val gameMenuShowNativeMemory = boolSetting("gameMenuShowNativeMemory", false)
    val gameMenuShowFPS = boolSetting("gameMenuShowFPS", true)
    val gameMenuMemoryText = stringSetting("gameMenuMemoryText", "M:")
    val gameMenuLocation = stringSetting("gameMenuLocation", "center")
    val gameMenuInfoRefreshRate = intSetting("gameMenuInfoRefreshRate", 250)
    val gameMenuAlpha = intSetting("gameMenuAlpha", 100)
    val darkModeEnabled = boolSetting("darkModeEnabled", false)
    val pvpOverlayPreset = boolSetting("pvpOverlayPreset", false)

}
