package app.endiq.turtlelauncher.feature.download.platform.nineminecraft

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
 * NineMinecraft is exposed as a website handoff rather than an automated downloader. The site
 * hosts third-party files and ad/redirect download flows, so keep installation and file handling
 * under the user's control in their browser.
 */
class NineMinecraftWebsiteHelper : AbstractPlatformHelper(ApiHandler(NINE_MINECRAFT_URL)) {
    override fun copy(): AbstractPlatformHelper = NineMinecraftWebsiteHelper()

    override fun getWebUrl(infoItem: InfoItem): String = NINE_MINECRAFT_URL
    override fun getScreenshots(projectId: String): List<ScreenshotItem> = emptyList()

    override fun searchMod(filters: Filters, lastResult: SearchResult): SearchResult? = websiteOnly()
    override fun searchModPack(filters: Filters, lastResult: SearchResult): SearchResult? = websiteOnly()
    override fun searchResourcePack(filters: Filters, lastResult: SearchResult): SearchResult? = websiteOnly()
    override fun searchWorld(filters: Filters, lastResult: SearchResult): SearchResult? = websiteOnly()
    override fun searchShaderPack(filters: Filters, lastResult: SearchResult): SearchResult? = websiteOnly()

    override fun getModVersions(infoItem: InfoItem, force: Boolean): List<VersionItem>? = websiteOnly()
    override fun getModPackVersions(infoItem: InfoItem, force: Boolean): List<VersionItem>? = websiteOnly()
    override fun getResourcePackVersions(infoItem: InfoItem, force: Boolean): List<VersionItem>? = websiteOnly()
    override fun getWorldVersions(infoItem: InfoItem, force: Boolean): List<VersionItem>? = websiteOnly()
    override fun getShaderPackVersions(infoItem: InfoItem, force: Boolean): List<VersionItem>? = websiteOnly()

    override fun installMod(infoItem: InfoItem, version: VersionItem, targetPath: File, progressKey: String) = websiteOnly()
    override fun installModPack(version: VersionItem, customName: String): ModLoaderWrapper? = websiteOnly()
    override fun installResourcePack(infoItem: InfoItem, version: VersionItem, targetPath: File, progressKey: String) = websiteOnly()
    override fun installWorld(infoItem: InfoItem, version: VersionItem, targetPath: File, progressKey: String) = websiteOnly()
    override fun installShaderPack(infoItem: InfoItem, version: VersionItem, targetPath: File, progressKey: String) = websiteOnly()

    private fun websiteOnly(): Nothing = throw PlatformNotSupportedException(
        "NineMinecraft opens as a website source; browse and download files directly from the site."
    )

    companion object {
        const val NINE_MINECRAFT_URL = "https://www.9minecraft.net/"
    }
}
