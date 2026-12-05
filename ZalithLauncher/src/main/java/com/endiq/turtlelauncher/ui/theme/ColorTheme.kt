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

package com.endiq.turtlelauncher.ui.theme

import androidx.annotation.ColorInt

/**
 * One color role across all of the launcher's fixed palettes.
 *
 * Stored as ARGB ints so the values can be pushed straight into a Material 3 theme
 * overlay (`values/themes_palettes.xml`) or a View's background tint.
 */
data class ColorTheme(
    @param:ColorInt val embermire: Int,
    @param:ColorInt val velvetRose: Int,
    @param:ColorInt val mistwave: Int,
    @param:ColorInt val glacier: Int,
    @param:ColorInt val verdantField: Int,
    @param:ColorInt val urbanAsh: Int,
    @param:ColorInt val verdantDawn: Int
)

enum class ColorThemeType {
    DYNAMIC,
    EMBERMIRE,
    VELVET_ROSE,
    MISTWAVE,
    GLACIER,
    VERDANTFIELD,
    URBAN_ASH,
    VERDANT_DAWN,
    CUSTOM
}