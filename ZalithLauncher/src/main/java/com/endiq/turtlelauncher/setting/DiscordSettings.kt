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
 * Discord Rich Presence and the social/friends surface.
 *
 * Keys and defaults are copied verbatim from the old TurtleLauncher's AllSettings, so
 * existing user data carries over with no migration step.
 */
object DiscordSettings : SettingsRegistry() {

    val discordRpcPresenceEnabled = boolSetting("discordRpcPresenceEnabled", true)
    val discordRpcName = stringSetting("discordRpcName", "Turtle Launcher")
    val discordRpcDetails = stringSetting("discordRpcDetails", "Playing {version}")
    val discordRpcState = stringSetting("discordRpcState", "Launched with Turtle Launcher")
    val discordRpcShowElapsed = boolSetting("discordRpcShowElapsed", true)
    val discordRpcApplicationId = stringSetting("discordRpcApplicationId", "")
    val discordRpcLargeImage = stringSetting("discordRpcLargeImage", "")
    val discordRpcLargeText = stringSetting("discordRpcLargeText", "Turtle Launcher")
    val discordRpcSmallImage = stringSetting("discordRpcSmallImage", "")
    val discordRpcSmallText = stringSetting("discordRpcSmallText", "")
    val discordRpcType = stringSetting("discordRpcType", "0")
    val discordRpcButton1 = stringSetting("discordRpcButton1", "")
    val discordRpcButton1Url = stringSetting("discordRpcButton1Url", "")
    val discordRpcButton2 = stringSetting("discordRpcButton2", "")
    val discordRpcButton2Url = stringSetting("discordRpcButton2Url", "")
    val discordOAuthRedirectUri = stringSetting("discordOAuthRedirectUri", "")
    val discordOAuthScopes = stringSetting("discordOAuthScopes", "")

}
