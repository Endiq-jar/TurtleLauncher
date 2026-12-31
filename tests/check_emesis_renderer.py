#!/usr/bin/env python3
"""Regression guard for offering Emesis from its official GitHub APK release."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
updates = (
    ROOT / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher/feature/pluginupdate/PluginUpdateManager.kt"
).read_text()
manager = (
    ROOT / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher/ui/fragment/settings/RendererManagerFragment.kt"
).read_text()

assert "https://api.github.com/repos/entitybrian69-bit/Emesis-renderer-/releases/latest" in updates
assert "fetchReleaseAssets(GITHUB_API_EMESIS_RENDERER, PluginKind.RENDERER)" in updates
assert "assetName.contains(\"emesis\", ignoreCase = true)" in manager
assert 'toDownloadCard(it, "Emesis Renderer")' in manager
assert "downloadAndInstall(context, asset)" in manager
assert "asset.isApk" in updates, "Emesis' universal APK must use Android's install confirmation flow"
assert "normalizedName in assetToken" in manager, "installed Emesis cards must be recognized despite spacing differences"

print("Emesis universal renderer APK release is offered through the renderer plugin install flow")
