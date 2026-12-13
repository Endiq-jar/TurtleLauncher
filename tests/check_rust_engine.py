#!/usr/bin/env python3
"""Static regression checks for TurtleLauncher's native Minecraft 26.3 route."""
from pathlib import Path

root = Path(__file__).resolve().parents[1]
submodules = (root / ".gitmodules").read_text()
assert "path = third_party/rust-engine" in submodules
assert "https://github.com/MocLG/horizon-android.git" in submodules  # upstream source URL

launcher = (root / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher/launch/TurtleRustEngineLauncher.kt").read_text()
assert 'private const val NATIVE_VERSION = "26.3"' in launcher
# These activity/library names are fixed by the upstream JNI ABI, not app-facing naming.
assert 'private const val NATIVE_ACTIVITY = "com.lukagejak.horizon.HorizonActivity"' in launcher
assert '"libhorizon.so"' in launcher
assert "Process.is64Bit()" in launcher
assert '"arm64-v8a"' in launcher
assert "MIN_VULKAN_VERSION" in launcher
assert "return false" in launcher, "unsupported devices must retain the JVM fallback"

activity = (root / "TurtleLauncher/src/main/AndroidManifest.xml").read_text()
assert 'android:name="com.lukagejak.horizon.HorizonActivity"' in activity
assert 'android:name="android.app.lib_name"' in activity
assert 'android:value="horizon"' in activity
assert 'android:name="com.lukagejak.horizon.ApkProvider"' in activity
assert 'android:name="android.hardware.vulkan.version"' in activity

launcher_activity = (root / "TurtleLauncher/src/main/java/net/endiq/launcher/LauncherActivity.java").read_text()
assert "TurtleRustEngineLauncher.launchIfSelected(" in launcher_activity
assert "version.getVersionConfig().getJavaDir()" in launcher_activity

gradle = (root / "TurtleLauncher/build.gradle.kts").read_text()
assert 'third_party/rust-engine' in gradle
assert 'android/app/src/main/java' in gradle
assert 'android/build/stage' in gradle
assert 'mergeReleaseAssets' in gradle and 'mergeReleaseJniLibFolders' in gradle
assert 'tools/build_rust_engine.sh' in gradle
assert "buildRustEngine" in gradle

build = (root / "tools/build_rust_engine.sh").read_text()
assert 'android/build.sh' in build
assert 'libhorizon.so' in build and 'horizon.zip' in build  # upstream file contract
assert 'RUST_ENGINE_PROFILE' in build and 'RUST_ENGINE_JOBS' in build
assert 'build-rust-engine-stage' in build and 'echo "== The APK"' in build

apk_check = (root / "tests/check_apk.py").read_text()
for engine_payload in ("lib/arm64-v8a/libhorizon.so", "lib/arm64-v8a/libhorizonjava.so", "assets/horizon.zip", "assets/jre-25.zip"):
    assert engine_payload in apk_check, f"release APK check does not verify {engine_payload}"

workflow = (root / ".github/workflows/build.yml").read_text()
assert "submodules: recursive" in workflow
assert "aarch64-linux-android" in workflow
assert "ndk;27.2.12479018" in workflow
assert "buildRustEngine" in workflow

print("Native 26.3 Rust engine integration checks passed: guarded arm64/Vulkan routing and JVM fallback")
