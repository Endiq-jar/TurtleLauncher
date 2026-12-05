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

/**
 * Launcher appearance: theme, transitions, backgrounds, icons.
 *
 * Ported from the old launcher's "Launcher" + "Logo" groups; the animation entries back
 * the slide/bounce/fade/zoom transitions it shipped.
 */
object AppearanceSettings : SettingsRegistry() {

    // ---- Theme ----

    /** "dark", "light" or "system". */
    val launcherTheme = stringSetting("launcherTheme", "dark")

    /** Selected built-in logo. */
    val selectedLogo = stringSetting("selectedLogo", "0018-original-moonrise-stars.png")

    /** Whether the logo pack has been unpacked to disk. */
    val logoPackUnpacked = boolSetting("logoPackUnpacked", false)

    // ---- Transitions ----

    /** Enable screen transitions. */
    val animation = boolSetting("animation", true)

    /** Transition duration in milliseconds. */
    val animationSpeed = intSetting("animationSpeed", 300, 100, 1000)

    /** Enter transition key: slide_up, bounce, fade, zoom. */
    val animationEnter = stringSetting("animationEnter", "slide_up")

    /** Exit transition key. */
    val animationExit = stringSetting("animationExit", "slide_up")

    /** Opacity of the page backdrop, in percent. */
    val pageOpacity = intSetting("pageOpacity", 100, 20, 100)

    // ---- Backgrounds & icons ----

    /** Custom background image path; blank follows the theme. */
    val customBackgroundPath = stringSetting("customBackgroundPath", "")

    /** Treat [customBackgroundPath] as a looping video. */
    val customBackgroundIsVideo = boolSetting("customBackgroundIsVideo", false)

    /** Icon pack path; blank uses the bundled icons. */
    val iconPackPath = stringSetting("iconPackPath", "")
}
