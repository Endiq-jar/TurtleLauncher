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

package com.endiq.turtlelauncher.utils.festival

/**
 * 今天的节日信息，供界面层读取。
 *
 * View 层替代原来的 CompositionLocal：由 Application/Activity 在启动时写入，
 * 界面通过 [festivals] 读取。
 */
object FestivalRegistry {
    @Volatile
    private var current: List<Festival> = emptyList()

    val festivals: List<Festival> get() = current

    fun update(list: List<Festival>) {
        current = list
    }
}