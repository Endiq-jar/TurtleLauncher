package com.endiq.turtlelauncher.feature.download.platform.github

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.endiq.turtlelauncher.feature.download.Filters
import com.endiq.turtlelauncher.feature.download.enums.Category
import com.endiq.turtlelauncher.feature.download.enums.Classify
import com.endiq.turtlelauncher.feature.download.enums.ModLoader
import com.endiq.turtlelauncher.feature.download.enums.Platform
import com.endiq.turtlelauncher.feature.download.enums.VersionType
import com.endiq.turtlelauncher.feature.download.install.InstallHelper
import com.endiq.turtlelauncher.feature.download.item.InfoItem
import com.endiq.turtlelauncher.feature.download.item.ModInfoItem
import com.endiq.turtlelauncher.feature.download.item.ModLoaderWrapper
import com.endiq.turtlelauncher.feature.download.item.ScreenshotItem
import com.endiq.turtlelauncher.feature.download.item.SearchResult
import com.endiq.turtlelauncher.feature.download.item.VersionItem
import com.endiq.turtlelauncher.feature.download.platform.AbstractPlatformHelper
import com.endiq.turtlelauncher.feature.download.platform.PlatformNotSupportedException
import net.endiq.launcher.modloaders.modpacks.api.ApiHandler
import java.io.File
import java.time.Instant
import java.util.Date

/** Public GitHub releases provide a third source for Minecraft mods without an API key. */
class GitHubHelper : AbstractPlatformHelper(ApiHandler("https://api.github.com")) {
    override fun copy(): AbstractPlatformHelper = GitHubHelper()

    override fun getWebUrl(infoItem: InfoItem): String = "https://github.com/${infoItem.slug}"

    override fun getScreenshots(projectId: String): List<ScreenshotItem> = emptyList()

    override fun searchMod(filters: Filters, lastResult: SearchResult): SearchResult {
        if (filters.category != Category.ALL && filters.category.modrinthName.isNullOrBlank()) {
            throw PlatformNotSupportedException(
                "GitHub does not have a matching topic for the ${filters.category.name} category."
            )
        }

        val query = buildList {
            add("minecraft")
            add("mod")
            filters.name.trim().takeIf { it.isNotEmpty() }?.let { add(it) }
            filters.category.modrinthName?.takeIf { filters.category != Category.ALL }?.let { add("topic:$it") }
            filters.modloader?.takeIf { it != ModLoader.ALL }?.modrinthName?.takeIf { it.isNotBlank() }?.let { add(it) }
            filters.mcVersion?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
        }.joinToString(" ")

        val sort = when (filters.sort) {
            com.endiq.turtlelauncher.feature.download.enums.Sort.DOWNLOADS,
            com.endiq.turtlelauncher.feature.download.enums.Sort.POPULARITY -> "stars"
            com.endiq.turtlelauncher.feature.download.enums.Sort.UPDATED,
            com.endiq.turtlelauncher.feature.download.enums.Sort.NEWEST -> "updated"
            com.endiq.turtlelauncher.feature.download.enums.Sort.RELEVANT -> null
        }
        val page = lastResult.previousCount / PAGE_SIZE + 1
        val response = apiCall { GitHubApiClient.searchRepositories(query, page, sort) }
            .takeIf { it.isJsonObject }?.asJsonObject
            ?: throw PlatformNotSupportedException("GitHub returned an unexpected repository search response.")
        val entries = response.arrayOrNull("items")
        val mapped = entries?.mapNotNull { element ->
            element.objectOrNull()?.let(::mapRepository)
        }.orEmpty()
        val total = response.intOrNull("total_count") ?: 0
        val newCount = lastResult.previousCount + mapped.size

        return lastResult.apply {
            infoItems.addAll(mapped)
            previousCount = newCount
            totalResultCount = total
            // GitHub's search API caps paging at 1,000 results.
            isLastPage = mapped.size < PAGE_SIZE || newCount >= total || newCount >= MAX_SEARCH_RESULTS
        }
    }

    override fun searchModPack(filters: Filters, lastResult: SearchResult): SearchResult? = unsupported("modpacks")
    override fun searchResourcePack(filters: Filters, lastResult: SearchResult): SearchResult? = unsupported("resource packs")
    override fun searchWorld(filters: Filters, lastResult: SearchResult): SearchResult? = unsupported("world downloads")
    override fun searchShaderPack(filters: Filters, lastResult: SearchResult): SearchResult? = unsupported("shader packs")

    override fun getModVersions(infoItem: InfoItem, force: Boolean): List<VersionItem> {
        val releases = apiCall { GitHubApiClient.releases(infoItem.projectId) }
        if (!releases.isJsonArray) return emptyList()
        val versions = mutableListOf<VersionItem>()
        for (releaseElement in releases.asJsonArray) {
            val release = releaseElement.objectOrNull() ?: continue
            if (release.booleanOrNull("draft") == true) continue
            val tag = release.stringOrNull("tag_name").orEmpty()
            val releaseName = release.stringOrNull("name")?.takeIf { it.isNotBlank() } ?: tag
            val uploadDate = parseDate(release.stringOrNull("published_at") ?: release.stringOrNull("created_at"))
            val versionType = if (release.booleanOrNull("prerelease") == true) VersionType.ALPHA else VersionType.RELEASE
            val gameVersions = MC_VERSION.findAll("$releaseName $tag")
                .map { it.value }
                .distinct()
                .toList()
            val assets = release.arrayOrNull("assets") ?: continue
            for (assetElement in assets) {
                val asset = assetElement.objectOrNull() ?: continue
                val fileName = asset.stringOrNull("name") ?: continue
                if (!fileName.endsWith(".jar", ignoreCase = true)) continue
                val downloadUrl = asset.stringOrNull("browser_download_url") ?: continue
                versions += VersionItem(
                    infoItem.projectId,
                    if (releaseName.isBlank()) fileName else "$releaseName · $fileName",
                    asset.longOrNull("download_count") ?: 0L,
                    uploadDate,
                    gameVersions,
                    versionType,
                    fileName,
                    null,
                    downloadUrl,
                )
            }
        }
        return versions
    }

