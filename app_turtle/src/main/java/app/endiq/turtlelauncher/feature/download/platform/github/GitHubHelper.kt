package app.endiq.turtlelauncher.feature.download.platform.github

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import app.endiq.turtlelauncher.context.ContextExecutor
import app.endiq.turtlelauncher.feature.download.Filters
import app.endiq.turtlelauncher.feature.download.enums.Category
import app.endiq.turtlelauncher.feature.download.enums.Classify
import app.endiq.turtlelauncher.feature.download.enums.ModLoader
import app.endiq.turtlelauncher.feature.download.enums.Platform
import app.endiq.turtlelauncher.feature.download.enums.VersionType
import app.endiq.turtlelauncher.feature.download.install.InstallHelper
import app.endiq.turtlelauncher.feature.download.item.InfoItem
import app.endiq.turtlelauncher.feature.download.item.ModInfoItem
import app.endiq.turtlelauncher.feature.download.item.ModLoaderWrapper
import app.endiq.turtlelauncher.feature.download.item.ScreenshotItem
import app.endiq.turtlelauncher.feature.download.item.SearchResult
import app.endiq.turtlelauncher.feature.download.item.VersionItem
import app.endiq.turtlelauncher.feature.download.platform.AbstractPlatformHelper
import app.endiq.turtlelauncher.feature.download.platform.PlatformNotSupportedException
import app.endiq.turtlelauncher.feature.download.platform.curseforge.CurseForgeModPackInstallHelper
import app.endiq.turtlelauncher.feature.download.platform.modrinth.ModrinthModPackInstallHelper
import app.endiq.turtlelauncher.feature.download.platform.multimc.MultiMCModPackInstallHelper
import app.endiq.turtlelauncher.modloaders.modpacks.api.ApiHandler
import java.io.File
import java.net.URI
import java.time.Instant
import java.util.Date
import java.util.Locale
import java.util.zip.ZipFile

/** Public GitHub repositories and release assets as a no-key source for every Java downloads tab. */
class GitHubHelper : AbstractPlatformHelper(ApiHandler("https://api.github.com")) {
    override fun copy(): AbstractPlatformHelper = GitHubHelper()

    override fun getWebUrl(infoItem: InfoItem): String = "https://github.com/${infoItem.projectId}"

    override fun getScreenshots(projectId: String): List<ScreenshotItem> = emptyList()

    override fun searchMod(filters: Filters, lastResult: SearchResult): SearchResult =
        searchProjects(Classify.MOD, filters, lastResult)

    override fun searchModPack(filters: Filters, lastResult: SearchResult): SearchResult =
        searchProjects(Classify.MODPACK, filters, lastResult)

    override fun searchResourcePack(filters: Filters, lastResult: SearchResult): SearchResult =
        searchProjects(Classify.RESOURCE_PACK, filters, lastResult)

    override fun searchWorld(filters: Filters, lastResult: SearchResult): SearchResult =
        searchProjects(Classify.WORLD, filters, lastResult)

    override fun searchShaderPack(filters: Filters, lastResult: SearchResult): SearchResult =
        searchProjects(Classify.SHADER_PACK, filters, lastResult)

    private fun searchProjects(classify: Classify, filters: Filters, lastResult: SearchResult): SearchResult {
        val category = filters.category
        if (category != Category.ALL && category.classify != classify) {
            throw PlatformNotSupportedException("Choose a ${classify.label()} category to filter GitHub projects.")
        }

        val query = buildList {
            add("minecraft")
            add(classify.searchTerms())
            filters.name.trim().takeIf { it.isNotEmpty() }?.let { add(it) }
            category.takeIf { it != Category.ALL }?.let { selected ->
                selected.modrinthName?.takeIf { it.isNotBlank() }?.let { add("topic:$it") }
                    ?: selected.searchTerm()?.let(::add)
            }
            filters.modloader?.takeIf { classify == Classify.MOD && it != ModLoader.ALL }
                ?.modrinthName?.takeIf { it.isNotBlank() }?.let(::add)
            filters.mcVersion?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
        }.joinToString(" ")

        val sort = when (filters.sort) {
            app.endiq.turtlelauncher.feature.download.enums.Sort.DOWNLOADS,
            app.endiq.turtlelauncher.feature.download.enums.Sort.POPULARITY -> "stars"
            app.endiq.turtlelauncher.feature.download.enums.Sort.UPDATED,
            app.endiq.turtlelauncher.feature.download.enums.Sort.NEWEST -> "updated"
            app.endiq.turtlelauncher.feature.download.enums.Sort.RELEVANT -> null
        }
        val page = lastResult.previousCount / PAGE_SIZE + 1
        val response = apiCall { GitHubApiClient.searchRepositories(query, page, sort) }
            .takeIf { it.isJsonObject }?.asJsonObject
            ?: throw PlatformNotSupportedException("GitHub returned an unexpected repository search response.")
        val entries = response.arrayOrNull("items")
        val mapped = entries?.mapNotNull { it.objectOrNull()?.let { repo -> mapRepository(repo, classify) } }.orEmpty()
        val total = response.intOrNull("total_count") ?: 0
        val newCount = lastResult.previousCount + mapped.size
        return lastResult.apply {
            infoItems.addAll(mapped)
            previousCount = newCount
            totalResultCount = total
            isLastPage = mapped.size < PAGE_SIZE || newCount >= total || newCount >= MAX_SEARCH_RESULTS
        }
    }

