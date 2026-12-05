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

package com.endiq.turtlelauncher.ui.screens.settings

import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.setting.AiSettings
import com.endiq.turtlelauncher.ui.settings.SettingsPageFragment
import com.endiq.turtlelauncher.ui.widget.SettingsEntry

/**
 * Turtle AI page, ported from the old TurtleLauncher.
 */
class AiSettingsFragment : SettingsPageFragment() {

    override fun buildEntries(): List<SettingsEntry> = listOf(
        SettingsEntry.Header(R.string.xml_ai_settings_assistant),
        SettingsEntry.Toggle(R.string.xml_setting_ai_crash_help_enabled, AiSettings.aiCrashHelpEnabled),
        SettingsEntry.Text(R.string.xml_setting_ai_gemini_api_key, AiSettings.aiGeminiApiKey),
        SettingsEntry.Text(R.string.xml_setting_ai_voice, AiSettings.aiVoice),
        SettingsEntry.Text(R.string.xml_setting_ai_model_chat, AiSettings.aiModelChat),
        SettingsEntry.Text(R.string.xml_setting_ai_model_coding, AiSettings.aiModelCoding),
        SettingsEntry.Text(R.string.xml_setting_ai_model_reasoning, AiSettings.aiModelReasoning),
        SettingsEntry.Text(R.string.xml_setting_ai_model_fast, AiSettings.aiModelFast),
        SettingsEntry.Text(R.string.xml_setting_ai_model_vision, AiSettings.aiModelVision),
        SettingsEntry.Text(R.string.xml_setting_ai_model_image, AiSettings.aiModelImage),
        SettingsEntry.Text(R.string.xml_setting_ai_model_video, AiSettings.aiModelVideo),
        SettingsEntry.Text(R.string.xml_setting_ai_model_tts, AiSettings.aiModelTts),
        SettingsEntry.Text(R.string.xml_setting_ai_model_transcribe, AiSettings.aiModelTranscribe),
        SettingsEntry.Text(R.string.xml_setting_ai_model_live, AiSettings.aiModelLive),
        SettingsEntry.Toggle(R.string.xml_setting_ai_skin_filter_enabled, AiSettings.aiSkinFilterEnabled),
        SettingsEntry.Toggle(R.string.xml_setting_ai_assistant_enabled, AiSettings.aiAssistantEnabled),
        SettingsEntry.Toggle(R.string.xml_setting_ai_assistant_history_enabled, AiSettings.aiAssistantHistoryEnabled),
        SettingsEntry.Text(R.string.xml_setting_ai_language, AiSettings.aiLanguage),
        SettingsEntry.Text(R.string.xml_setting_ai_search_provider, AiSettings.aiSearchProvider),
        SettingsEntry.Text(R.string.xml_setting_ai_search_url, AiSettings.aiSearchUrl),
        SettingsEntry.Text(R.string.xml_setting_ai_search_api_key, AiSettings.aiSearchApiKey),
    )
}
