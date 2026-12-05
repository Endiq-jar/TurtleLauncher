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
 * Turtle AI: assistant, Gemini and the optional cloud brain.
 *
 * Keys and defaults are copied verbatim from the old TurtleLauncher's AllSettings, so
 * existing user data carries over with no migration step.
 */
object AiSettings : SettingsRegistry() {

    val aiCrashHelpEnabled = boolSetting("aiCrashHelpEnabled", false)
    val aiGeminiApiKey = stringSetting("aiGeminiApiKey", "")
    val aiVoice = stringSetting("aiVoice", "Kore")
    val aiModelChat = stringSetting("aiModelChat", "auto")
    val aiModelCoding = stringSetting("aiModelCoding", "auto")
    val aiModelReasoning = stringSetting("aiModelReasoning", "auto")
    val aiModelFast = stringSetting("aiModelFast", "auto")
    val aiModelVision = stringSetting("aiModelVision", "auto")
    val aiModelImage = stringSetting("aiModelImage", "auto")
    val aiModelVideo = stringSetting("aiModelVideo", "auto")
    val aiModelTts = stringSetting("aiModelTts", "auto")
    val aiModelTranscribe = stringSetting("aiModelTranscribe", "auto")
    val aiModelLive = stringSetting("aiModelLive", "auto")
    val aiSkinFilterEnabled = boolSetting("aiSkinFilterEnabled", false)
    val aiAssistantEnabled = boolSetting("aiAssistantEnabled", true)
    val aiAssistantHistoryEnabled = boolSetting("aiAssistantHistoryEnabled", true)
    val aiLanguage = stringSetting("aiLanguage", "auto")
    val aiSearchProvider = stringSetting("aiSearchProvider", "auto")
    val aiSearchUrl = stringSetting("aiSearchUrl", "")
    val aiSearchApiKey = stringSetting("aiSearchApiKey", "")

}
