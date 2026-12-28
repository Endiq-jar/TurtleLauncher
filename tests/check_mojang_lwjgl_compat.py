#!/usr/bin/env python3
"""Guard the 26.3/26.4 Mojang LWJGL-to-Android artifact substitution path."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
compat = (ROOT / "TurtleLauncher/src/main/java/net/endiq/launcher/tasks/MojangLwjglCompat.kt").read_text()
tools = (ROOT / "TurtleLauncher/src/main/java/net/endiq/launcher/Tools.java").read_text()
launch = (ROOT / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher/launch/LaunchArgs.kt").read_text()
downloader = (ROOT / "TurtleLauncher/src/main/java/net/endiq/launcher/tasks/MinecraftDownloader.java").read_text()
logger_view = (ROOT / "TurtleLauncher/src/main/java/com/endiq/LoggerView.java").read_text()

assert 'version != "3.4.3-mojang"' in compat
assert 'version.startsWith("3.4.3-mojang-")' in compat
assert 'parts.size != 3' in compat, "desktop classifiers must not be remapped as Java modules"
assert "MojangLwjglCompat.apply(libItem)" in tools
assert "getLwjglCompatMode" not in tools
assert "return versionUsesLwjglSdl(info) ? LwjglMode.NEW_SDL : LwjglMode.LEGACY;" in tools
assert "getAnimationSpeed" not in logger_view and "LOG_PANEL_ANIMATION_MS" in logger_view
assert "fun apply(library: DependentLibrary)" in compat
assert "artifact.sha1 = replacement.sha1" in compat
assert "artifact.size = replacement.size" in compat
assert "artifact.url = replacement.url" in compat
assert '"lwjgl-sdl" to Artifact' in compat
assert '"lwjgl-freetype" to Artifact' in compat
assert '"lwjgl-vulkan" to Artifact' in compat
assert "contains(\":natives-\")" in downloader
assert "Tools.getLwjglAbiOverrideClasspath(versionInfo)" in launch
assert "MojoLauncher/unilwjgl3-builder/releases/tag/v3.4.3-r6" in compat
print("Minecraft 26.3/26.4 Android LWJGL substitution checks passed")
