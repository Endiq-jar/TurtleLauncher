package com.endiq.turtlelauncher.feature.download.enums

import com.endiq.turtlelauncher.feature.download.platform.AbstractPlatformHelper
import com.endiq.turtlelauncher.feature.download.platform.curseforge.CurseForgeHelper
import com.endiq.turtlelauncher.feature.download.platform.github.GitHubHelper
import com.endiq.turtlelauncher.feature.download.platform.modrinth.ModrinthHelper

/**
 * Download sources offered in the Download screen's platform spinner.
 *
 * Modrinth and CurseForge remain available alongside GitHub. GitHub currently searches public
 * Minecraft mod repositories and downloadable release JARs; other resource tabs report a clear
 * unsupported message instead of returning misleading empty results. Platform limitations are
 * surfaced through [com.endiq.turtlelauncher.feature.download.platform.PlatformNotSupportedException].
 */
enum class Platform(val pName: String, val helper: AbstractPlatformHelper) {
    MODRINTH("Modrinth", ModrinthHelper()),
    CURSEFORGE("CurseForge", CurseForgeHelper()),
    GITHUB("GitHub", GitHubHelper())
}