    override fun getModVersions(infoItem: InfoItem, force: Boolean): List<VersionItem> =
        getReleaseAssets(infoItem, setOf("jar"))

    override fun getModPackVersions(infoItem: InfoItem, force: Boolean): List<VersionItem> =
        getReleaseAssets(infoItem, setOf("mrpack", "zip"))

    override fun getResourcePackVersions(infoItem: InfoItem, force: Boolean): List<VersionItem> =
        getReleaseAssets(infoItem, setOf("zip"))

    override fun getWorldVersions(infoItem: InfoItem, force: Boolean): List<VersionItem> =
        getReleaseAssets(infoItem, setOf("zip"))

    override fun getShaderPackVersions(infoItem: InfoItem, force: Boolean): List<VersionItem> =
        getReleaseAssets(infoItem, setOf("zip"))

    /** Follow GitHub's 100-release page size so projects with long histories don't lose older builds. */
    private fun getReleaseAssets(infoItem: InfoItem, extensions: Set<String>): List<VersionItem> {
        val versions = mutableListOf<VersionItem>()
        for (page in 1..MAX_RELEASE_PAGES) {
            val response = apiCall { GitHubApiClient.releases(infoItem.projectId, page) }
            if (!response.isJsonArray) break
            val releases = response.asJsonArray
            releases.forEach releaseLoop@ { element ->
                val release = element.objectOrNull() ?: return@releaseLoop
                if (release.booleanOrNull("draft") == true) return@releaseLoop
                val tag = release.stringOrNull("tag_name").orEmpty()
                val name = release.stringOrNull("name")?.takeIf { it.isNotBlank() } ?: tag
                val date = parseDate(release.stringOrNull("published_at") ?: release.stringOrNull("created_at"))
                val versionType = if (release.booleanOrNull("prerelease") == true) VersionType.ALPHA else VersionType.RELEASE
                val assets = release.arrayOrNull("assets") ?: return@releaseLoop
                assets.forEach assetLoop@ { assetElement ->
                    val asset = assetElement.objectOrNull() ?: return@assetLoop
                    val fileName = asset.stringOrNull("name") ?: return@assetLoop
                    val extension = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    if (extension !in extensions) return@assetLoop
                    val downloadUrl = asset.stringOrNull("browser_download_url") ?: return@assetLoop
                    if (!isGitHubReleaseAsset(downloadUrl)) return@assetLoop
                    val gameVersions = MC_VERSION.findAll("$name $tag $fileName")
                        .map { it.value }
                        .distinct()
                        .toList()
                    versions += VersionItem(
                        infoItem.projectId,
                        listOf(name, fileName).filter { it.isNotBlank() }.distinct().joinToString(" · "),
                        asset.longOrNull("download_count") ?: 0L,
                        date,
                        gameVersions,
                        versionType,
                        fileName,
                        null,
                        downloadUrl,
                    )
                }
            }
            if (releases.size() < RELEASES_PER_PAGE) break
        }
        return versions.distinctBy { it.fileUrl }
    }

    override fun installMod(infoItem: InfoItem, version: VersionItem, targetPath: File, progressKey: String) {
        InstallHelper.downloadFile(version, targetPath, progressKey)
    }

    override fun installModPack(version: VersionItem, customName: String): ModLoaderWrapper? {
        return InstallHelper.installModPack(version, customName) { packFile, targetPath ->
            installZipModpack(packFile, targetPath)
        }
    }

    private fun installZipModpack(packFile: File, targetPath: File): ModLoaderWrapper? = ZipFile(packFile).use { zip ->
        when {
            zip.getEntry("modrinth.index.json") != null -> ModrinthModPackInstallHelper.installZip(packFile, targetPath)
            zip.getEntry("manifest.json") != null ->
                CurseForgeModPackInstallHelper.installZip(ContextExecutor.getActivity(), packFile, targetPath)
            MultiMCModPackInstallHelper.findBasePath(zip) != null ->
                MultiMCModPackInstallHelper.installZip(packFile, targetPath)
            else -> throw PlatformNotSupportedException(
                "This GitHub .zip is not a supported modpack; it needs a Modrinth, CurseForge, or MultiMC manifest."
            )
        }
    }

    override fun installResourcePack(infoItem: InfoItem, version: VersionItem, targetPath: File, progressKey: String) {
        InstallHelper.downloadFile(version, targetPath, progressKey)
    }

