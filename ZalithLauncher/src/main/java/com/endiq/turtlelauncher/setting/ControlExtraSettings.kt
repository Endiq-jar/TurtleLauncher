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
 * Gesture, control-switcher and virtual-mouse behaviour.
 *
 * Keys and defaults are copied verbatim from the old TurtleLauncher's AllSettings, so
 * existing user data carries over with no migration step.
 */
object ControlExtraSettings : SettingsRegistry() {

    val disableGestures = boolSetting("disableGestures", true)
    val disableDoubleTap = boolSetting("disableDoubleTap", false)
    val controlSwitcherEnabled = boolSetting("controlSwitcherEnabled", true)
    val timeLongPressTrigger = intSetting("timeLongPressTrigger", 300)
    val buttonScale = intSetting("buttonscale", 100)
    val buttonAllCaps = boolSetting("buttonAllCaps", false)
    val mouseScale = intSetting("mousescale", 100)
    val mouseSpeed = intSetting("mousespeed", 100)
    val virtualMouseStart = boolSetting("mouse_start", true)
    val customMouse = stringSetting("custom_mouse", "")

}
