package app.endiq.turtlelauncher.feature.download.platform.horizon

import app.endiq.turtlelauncher.feature.download.Filters
import app.endiq.turtlelauncher.feature.download.item.InfoItem
import app.endiq.turtlelauncher.feature.download.item.ModLoaderWrapper
import app.endiq.turtlelauncher.feature.download.item.SearchResult
import app.endiq.turtlelauncher.feature.download.item.ScreenshotItem
import app.endiq.turtlelauncher.feature.download.item.VersionItem
import app.endiq.turtlelauncher.feature.download.platform.AbstractPlatformHelper
import app.endiq.turtlelauncher.feature.download.platform.PlatformNotSupportedException
import app.endiq.turtlelauncher.modloaders.modpacks.api.ApiHandler
import java.io.File

/**
 * Horizon's Rust-edition catalog (mods, modpacks, resource packs, shader packs, and data packs)
 * is currently a website-only destination in TurtleLauncher. The Horizon registry uses signed
 * .hmod/.hpack packages and has its own verification,
 * compatibility, and install pipeline; sending those files through the Java/CurseForge
 * installer would be unsafe and incorrect. The Download screen intercepts this source and
 * opens the official catalog rather than treating it like a Java mod platform.
 */
class HorizonWebsiteHelper : AbstractPlatformHelper(ApiHandler(HORIZON_MODS_URL)) {
    override fun copy(): AbstractPlatformHelper = HorizonWebsiteHelper()

    override fun getWebUrl(infoItem: InfoItem): String = HORIZON_MODS_URL
    override fun getScreenshots(projectId: String): List<ScreenshotItem> = emptyList()

    override fun searchMod(filters: Filters, lastResult: SearchResult): SearchResult? = unsupported()
    override fun searchModPack(filters: Filters, lastResult: SearchResult): SearchResult? = unsupported()
    override fun searchResourcePack(filters: Filters, lastResult: SearchResult): SearchResult? = unsupported()
    override fun searchWorld(filters: Filters, lastResult: SearchResult): SearchResult? = unsupported()
    override fun searchShaderPack(filters: Filters, lastResult: SearchResult): SearchResult? = unsupported()

    override fun getModVersions(infoItem: InfoItem, force: Boolean): List<VersionItem>? = unsupported()
    override fun getModPackVersions(infoItem: InfoItem, force: Boolean): List<VersionItem>? = unsupported()
    override fun getResourcePackVersions(infoItem: InfoItem, force: Boolean): List<VersionItem>? = unsupported()
    override fun getWorldVersions(infoItem: InfoItem, force: Boolean): List<VersionItem>? = unsupported()
    override fun getShaderPackVersions(infoItem: InfoItem, force: Boolean): List<VersionItem>? = unsupported()

    override fun installMod(infoItem: InfoItem, version: VersionItem, targetPath: File, progressKey: String) = unsupported()
    override fun installModPack(version: VersionItem, customName: String): ModLoaderWrapper? = unsupported()
    override fun installResourcePack(infoItem: InfoItem, version: VersionItem, targetPath: File, progressKey: String) = unsupported()
    override fun installWorld(infoItem: InfoItem, version: VersionItem, targetPath: File, progressKey: String) = unsupported()
    override fun installShaderPack(infoItem: InfoItem, version: VersionItem, targetPath: File, progressKey: String) = unsupported()

    private fun unsupported(): Nothing = throw PlatformNotSupportedException(
        "Horizon packages open in the official Rust-edition catalog."
    )

    companion object {
        const val HORIZON_MODS_URL = "https://playhorizon.dev/mods"
    }
}
