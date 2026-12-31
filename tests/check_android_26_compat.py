#!/usr/bin/env python3
"""Regression guards for Minecraft 26.3+/26.4+ LWJGL and OSHI on Android."""
from pathlib import Path
import zipfile

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "TurtleLauncher/src/main/java"

launch = (JAVA / "com/endiq/turtlelauncher/launch/LaunchArgs.kt").read_text()
tools = (JAVA / "net/endiq/launcher/Tools.java").read_text()
extractor = (JAVA / "net/endiq/launcher/tasks/NativesExtractor.java").read_text()
architecture = (JAVA / "net/endiq/launcher/Architecture.java").read_text()
jre_utils = (JAVA / "net/endiq/launcher/utils/JREUtils.java").read_text()

# 26.3+ uses LWJGL 3.4.x from version metadata, but Android must use the
# supported system allocator: desktop natives-linux contains jemalloc and is
# intentionally filtered rather than copied into an Android ARM64 APK.
assert 'argsList.add("-Dorg.lwjgl.system.allocator=system")' in launch
assert 'argsList.removeAll { it.startsWith("-Dorg.lwjgl.system.allocator=") }' in launch
assert "val useOfficialLwjgl = Tools.resolveLwjglMode(versionInfo) == Tools.LwjglMode.NEW_SDL" in launch
assert 'libName.contains(":natives-")' in tools
assert 'if (isLwjglNativesCoordinate(libName)) return false;' in tools

# Minecraft 26.4.1's NativeLibrariesBootstrap calls LWJGL's system loader
# before SDL initialization. Match MojoLauncher's explicit Android native search
# path so liblwjgl.so is found in the APK instead of probing desktop JAR natives.
# Extracted resources remain isolated by MC version, LWJGL version and process ABI.
assert '"-Dorg.lwjgl.librarypath=${PathManager.DIR_NATIVE_LIB}"' in launch, (
    "26.4.1 must search the Android APK native directory for liblwjgl.so"
)
assert 'argsList.add("-Dos.arch=$guestArchitecture")' in launch
assert '"natives/$versionFolder/lwjgl/$lwjglModuleVersion/$androidAbi"' in launch
assert 'it.startsWith("-Dorg.lwjgl.system.SharedLibraryExtractPath=")' in launch
assert "lwjglExtractDir.mkdirs()" in launch
assert '"${versionSpecificNativesDir.absolutePath}:${PathManager.DIR_NATIVE_LIB}"' in launch

# The launcher process ABI (not the device's highest possible ABI) governs
# version-specific native extraction and the guest JVM's os.arch.
assert "Process.is64Bit()" in architecture
assert "Build.SUPPORTED_64_BIT_ABIS" in architecture
assert "Build.SUPPORTED_32_BIT_ABIS" in architecture
assert "Architecture.getProcessArchitecture()" in extractor
assert '"-Dos.arch=" + Architecture.archAsString(Architecture.getProcessArchitecture())' in jre_utils
assert 'purgeArg(userArgs, "-Dos.arch")' in jre_utils

# OSHI 7.7.2 in 26.4.1 includes both oshi-common's procfs provider and the
# incompatible FFM provider. Omit only FFM on Android; retain the common jar.
assert 'libName.startsWith("com.github.oshi:oshi-core-ffm:")' in tools
assert "Using OSHI native-free provider on Android" in tools
assert "com.github.oshi:oshi-common" not in tools, "do not filter out the native-free provider"
assert 'argsList.add("--add-exports")' not in launch, "the classpath main class is not a JPMS module"
assert 'java.base/sun.security.action' not in launch, "drop the invalid Java 25 export"

# The published Android AAR is the only LWJGL native source here. Verify the
# current ARM64 bundle has Android core/STB binaries and no desktop jemalloc.
aar = ROOT / "TurtleLauncher/libs/lwjgl3-natives-release.aar"
with zipfile.ZipFile(aar) as archive:
    names = set(archive.namelist())
assert "jni/arm64-v8a/liblwjgl.so" in names
assert "jni/arm64-v8a/liblwjgl_stb.so" in names
assert not any("jemalloc" in name.lower() for name in names)

print("Android 26.3+/26.4+ compatibility guards passed: jemalloc allocator, OSHI provider, paths, ABI, and JVM flags")
