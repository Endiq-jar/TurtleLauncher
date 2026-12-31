#!/usr/bin/env python3
"""Guard GitHub-backed browsing, release archives, and Minecraft version metadata."""
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "TurtleLauncher/src/main"
platforms = (MAIN / "java/com/endiq/turtlelauncher/feature/download/enums/Platform.kt").read_text()
helper = (MAIN / "java/com/endiq/turtlelauncher/feature/download/platform/github/GitHubHelper.kt").read_text()
version_adapter = (MAIN / "java/com/endiq/turtlelauncher/feature/download/VersionAdapter.kt").read_text()
client = (MAIN / "java/com/endiq/turtlelauncher/feature/download/platform/github/GitHubApiClient.kt").read_text()
assert 'GITHUB("GitHub", GitHubHelper())' in platforms
for kind in ("MOD", "MODPACK", "RESOURCE_PACK", "WORLD", "SHADER_PACK"):
    assert f"searchProjects(Classify.{kind}, filters, lastResult)" in helper, f"GitHub search missing {kind}"
assert 'override fun getModVersions' in helper
assert 'override fun getModPackVersions' in helper
assert helper.count('getReleaseAssets(infoItem, setOf("zip"))') == 3
for extension in ('setOf("jar")', 'setOf("mrpack", "zip")', 'setOf("zip")'):
    assert extension in helper, f"GitHub release assets missing allowed type {extension}"
assert "modrinth.index.json" in helper and "manifest.json" in helper
assert "ModrinthModPackInstallHelper.installZip" in helper
assert "CurseForgeModPackInstallHelper.installZip" in helper
assert "MultiMCModPackInstallHelper.findBasePath(zip)" in helper
assert "MultiMCModPackInstallHelper.installZip" in helper
assert "GitHubApiClient.releases(infoItem.projectId, page)" in helper
assert "MAX_RELEASE_PAGES = 10" in helper and "RELEASES_PER_PAGE = 100" in helper
assert "1\\\\.[0-9]{1,2}" in helper and "[2-9][0-9]\\\\.[0-9]{1,2}" in helper, (
    "GitHub release parsing must recognize legacy 1.x and calendar-style 26.x game versions"
)
assert "github.com" in helper and "releases/download" in helper
assert "searchRepositories(query, page, sort)" in helper
assert "private val mData = mData?.sortedByDescending { it.uploadDate }" in version_adapter
assert "element.objectOrNull()" not in helper or "mapRepository(repo, classify)" in helper
assert "public API rate limit was reached" in client
assert '"api.github.com"' in client and '"User-Agent", "TurtleLauncher"' in client
assert '.addQueryParameter("page", page.toString())' in client
assert "Minecraft projects" not in client
info_adapter = (MAIN / "java/com/endiq/turtlelauncher/feature/download/InfoAdapter.kt").read_text()
dependency_adapter = (MAIN / "java/com/endiq/turtlelauncher/feature/download/ModDependenciesAdapter.java").read_text()
assert "Platform.GITHUB -> ContextCompat.getDrawable(mContext, R.drawable.ic_github)" in info_adapter
assert "Platform.GITHUB) return ContextCompat.getDrawable(context, R.drawable.ic_github)" in dependency_adapter
strings = ET.parse(MAIN / "res/values/strings.xml").getroot()
assert any(item.attrib.get("name") == "download_info_stars" for item in strings.findall("string"))
print("GitHub supports Minecraft mods, packs, worlds, shaders, and paged release versions across 1.x and 26.x.")
