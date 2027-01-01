package app.endiq.turtlelauncher.feature.download.enums

import app.endiq.turtlelauncher.feature.download.platform.AbstractPlatformHelper
import app.endiq.turtlelauncher.feature.download.platform.curseforge.CurseForgeHelper
import app.endiq.turtlelauncher.feature.download.platform.github.GitHubHelper
import app.endiq.turtlelauncher.feature.download.platform.horizon.HorizonWebsiteHelper
import app.endiq.turtlelauncher.feature.download.platform.modrinth.ModrinthHelper
import app.endiq.turtlelauncher.feature.download.platform.nineminecraft.NineMinecraftWebsiteHelper

/**
 * Download sources offered in the Download screen's platform spinner.
 *
 * Modrinth, CurseForge, and GitHub are in-app Java Edition sources. Horizon is a Rust-edition-only
 * shortcut to its official catalog; its signed Horizon packages must not be routed through the
 * Java mod installers. 9Minecraft is a website-only source so third-party downloads stay under
 * the user's control.
 */
enum class Platform(val pName: String, val helper: AbstractPlatformHelper) {
    MODRINTH("Modrinth", ModrinthHelper()),
    CURSEFORGE("CurseForge", CurseForgeHelper()),
    GITHUB("GitHub", GitHubHelper()),
    HORIZON("Horizon (Rust Edition)", HorizonWebsiteHelper()),
    NINE_MINECRAFT("9Minecraft", NineMinecraftWebsiteHelper())
}
