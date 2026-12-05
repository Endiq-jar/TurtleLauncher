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
import com.endiq.turtlelauncher.setting.OtherSettings
import com.endiq.turtlelauncher.setting.VideoExtraSettings
import com.endiq.turtlelauncher.setting.NetworkSettings
import com.endiq.turtlelauncher.setting.GyroSettings
import com.endiq.turtlelauncher.setting.MiscLeftoverSettings
import com.endiq.turtlelauncher.ui.settings.SettingsPageFragment
import com.endiq.turtlelauncher.ui.widget.SettingsEntry

/**
 * Other & Advanced page, ported from the old TurtleLauncher.
 */
class MiscAdvancedSettingsFragment : SettingsPageFragment() {

    override fun buildEntries(): List<SettingsEntry> = listOf(
        SettingsEntry.Header(R.string.xml_misc_advanced_settings_miscellaneous),
        SettingsEntry.IntSlider(R.string.xml_setting_tc_vibrate_duration, OtherSettings.tcVibrateDuration, 0, 100, step = 5),
        SettingsEntry.Text(R.string.xml_setting_launcher_profile, OtherSettings.launcherProfile),
        SettingsEntry.Text(R.string.xml_setting_default_ctrl, OtherSettings.defaultCtrl),
        SettingsEntry.Text(R.string.xml_setting_default_runtime, OtherSettings.defaultRuntime),
        SettingsEntry.Toggle(R.string.xml_setting_notification_permission_request, OtherSettings.notificationPermissionRequest),
        SettingsEntry.Toggle(R.string.xml_setting_skip_notification_permission_check, OtherSettings.skipNotificationPermissionCheck),
        SettingsEntry.Toggle(R.string.xml_setting_local_account_reminders, OtherSettings.localAccountReminders),
        SettingsEntry.Toggle(R.string.xml_setting_button_snapping, OtherSettings.buttonSnapping),
        SettingsEntry.IntSlider(R.string.xml_setting_button_snapping_distance, OtherSettings.buttonSnappingDistance, 0, 100, step = 1),
        SettingsEntry.Text(R.string.xml_setting_hotbar_type, OtherSettings.hotbarType),

        SettingsEntry.Header(R.string.xml_misc_advanced_settings_advanced),
        SettingsEntry.Text(R.string.xml_setting_driver, VideoExtraSettings.driver),
        SettingsEntry.Toggle(R.string.xml_setting_prefer_open_g_l_backend, VideoExtraSettings.preferOpenGLBackend),
        SettingsEntry.Text(R.string.xml_setting_lwjgl_compat_mode, VideoExtraSettings.lwjglCompatMode),
        SettingsEntry.Toggle(R.string.xml_setting_renderer_shader_cache_enabled, VideoExtraSettings.rendererShaderCacheEnabled),
        SettingsEntry.Toggle(R.string.xml_setting_renderer_debug_logging, VideoExtraSettings.rendererDebugLogging),
        SettingsEntry.Toggle(R.string.xml_setting_jni_batching, VideoExtraSettings.jniBatching),
        SettingsEntry.Toggle(R.string.xml_setting_jni_cached_references, VideoExtraSettings.jniCachedReferences),
        SettingsEntry.Toggle(R.string.xml_setting_native_object_pooling, VideoExtraSettings.nativeObjectPooling),
        SettingsEntry.Toggle(R.string.xml_setting_reduced_jni_calls, VideoExtraSettings.reducedJniCalls),
        SettingsEntry.Toggle(R.string.xml_setting_ignore_notch, VideoExtraSettings.ignoreNotch),
        SettingsEntry.Toggle(R.string.xml_setting_ignore_notch_launcher, VideoExtraSettings.ignoreNotchLauncher),
        SettingsEntry.Toggle(R.string.xml_setting_alternate_surface, VideoExtraSettings.alternateSurface),
        SettingsEntry.Toggle(R.string.xml_setting_force_vsync, VideoExtraSettings.forceVsync),
        SettingsEntry.Toggle(R.string.xml_setting_adaptive_vsync, VideoExtraSettings.adaptiveVsync),
        SettingsEntry.Toggle(R.string.xml_setting_low_latency_front_buffer, VideoExtraSettings.lowLatencyFrontBuffer),
        SettingsEntry.Toggle(R.string.xml_setting_auto_settings_optimizer, VideoExtraSettings.autoSettingsOptimizer),
        SettingsEntry.Text(R.string.xml_setting_last_graphics_benchmark, VideoExtraSettings.lastGraphicsBenchmark),

        SettingsEntry.Header(R.string.xml_misc_advanced_settings_network),
        SettingsEntry.Text(R.string.xml_setting_dns_server, NetworkSettings.dnsServer),
        SettingsEntry.Toggle(R.string.xml_setting_dual_channel_network, NetworkSettings.dualChannelNetwork),
        SettingsEntry.Toggle(R.string.xml_setting_resolution_auto_detect, NetworkSettings.resolutionAutoDetect),

        SettingsEntry.Header(R.string.xml_misc_advanced_settings_gyroscope_and_gamepad),
        SettingsEntry.Toggle(R.string.xml_setting_enable_gyro, GyroSettings.enableGyro),
        SettingsEntry.IntSlider(R.string.xml_setting_gyro_sensitivity, GyroSettings.gyroSensitivity, 0, 400),
        SettingsEntry.IntSlider(R.string.xml_setting_gyro_sample_rate, GyroSettings.gyroSampleRate, 0, 100),
        SettingsEntry.Toggle(R.string.xml_setting_gyro_smoothing, GyroSettings.gyroSmoothing),
        SettingsEntry.Toggle(R.string.xml_setting_gyro_invert_x, GyroSettings.gyroInvertX),
        SettingsEntry.Toggle(R.string.xml_setting_gyro_invert_y, GyroSettings.gyroInvertY),
        SettingsEntry.IntSlider(R.string.xml_setting_dead_zone_scale, GyroSettings.deadZoneScale, 0, 400),

        SettingsEntry.Header(R.string.xml_misc_advanced_settings_remaining_preferences),
        SettingsEntry.Text(R.string.xml_setting_java_args, MiscLeftoverSettings.javaArgs),
        SettingsEntry.IntSlider(R.string.xml_setting_hud_alpha, MiscLeftoverSettings.hudAlpha, 0, 400),
        SettingsEntry.Toggle(R.string.xml_setting_ai_assistant_cloud_brain, MiscLeftoverSettings.aiAssistantCloudBrain),
        SettingsEntry.Toggle(R.string.xml_setting_ai_web_search_enabled, MiscLeftoverSettings.aiWebSearchEnabled),
    )
}
