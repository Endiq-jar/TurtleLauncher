#!/usr/bin/env python3
"""Static regression checks for the in-launcher Sentrix renderer integration."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

cmake = (ROOT / "TurtleLauncher/src/main/native/CMakeLists.txt").read_text()
gradle = (ROOT / "TurtleLauncher/build.gradle.kts").read_text()
renderers = (ROOT / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher/renderer/Renderers.kt").read_text()
catalog = (ROOT / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher/renderer/RendererCatalog.kt").read_text()
sentrix = (ROOT / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher/renderer/renderers/SentrixRenderer.kt").read_text()
updates = (ROOT / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher/feature/pluginupdate/PluginUpdateManager.kt").read_text()

assert '"sentrix", "sentrix_legacy"' in gradle
assert "add_library(sentrix SHARED" in cmake
assert "add_library(sentrix_legacy SHARED" in cmake
assert "SentrixRenderer," in renderers
assert "SentrixRenderer.ID to Entry(" in catalog
assert '"LIBGL_EGL" to "libsentrix.so"' in sentrix
assert '"SENTRIX_LEGACY" to "auto"' in sentrix
assert 'override fun getRendererLibrary(): String = "libsentrix.so"' in sentrix
assert 'override fun getRendererEGL(): String = "libsentrix.so"' in sentrix
assert 'override fun getNativeRendererId(): String = "opengles3"' in sentrix
assert "minMinecraftVersion = \"1.17\"" in catalog
assert "AstraForge-Gaming-Studio/Sentrix-Render tag V1.0.0" in (
    ROOT / "TurtleLauncher/src/main/native/sentrix/UPSTREAM.md"
).read_text()
assert (ROOT / "TurtleLauncher/src/main/native/sentrix/LICENSE").is_file()
assert (ROOT / "TurtleLauncher/src/main/native/sentrix/third_party/gl4es/LICENSE").is_file()
assert "GITHUB_API_SENTRIX" not in updates, "Sentrix must be bundled, not offered as a required companion APK"

print("Sentrix embedded-renderer static checks passed")
