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

import com.endiq.turtlelauncher.path.PathManager

/**
 * Miscellaneous launcher behaviour.
 *
 * Keys and defaults are copied verbatim from the old TurtleLauncher's AllSettings, so
 * existing user data carries over with no migration step.
 */
object OtherSettings : SettingsRegistry() {

    val tcVibrateDuration = intSetting("tcVibrateDuration", 100)
    val launcherProfile = stringSetting("launcherProfile", "default")
    val defaultCtrl = stringSetting("defaultCtrl", PathManager.FILE_CTRLDEF_FILE)
    val defaultRuntime = stringSetting("defaultRuntime", "")
    val notificationPermissionRequest = boolSetting("notification_permission_request", false)
    val skipNotificationPermissionCheck = boolSetting("skipNotificationPermissionCheck", false)
    val localAccountReminders = boolSetting("localAccountReminders", true)
    val updateCheck = longSetting("updateCheck", 0L)
    val ignoreUpdate = stringSetting("ignoreUpdate", "")
    val noticeCheck = longSetting("noticeCheck", 0L)
    val noticeNumbering = intSetting("noticeNumbering", 0)
    val noticeDefault = boolSetting("noticeDefault", false)
    val whatsNewShownVersion = stringSetting("whatsNewShownVersion", "")
    val buttonSnapping = boolSetting("buttonSnapping", true)
    val buttonSnappingDistance = intSetting("buttonSnappingDistance", 8)
    val hotbarType = stringSetting("hotbarType", "auto")

}
