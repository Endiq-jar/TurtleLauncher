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
 * Gyroscope aiming and gamepad dead-zone.
 *
 * Keys and defaults are copied verbatim from the old TurtleLauncher's AllSettings, so
 * existing user data carries over with no migration step.
 */
object GyroSettings : SettingsRegistry() {

    val enableGyro = boolSetting("enableGyro", false)
    val gyroSensitivity = intSetting("gyroSensitivity", 100)
    val gyroSampleRate = intSetting("gyroSampleRate", 16)
    val gyroSmoothing = boolSetting("gyroSmoothing", true)
    val gyroInvertX = boolSetting("gyroInvertX", false)
    val gyroInvertY = boolSetting("gyroInvertY", false)
    val deadZoneScale = intSetting("gamepad_deadzone_scale", 100)

}
