package com.endiq.turtlelauncher.feature.download.enums

import com.endiq.turtlelauncher.feature.download.platform.AbstractPlatformHelper
import com.endiq.turtlelauncher.feature.download.platform.curseforge.CurseForgeHelper
import com.endiq.turtlelauncher.feature.download.platform.github.GitHubHelper
import com.endiq.turtlelauncher.feature.download.platform.horizon.HorizonWebsiteHelper
import com.endiq.turtlelauncher.feature.download.platform.modrinth.ModrinthHelper

/**
 * Download sources offered in the Download screen's platform spinner.
 *
 * Modrinth, CurseForge, and GitHub remain the in-app Java Edition sources. Horizon is a
 * Rust-edition-only shortcut to its official catalog; its signed Horizon packages must not be
 * routed through the Java mod installers.
 */
enum class Platform(val pName: String, val helper: AbstractPlatformHelper) {
    MODRINTH("Modrinth", ModrinthHelper()),
    CURSEFORGE("CurseForge", CurseForgeHelper()),
    GITHUB("GitHub", GitHubHelper()),
    HORIZON("Horizon (Rust Edition)", HorizonWebsiteHelper())
}
