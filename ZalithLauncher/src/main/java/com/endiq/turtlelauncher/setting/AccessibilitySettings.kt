/*
 * Turtle Launcher
 * Copyright (C) 2025-2026 Endiq
 * Based on Zalith Launcher 2, Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.endiq.turtlelauncher.setting

/** Display and input accessibility. */
object AccessibilitySettings : SettingsRegistry() {

    /** Use a compact two-column layout where the screen allows it. */
    val compactMode = boolSetting("compactMode", false)

    /** Mirror the UI for left-handed use. */
    val leftHandedMode = boolSetting("leftHandedMode", false)

    /** Text scale, in percent. */
    val fontScale = intSetting("fontScale", 100, 75, 200)

    /** Boost contrast of text and dividers. */
    val highContrastMode = boolSetting("highContrastMode", false)

    /** Font family key; "default" follows the system. */
    val fontFamily = stringSetting("fontFamily", "default")
}
