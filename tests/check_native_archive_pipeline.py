#!/usr/bin/env python3
"""Guard JNA AAR resolution, required downloads, and extraction ordering regressions."""
from pathlib import Path

root = Path(__file__).resolve().parents[1]
java = root / "TurtleLauncher/src/main/java/net/endiq/launcher/tasks"
downloader = (java / "MinecraftDownloader.java").read_text()
extractor = (java / "NativesExtractor.java").read_text()
resolver = (java / "NativeArchiveResolver.kt").read_text()
tools = (root / "TurtleLauncher/src/main/java/net/endiq/launcher/Tools.java").read_text()

assert 'libItem.name = "net.java.dev.jna:jna:5.17.0"' in tools
assert 'artifact.path = "net/java/dev/jna/jna/5.17.0/jna-5.17.0.jar"' in tools
assert 'artifact.sha1 = null' in tools and 'artifact.size = 0' in tools
assert "5.13 expects JNI 6.1.6" in tools and "native is 7.0.4" in tools
assert "NativeArchiveResolver.resolve(" in downloader
assert "scheduleDownload(targetPath, DownloadMirror.DOWNLOAD_CLASS_LIBRARIES," in downloader
assert "nativeArchive.getUrl(), null, 0, false" in downloader, "published JNA AAR downloads must remain required"
assert 'contains("-mojang")' in downloader and "minor >= 17" in downloader
assert "usesBundledJnaNative(dependentLibrary.name)" in downloader
assert "Using bundled Android JNA native" in downloader, \
    "JNA 5.17+/Mojang JARs use the bundled ABI-specific libjnidispatch.so instead of a missing AAR"
assert "UUID.randomUUID()" in downloader and "StandardCopyOption.ATOMIC_MOVE" in downloader
assert "NativesExtractor.isValidAarForDevice(temporary)" in downloader
assert "int attempts = Tools.isValidString(mTargetSha1) ? 1 : 3;" in downloader
assert "skipIfFailed = false;" in downloader, "the JNA JAR itself is a required library too"
expected_machines = {"arm64-v8a": 183, "armeabi-v7a": 40, "x86": 3, "x86_64": 62}
for abi, machine in expected_machines.items():
    native = root / f"TurtleLauncher/src/main/jniLibs/{abi}/libjnidispatch.so"
    assert native.is_file(), abi
    data = native.read_bytes()
    assert data[:4] == bytes.fromhex("7f454c46"), f"{abi} native library is not an ELF binary"
    assert int.from_bytes(data[18:20], "little") == machine, f"{abi} has the wrong ELF machine"
    assert bytes.fromhex("372e302e34") in data, f"{abi} JNI version does not match pinned JNA 5.17.0"
assert '"-Djna.boot.library.path=" + DIR_NATIVE_LIB' in (root / "TurtleLauncher/src/main/java/net/endiq/launcher/utils/JREUtils.java").read_text()
assert "isValidAarForDevice(source)" in extractor
assert "Expected an Android AAR native archive" in extractor
assert "Files.move(temporary.toPath(), entryDestination.toPath()" in extractor
assert "awaitTermination(30, TimeUnit.SECONDS)" in downloader
assert 'URI(uri.scheme, uri.userInfo, uri.host, uri.port' in resolver
assert '"https://libraries.minecraft.net/"' in resolver
assert "MAVEN_CENTRAL_REPO1" not in downloader
print("JNA native archive pipeline checks passed")