    override fun getModPackVersions(infoItem: InfoItem, force: Boolean): List<VersionItem>? = unsupported("modpacks")
    override fun getResourcePackVersions(infoItem: InfoItem, force: Boolean): List<VersionItem>? = unsupported("resource packs")
    override fun getWorldVersions(infoItem: InfoItem, force: Boolean): List<VersionItem>? = unsupported("world downloads")
    override fun getShaderPackVersions(infoItem: InfoItem, force: Boolean): List<VersionItem>? = unsupported("shader packs")

    override fun installMod(infoItem: InfoItem, version: VersionItem, targetPath: File, progressKey: String) {
        InstallHelper.downloadFile(version, targetPath, progressKey)
    }

    override fun installModPack(version: VersionItem, customName: String): ModLoaderWrapper? = unsupported("modpacks")
    override fun installResourcePack(infoItem: InfoItem, version: VersionItem, targetPath: File, progressKey: String) = unsupported("resource packs")
    override fun installWorld(infoItem: InfoItem, version: VersionItem, targetPath: File, progressKey: String) = unsupported("world downloads")
    override fun installShaderPack(infoItem: InfoItem, version: VersionItem, targetPath: File, progressKey: String) = unsupported("shader packs")

    private fun mapRepository(repository: JsonObject): InfoItem? {
        val name = repository.stringOrNull("name") ?: return null
        val fullName = repository.stringOrNull("full_name") ?: return null
        val owner = repository.objectOrNull("owner")
        val topics = repository.arrayOrNull("topics")?.mapNotNull { it.stringOrNull() }?.toSet().orEmpty()
        val categories = Category.entries.filter {
            it.classify == Classify.MOD && it.modrinthName?.let { topic -> topics.contains(topic) } == true
        }
        val loaders = buildList {
            if ("fabric" in topics) add(ModLoader.FABRIC)
            if ("forge" in topics) add(ModLoader.FORGE)
            if ("neoforge" in topics) add(ModLoader.NEOFORGE)
            if ("quilt" in topics) add(ModLoader.QUILT)
        }
        val summary = repository.stringOrNull("description").orEmpty()
        val description = if (summary.length <= MAX_DESCRIPTION) summary else summary.take(MAX_DESCRIPTION - 1) + "…"
        return ModInfoItem(
            Classify.MOD,
            Platform.GITHUB,
            fullName,
            fullName,
            owner?.stringOrNull("login")?.let { arrayOf(it) },
            name,
            description,
            repository.longOrNull("stargazers_count") ?: 0L,
            parseDate(repository.stringOrNull("updated_at")),
            owner?.stringOrNull("avatar_url"),
            categories,
            loaders,
        )
    }

    private inline fun <T> apiCall(block: () -> T): T = try {
        block()
    } catch (error: GitHubApiClient.ApiException) {
        throw PlatformNotSupportedException(error.message ?: "GitHub request failed.")
    }

    private fun unsupported(kind: String): Nothing =
        throw PlatformNotSupportedException("GitHub currently supports browsing Minecraft mods only, not $kind.")

    private fun parseDate(value: String?): Date =
        value?.let { runCatching { Date.from(Instant.parse(it)) }.getOrNull() } ?: Date(0L)

    private companion object {
        const val PAGE_SIZE = 20
        const val MAX_SEARCH_RESULTS = 1000
        const val MAX_DESCRIPTION = 280
        val MC_VERSION = Regex("(?<![0-9])1\\.[0-9]{1,2}(?:\\.[0-9]{1,2})?(?![0-9])")
    }
}

private fun JsonObject.stringOrNull(name: String): String? =
    get(name)?.takeUnless(JsonElement::isJsonNull)?.asString

private fun JsonObject.longOrNull(name: String): Long? =
    runCatching { get(name)?.takeUnless(JsonElement::isJsonNull)?.asLong }.getOrNull()

private fun JsonObject.intOrNull(name: String): Int? =
    runCatching { get(name)?.takeUnless(JsonElement::isJsonNull)?.asInt }.getOrNull()

private fun JsonObject.booleanOrNull(name: String): Boolean? =
    runCatching { get(name)?.takeUnless(JsonElement::isJsonNull)?.asBoolean }.getOrNull()

private fun JsonObject.arrayOrNull(name: String): JsonArray? =
    get(name)?.takeIf { it.isJsonArray }?.asJsonArray

private fun JsonObject.objectOrNull(name: String): JsonObject? =
    get(name)?.takeIf { it.isJsonObject }?.asJsonObject

private fun JsonElement.stringOrNull(): String? =
    takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString

private fun JsonElement.objectOrNull(): JsonObject? =
    takeIf { it.isJsonObject }?.asJsonObject
