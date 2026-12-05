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

package com.endiq.turtlelauncher.ui.control

import com.endiq.turtlelauncher.R

enum class HotbarRule(val nameRes: Int) {
    /**
     * 自动计算(一些情况下并不精准)
     */
    Auto(R.string.game_menu_option_hotbar_rule_auto),

    /**
     * 完全自定义大小
     */
    Custom(R.string.game_menu_option_hotbar_rule_custom)
}

/**
 * 自定义大小：0~1000比例下，计算百分比值
 */
fun Int.hotbarPercentage() = this / 1000f