    override fun installWorld(infoItem: InfoItem, version: VersionItem, targetPath: File, progressKey: String) {
        InstallHelper.downloadFile(version, targetPath, progressKey)
    }

    override fun installShaderPack(infoItem: InfoItem, version: VersionItem, targetPath: File, progressKey: String) {
        InstallHelper.downloadFile(version, targetPath, progressKey)
    }

    private fun mapRepository(repository: JsonObject, classify: Classify): InfoItem? {
        val name = repository.stringOrNull("name") ?: return null
        val fullName = repository.stringOrNull("full_name") ?: return null
        val owner = repository.objectOrNull("owner")
        val topics = repository.arrayOrNull("topics")?.mapNotNull { it.stringOrNull() }?.toSet().orEmpty()
        val categories = Category.entries.filter { category ->
            category.classify == classify && category.githubTopics().any(topics::contains)
        }
        val summary = repository.stringOrNull("description").orEmpty()
        val description = if (summary.length <= MAX_DESCRIPTION) summary else summary.take(MAX_DESCRIPTION - 1) + "…"
        val icon = owner?.stringOrNull("avatar_url")?.takeIf(::isGitHubImage)
        val author = owner?.stringOrNull("login")?.let { arrayOf(it) }
        val downloads = repository.longOrNull("stargazers_count") ?: 0L
        val updated = parseDate(repository.stringOrNull("updated_at"))

        return if (classify == Classify.MOD) {
            val loaders = buildList {
                if ("fabric" in topics) add(ModLoader.FABRIC)
                if ("forge" in topics) add(ModLoader.FORGE)
                if ("neoforge" in topics) add(ModLoader.NEOFORGE)
                if ("quilt" in topics) add(ModLoader.QUILT)
            }
            ModInfoItem(
                classify, Platform.GITHUB, fullName, fullName, author, name, description,
                downloads, updated, icon, categories, loaders
            )
        } else {
            InfoItem(
                classify, Platform.GITHUB, fullName, fullName, author, name, description,
                downloads, updated, icon, categories
            )
        }
    }

    private fun Classify.searchTerms(): String = when (this) {
        Classify.MOD -> "mod"
        Classify.MODPACK -> "modpack"
        Classify.RESOURCE_PACK -> "(resourcepack OR resource-pack OR resource)"
        Classify.WORLD -> "(world OR map)"
        Classify.SHADER_PACK -> "(shader OR shaderpack OR shader-pack)"
        Classify.ALL -> throw IllegalArgumentException("Cannot search GitHub with Classify.ALL")
    }

    private fun Category.searchTerm(): String? = when (this) {
        Category.ALL -> null
        else -> name.substringAfter('_').lowercase(Locale.ROOT).replace('_', ' ').takeIf { it.isNotBlank() }
    }

    private fun Category.githubTopics(): Set<String> = buildSet {
        modrinthName?.takeIf { it.isNotBlank() }?.let(::add)
        name.substringAfter('_').lowercase(Locale.ROOT).replace('_', '-').takeIf { it.isNotBlank() }?.let(::add)
    }

    private fun Classify.label(): String = when (this) {
        Classify.MOD -> "mod"
        Classify.MODPACK -> "modpack"
        Classify.RESOURCE_PACK -> "resource pack"
        Classify.WORLD -> "world"
        Classify.SHADER_PACK -> "shader pack"
        Classify.ALL -> "Minecraft"
    }

    private fun isGitHubReleaseAsset(url: String): Boolean = runCatching {
        val parsed = URI(url)
        parsed.scheme == "https" && parsed.host == "github.com" && "/releases/download/" in parsed.path
    }.getOrDefault(false)

    private fun isGitHubImage(url: String): Boolean = runCatching {
        val parsed = URI(url)
        parsed.scheme == "https" && parsed.host in setOf("avatars.githubusercontent.com", "github.com")
    }.getOrDefault(false)

    private inline fun <T> apiCall(block: () -> T): T = try {
        block()
    } catch (error: GitHubApiClient.ApiException) {
        throw PlatformNotSupportedException(error.message ?: "GitHub request failed.")
    }

    private fun parseDate(value: String?): Date =
        value?.let { runCatching { Date.from(Instant.parse(it)) }.getOrNull() } ?: Date(0L)

    private companion object {
        const val PAGE_SIZE = 20
        const val MAX_SEARCH_RESULTS = 1000
        const val RELEASES_PER_PAGE = 100
        const val MAX_RELEASE_PAGES = 10
        const val MAX_DESCRIPTION = 280
        // Keep legacy 1.x releases and include Minecraft's newer calendar-style 26.x version IDs.
        val MC_VERSION = Regex("(?<![0-9])(?:1\\.[0-9]{1,2}(?:\\.[0-9]{1,2})?|[2-9][0-9]\\.[0-9]{1,2}(?:\\.[0-9]{1,2})?)(?![0-9])")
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
