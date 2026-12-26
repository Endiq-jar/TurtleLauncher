#!/usr/bin/env python3
"""Guard Minecraft library URL construction and surface actionable HTTP failures."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "TurtleLauncher/src/main/java"

downloader = (MAIN / "net/endiq/launcher/tasks/MinecraftDownloader.java").read_text()
download_utils = (MAIN / "net/endiq/launcher/utils/DownloadUtils.java").read_text()
mirror = (MAIN / "net/endiq/launcher/mirrors/DownloadMirror.java").read_text()

assert 'if (!repository.endsWith("/")) repository += "/";' in downloader
assert '"Required dependency download failed: " + mTargetPath.getName() + " from " + mTargetUrl' in downloader
assert "class HttpStatusException extends IOException" in download_utils
assert "getStatusCode() == 404" in download_utils and "A definitive missing artifact" in download_utils
assert "getStatusCode() == 404" in downloader
assert 'new HttpStatusException(response.code(), response.message(), urlInput)' in download_utils
assert mirror.count('if (!mirrorUrl.equals(urlInput))') >= 2, "Do not retry the same official URL as if it were a mirror"
assert "Falling back to default source" in mirror
print("Minecraft dependency URL normalization, mirror fallback, and HTTP 404 diagnostics passed.")
