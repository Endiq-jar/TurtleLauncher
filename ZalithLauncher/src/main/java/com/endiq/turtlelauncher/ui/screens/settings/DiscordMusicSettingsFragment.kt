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
import com.endiq.turtlelauncher.setting.DiscordSettings
import com.endiq.turtlelauncher.setting.MusicSettings
import com.endiq.turtlelauncher.setting.SocialSettings
import com.endiq.turtlelauncher.ui.settings.SettingsPageFragment
import com.endiq.turtlelauncher.ui.widget.SettingsEntry

/**
 * Discord & Music page, ported from the old TurtleLauncher.
 */
class DiscordMusicSettingsFragment : SettingsPageFragment() {

    override fun buildEntries(): List<SettingsEntry> = listOf(
        SettingsEntry.Header(R.string.xml_discord_music_settings_discord_rich_presence),
        SettingsEntry.Toggle(R.string.xml_setting_discord_rpc_presence_enabled, DiscordSettings.discordRpcPresenceEnabled),
        SettingsEntry.Text(R.string.xml_setting_discord_rpc_name, DiscordSettings.discordRpcName),
        SettingsEntry.Text(R.string.xml_setting_discord_rpc_details, DiscordSettings.discordRpcDetails),
        SettingsEntry.Text(R.string.xml_setting_discord_rpc_state, DiscordSettings.discordRpcState),
        SettingsEntry.Toggle(R.string.xml_setting_discord_rpc_show_elapsed, DiscordSettings.discordRpcShowElapsed),
        SettingsEntry.Text(R.string.xml_setting_discord_rpc_application_id, DiscordSettings.discordRpcApplicationId),
        SettingsEntry.Text(R.string.xml_setting_discord_rpc_large_image, DiscordSettings.discordRpcLargeImage),
        SettingsEntry.Text(R.string.xml_setting_discord_rpc_large_text, DiscordSettings.discordRpcLargeText),
        SettingsEntry.Text(R.string.xml_setting_discord_rpc_small_image, DiscordSettings.discordRpcSmallImage),
        SettingsEntry.Text(R.string.xml_setting_discord_rpc_small_text, DiscordSettings.discordRpcSmallText),
        SettingsEntry.Text(R.string.xml_setting_discord_rpc_type, DiscordSettings.discordRpcType),
        SettingsEntry.Text(R.string.xml_setting_discord_rpc_button1, DiscordSettings.discordRpcButton1),
        SettingsEntry.Text(R.string.xml_setting_discord_rpc_button1_url, DiscordSettings.discordRpcButton1Url),
        SettingsEntry.Text(R.string.xml_setting_discord_rpc_button2, DiscordSettings.discordRpcButton2),
        SettingsEntry.Text(R.string.xml_setting_discord_rpc_button2_url, DiscordSettings.discordRpcButton2Url),
        SettingsEntry.Text(R.string.xml_setting_discord_o_auth_redirect_uri, DiscordSettings.discordOAuthRedirectUri),
        SettingsEntry.Text(R.string.xml_setting_discord_o_auth_scopes, DiscordSettings.discordOAuthScopes),

        SettingsEntry.Header(R.string.xml_discord_music_settings_music),
        SettingsEntry.Toggle(R.string.xml_setting_music_enabled, MusicSettings.musicEnabled),
        SettingsEntry.IntSlider(R.string.xml_setting_music_volume, MusicSettings.musicVolume, 0, 100, step = 5),
        SettingsEntry.Text(R.string.xml_setting_music_playback_scope, MusicSettings.musicPlaybackScope),
        SettingsEntry.Text(R.string.xml_setting_music_selected_track_id, MusicSettings.musicSelectedTrackId),
        SettingsEntry.Text(R.string.xml_setting_music_playlist_json, MusicSettings.musicPlaylistJson),

        SettingsEntry.Header(R.string.xml_discord_music_settings_social),
        SettingsEntry.Toggle(R.string.xml_setting_social_notifications_enabled, SocialSettings.socialNotificationsEnabled),
        SettingsEntry.Toggle(R.string.xml_setting_social_notification_preview, SocialSettings.socialNotificationPreview),
        SettingsEntry.Toggle(R.string.xml_setting_social_push_to_talk, SocialSettings.socialPushToTalk),
        SettingsEntry.Toggle(R.string.xml_setting_social_noise_suppression, SocialSettings.socialNoiseSuppression),
        SettingsEntry.Toggle(R.string.xml_setting_emotes_enabled, SocialSettings.emotesEnabled),
        SettingsEntry.IntSlider(R.string.xml_setting_emote_wheel_keycode, SocialSettings.emoteWheelKeycode, 0, 264),
    )
}
