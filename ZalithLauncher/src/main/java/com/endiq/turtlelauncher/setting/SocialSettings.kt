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
 * Friends, emotes and social notification behaviour.
 *
 * Keys and defaults are copied verbatim from the old TurtleLauncher's AllSettings, so
 * existing user data carries over with no migration step.
 */
object SocialSettings : SettingsRegistry() {

    val socialNotificationsEnabled = boolSetting("socialNotificationsEnabled", true)
    val socialNotificationPreview = boolSetting("socialNotificationPreview", true)
    val socialPushToTalk = boolSetting("socialPushToTalk", false)
    val socialNoiseSuppression = boolSetting("socialNoiseSuppression", false)
    val emotesEnabled = boolSetting("emotesEnabled", true)
    val emoteWheelKeycode = intSetting("emoteWheelKeycode", 66)
    val curseForgeApiKey = stringSetting("curseforge_api_key", "")

}
