#!/usr/bin/env python3
"""Guard Java 25 selection and ensure it coexists with the separate Rust engine path."""
from pathlib import Path

root = Path(__file__).resolve().parents[1]
java = root / "TurtleLauncher/src/main/java"
launcher = (java / "net/endiq/launcher/LauncherActivity.java").read_text()
launch_game = (java / "com/endiq/turtlelauncher/launch/LaunchGame.kt").read_text()
launch_args = (java / "com/endiq/turtlelauncher/launch/LaunchArgs.kt").read_text()
jre_installer = (java / "com/endiq/turtlelauncher/launch/TurtleJREAutoInstaller.kt").read_text()
version = (java / "com/endiq/turtlelauncher/feature/version/Version.kt").read_text()
manifest = (root / "TurtleLauncher/src/main/AndroidManifest.xml").read_text()

# JVM launches still require Java 25 for Minecraft 26.1+, while Rust runtime profiles
# branch before the ordinary JVM preparation path.
assert "startOnDeviceEngine(version);" in launcher
assert 'isMinecraftVersionAtLeast(cleaned, 26, 1, 0)' in launch_args
assert "return 25" in launch_args
assert "fun isRuntimeCompatible(requiredJava: Int, installedJava: Int)" in launch_args
assert "LaunchArgs.isRuntimeCompatible(targetJavaVersion, selectedJava)" in launch_game
assert "TurtleJREAutoInstaller.ensureJavaInstalled(activity, targetJavaVersion)" in launch_game
assert 'InternalJre(25, "Internal-25"' in jre_installer
assert '"components/jre-25"' in jre_installer
assert 'configured.equals("rust", ignoreCase = true)' in version
assert "StarlingUtils.isStarlingVersion(version)" in launch_game
assert 'android:name="dev.horizon.android.HorizonActivity"' in manifest

# This project ships the upstream engine binaries/assets; it does not compile a forked
# Rust engine from an unrelated submodule during the Android build.
gradle = (root / "TurtleLauncher/build.gradle.kts").read_text()
workflow = (root / ".github/workflows/build.yml").read_text()
for forbidden in ("rustEngineDir", "buildRustEngine", "third_party/rust-engine", "aarch64-linux-android"):
    assert forbidden not in gradle + workflow, f"unexpected Rust source-build input: {forbidden}"
print("Minecraft 26.x checks passed: JVM 25 enforcement and bundled Rust-host routing coexist")
