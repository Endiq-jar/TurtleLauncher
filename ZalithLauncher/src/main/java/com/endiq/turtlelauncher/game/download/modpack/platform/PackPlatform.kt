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

package com.endiq.turtlelauncher.game.download.modpack.platform

import androidx.annotation.DrawableRes
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.game.download.addon.platform.Platform

/**
 * 启动器支持的整合包格式
 * @param identifier 内部使用的标识名称
 */
enum class PackPlatform(
    val identifier: String,
    /** 格式图标，可直接用于 ImageView#setImageResource */
    @param:DrawableRes val iconRes: Int
) {
    CurseForge(Platform.CURSEFORGE.displayName, R.drawable.img_platform_curseforge),
    Modrinth(Platform.MODRINTH.displayName, R.drawable.img_platform_modrinth),
    MultiMC("MultiMC", R.drawable.img_platform_multimc),
    MCBBS("MCBBS", R.drawable.img_chest);

    /**
     * 格式名称，可直接用于 TextView
     */
    open fun getText(): String = this.identifier

}