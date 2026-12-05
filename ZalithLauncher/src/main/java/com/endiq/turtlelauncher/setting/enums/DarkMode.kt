/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.endiq.turtlelauncher.setting.enums

import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.setting.LauncherSettings

/**
 * 启动器UI深色主题
 */
enum class DarkMode(val textRes: Int) {
    Enable(R.string.generic_enable),
    Disable(R.string.generic_disable),

    /**
     * 跟随系统变化
     */
    FollowSystem(R.string.generic_follow_system)
}

/**
 * 当前启动器是否处于深色主题模式中。
 *
 * View 层版本：由设置值和系统配置共同决定，Activity 在重建时重新计算。
 */
fun isLauncherInDarkTheme(context: android.content.Context): Boolean =
    when (LauncherSettings.launcherDarkMode.getValue()) {
        DarkMode.Enable -> true
        DarkMode.Disable -> false
        DarkMode.FollowSystem ->
            (context.resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
    }