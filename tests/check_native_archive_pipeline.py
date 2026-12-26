#!/usr/bin/env python3
"""Guard JNA AAR resolution, required downloads, and extraction ordering regressions."""
from pathlib import Path

root = Path(__file__).resolve().parents[1]
java = root / "TurtleLauncher/src/main/java/net/endiq/launcher/tasks"
downloader = (java / "MinecraftDownloader.java").read_text()
extractor = (java / "NativesExtractor.java").read_text()
resolver = (java / "NativeArchiveResolver.kt").read_text()

assert "NativeArchiveResolver.resolve(" in downloader
assert "scheduleDownload(targetPath, DownloadMirror.DOWNLOAD_CLASS_LIBRARIES," in downloader
assert "nativeArchive.getUrl(), null, 0, false" in downloader, "published JNA AAR downloads must remain required"
assert 'contains("-mojang")' in downloader and "Using bundled Android JNA native" in downloader, \
    "Mojang's JNA JAR has no published companion AAR; use the bundled ABI-specific libjnidispatch.so"
assert "UUID.randomUUID()" in downloader and "StandardCopyOption.ATOMIC_MOVE" in downloader
assert "NativesExtractor.isValidAarForDevice(temporary)" in downloader
assert "int attempts = Tools.isValidString(mTargetSha1) ? 1 : 3;" in downloader
assert "skipIfFailed = false;" in downloader, "the JNA JAR itself is a required library too"
assert "isValidAarForDevice(source)" in extractor
assert "Expected an Android AAR native archive" in extractor
assert "Files.move(temporary.toPath(), entryDestination.toPath()" in extractor
assert "awaitTermination(30, TimeUnit.SECONDS)" in downloader
assert 'URI(uri.scheme, uri.userInfo, uri.host, uri.port' in resolver
assert '"https://libraries.minecraft.net/"' in resolver
assert "MAVEN_CENTRAL_REPO1" not in downloader
print("JNA native archive pipeline checks passed")
