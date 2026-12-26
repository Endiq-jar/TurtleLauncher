#!/usr/bin/env python3
"""Guard the public GitHub mod browser, release JAR flow, and source-picker wiring."""
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "TurtleLauncher/src/main"

platforms = (MAIN / "java/com/endiq/turtlelauncher/feature/download/enums/Platform.kt").read_text()
helper = (MAIN / "java/com/endiq/turtlelauncher/feature/download/platform/github/GitHubHelper.kt").read_text()
client = (MAIN / "java/com/endiq/turtlelauncher/feature/download/platform/github/GitHubApiClient.kt").read_text()
assert 'GITHUB("GitHub", GitHubHelper())' in platforms
assert "searchRepositories(query, page, sort)" in helper
assert "element.objectOrNull()?.let(::mapRepository)" in helper
assert "does not have a matching topic" in helper
assert "GitHubApiClient.releases(infoItem.projectId)" in helper
assert 'endsWith(".jar", ignoreCase = true)' in helper
assert 'InstallHelper.downloadFile(version, targetPath, progressKey)' in helper
assert "public API rate limit was reached" in client
assert '"api.github.com"' in client and '"User-Agent", "TurtleLauncher"' in client
assert "currently supports browsing Minecraft mods only" in helper

info_adapter = (MAIN / "java/com/endiq/turtlelauncher/feature/download/InfoAdapter.kt").read_text()
dependency_adapter = (MAIN / "java/com/endiq/turtlelauncher/feature/download/ModDependenciesAdapter.java").read_text()
assert "Platform.GITHUB -> ContextCompat.getDrawable(mContext, R.drawable.ic_github)" in info_adapter
assert "Platform.GITHUB) return ContextCompat.getDrawable(context, R.drawable.ic_github)" in dependency_adapter
strings = ET.parse(MAIN / "res/values/strings.xml").getroot()
assert any(item.attrib.get("name") == "download_info_stars" for item in strings.findall("string"))
print("GitHub is available as a third mod source with public release-JAR installs and clear platform limits.")
