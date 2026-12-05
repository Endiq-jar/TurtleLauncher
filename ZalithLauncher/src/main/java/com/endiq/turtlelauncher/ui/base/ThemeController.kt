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

package com.endiq.turtlelauncher.ui.base

import android.app.Activity
import android.content.res.Configuration
import android.os.Build
import androidx.annotation.StyleRes
import androidx.appcompat.app.AppCompatDelegate
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.setting.LauncherSettings
import com.endiq.turtlelauncher.setting.enums.DarkMode
import com.endiq.turtlelauncher.ui.theme.ColorThemeType
import com.google.android.material.color.DynamicColors

/**
 * Applies the launcher color theme to an Activity.
 *
 * This is the View-system replacement for the Compose `ZalithLauncherTheme` composable:
 * instead of recomposing a `ColorScheme`, it resolves a runtime theme overlay declared in
 * `values/themes_palettes.xml` and applies it to the activity, then optionally layers
 * Material You dynamic color on top.
 */
object ThemeController {

    /** Resolve and apply the dark/light mode for the whole process. */
    @JvmStatic
    fun applyMode() {
        AppCompatDelegate.setDefaultNightMode(
            when (LauncherSettings.launcherDarkMode.getValue()) {
                DarkMode.Enable -> AppCompatDelegate.MODE_NIGHT_YES
                DarkMode.Disable -> AppCompatDelegate.MODE_NIGHT_NO
                DarkMode.FollowSystem -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
        )
    }

    /** Apply the configured palette to [activity]. Call from `onCreate` before inflating. */
    @JvmStatic
    fun apply(activity: Activity) {
        val themeType = LauncherSettings.launcherColorTheme.getValue()
        if (themeType == ColorThemeType.DYNAMIC && supportsDynamicColor()) {
            DynamicColors.applyToActivityIfAvailable(activity)
        } else if (themeType != ColorThemeType.DYNAMIC) {
            activity.setTheme(themeFor(themeType, activity))
        }
    }

    private fun supportsDynamicColor(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    /** Map a saved [ColorThemeType] to a concrete XML theme overlay. */
    @StyleRes
    private fun themeFor(type: ColorThemeType, activity: Activity): Int {
        return when (type) {
            ColorThemeType.DYNAMIC -> R.style.AppTheme_TurtleLauncher
            ColorThemeType.EMBERMIRE -> R.style.Theme_Turtle_Embermire
            ColorThemeType.VELVET_ROSE -> R.style.Theme_Turtle_VelvetRose
            ColorThemeType.MISTWAVE -> R.style.Theme_Turtle_Mistwave
            ColorThemeType.GLACIER -> R.style.Theme_Turtle_Glacier
            ColorThemeType.VERDANTFIELD -> R.style.Theme_Turtle_VerdantField
            ColorThemeType.URBAN_ASH -> R.style.Theme_Turtle_UrbanAsh
            ColorThemeType.VERDANT_DAWN -> R.style.Theme_Turtle_VerdantDawn
            ColorThemeType.CUSTOM -> R.style.Theme_Turtle_Custom
        }
    }
}
