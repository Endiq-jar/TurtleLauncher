#!/usr/bin/env python3
"""Install Mojang's current latest release through TurtleLauncher and launch it on the AVD."""
from __future__ import annotations

import json
import os
import re
import struct
import subprocess
import sys
import time
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

APP_ID = sys.argv[1] if len(sys.argv) > 1 else "com.endiq.turtlelauncher.debug"
TIMEOUT_SECONDS = int(sys.argv[2]) if len(sys.argv) > 2 else 3000
OUTPUT = Path(os.environ.get("MINECRAFT_PROBE_OUTPUT", "probe-screenshots"))


def adb(*args: str, check: bool = True, timeout: int = 30) -> str:
    result = subprocess.run(["adb", *args], text=True, capture_output=True, timeout=timeout)
    if check and result.returncode:
        raise RuntimeError(f"adb {' '.join(args)} failed: {result.stderr.strip()}")
    return result.stdout


def latest_release() -> str:
    request = urllib.request.Request(
        "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json",
        headers={"User-Agent": "TurtleLauncher-Android-Probe/1.0"},
    )
    with urllib.request.urlopen(request, timeout=30) as response:
        manifest = json.load(response)
    version = manifest.get("latest", {}).get("release")
    releases = {item.get("id") for item in manifest.get("versions", []) if item.get("type") == "release"}
    if not version or version not in releases:
        raise RuntimeError(f"Mojang manifest latest.release was missing or not a release: {version!r}")
    print(f"Mojang version manifest latest.release={version}", flush=True)
    return version


def hierarchy() -> ET.Element:
    for attempt in range(3):
        adb("shell", "uiautomator", "dump", "--compressed", "/sdcard/minecraft-probe.xml", check=False)
        content = adb("shell", "cat", "/sdcard/minecraft-probe.xml", check=False)
        try:
            return ET.fromstring(content)
        except ET.ParseError:
            if attempt == 2:
                raise RuntimeError(f"Unable to parse Android UI hierarchy: {content[:500]}")
            time.sleep(.6)
    raise AssertionError("unreachable")


def matching_nodes(*, resource_id: str | None = None, text: str | None = None) -> list[tuple[ET.Element, tuple[int, int, int, int]]]:
    result = []
    for node in hierarchy().iter("node"):
        if resource_id and not node.attrib.get("resource-id", "").endswith(f":id/{resource_id}"):
            continue
        if text is not None and node.attrib.get("text") != text:
            continue
        match = re.fullmatch(r"\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]", node.attrib.get("bounds", ""))
        if match:
            bounds = tuple(map(int, match.groups()))
            if bounds[2] > bounds[0] and bounds[3] > bounds[1]:
                result.append((node, bounds))
    return result


def tap_bounds(bounds: tuple[int, int, int, int]) -> None:
    left, top, right, bottom = bounds
    adb("shell", "input", "tap", str((left + right) // 2), str((top + bottom) // 2))
    time.sleep(1.4)


def tap_id(resource_id: str, *, attempts: int = 10, scroll_x: float = .70) -> None:
    for _ in range(attempts):
        nodes = matching_nodes(resource_id=resource_id)
        if nodes:
            tap_bounds(nodes[0][1])
            return
        _, height = screen_size()
        width, _ = screen_size()
        x = int(width * scroll_x)
        adb("shell", "input", "swipe", str(x), str(int(height * .78)), str(x), str(int(height * .35)), "450")
        time.sleep(.4)
    raise RuntimeError(f"Could not find tappable view id={resource_id}")


def return_to_home() -> None:
    """Select Home from the persistent sidebar, scrolling that sidebar back to its top if needed."""
    for _ in range(6):
        nodes = matching_nodes(resource_id="sidebar_home_button")
        if nodes:
            tap_bounds(nodes[0][1])
            return
        width, height = screen_size()
        x = max(2, int(width * .08))
        # The sidebar's nested scroll is below its brand header. Swipe down to move that
        # list back toward its first rows; swiping up would hide Home further below the fold.
        adb("shell", "input", "swipe", str(x), str(int(height * .28)), str(x), str(int(height * .82)), "450")
        time.sleep(.4)
    raise RuntimeError("Could not find Home in the sidebar after scrolling it to the top")


def tap_text(text: str, *, resource_id: str | None = None, attempts: int = 20) -> None:
    for _ in range(attempts):
        nodes = matching_nodes(resource_id=resource_id, text=text)
        if nodes:
            tap_bounds(nodes[0][1])
            return
        _, height = screen_size()
        width, _ = screen_size()
        x = int(width * .70)
        adb("shell", "input", "swipe", str(x), str(int(height * .78)), str(x), str(int(height * .35)), "450")
        time.sleep(.35)
    raise RuntimeError(f"Could not find visible text {text!r} in resource id={resource_id}")


def screen_size() -> tuple[int, int]:
    result = subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True, timeout=20)
    if result.returncode == 0 and result.stdout[:8] == b"\x89PNG\r\n\x1a\n" and len(result.stdout) >= 24:
        return struct.unpack(">II", result.stdout[16:24])
    text = adb("shell", "wm", "size")
    found = re.findall(r"(\d+)x(\d+)", text)
    if not found:
        raise RuntimeError(f"Could not read emulator display size: {text}")
    return tuple(map(int, found[-1]))


def wait_for_installed_version_row(version: str, timeout: int = 90) -> None:
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        if matching_nodes(resource_id="version_name", text=version):
            print(f"Launcher version manager lists installed Minecraft {version}.", flush=True)
            return
        time.sleep(2)
    raise TimeoutError(f"Version manager did not list Minecraft {version} after refresh")


def wait_for_version_download(version: str, deadline: float) -> None:
    pattern = f"*/versions/{version}/{version}.json"
    while time.monotonic() < deadline:
        paths = adb("shell", "find", f"/sdcard/Android/data/{APP_ID}/files", "-path", pattern, "-type", "f", check=False, timeout=30)
        if paths.strip():
            jar_pattern = f"*/versions/{version}/{version}.jar"
            jars = adb("shell", "find", f"/sdcard/Android/data/{APP_ID}/files", "-path", jar_pattern, "-type", "f", check=False, timeout=30)
            if jars.strip():
                print(f"Minecraft {version} version metadata and client jar are installed: {paths.strip()}, {jars.strip()}", flush=True)
                return
        time.sleep(15)
    raise TimeoutError(f"Timed out waiting for TurtleLauncher to install Minecraft {version} metadata and client jar")


def wait_for_render_start(deadline: float) -> None:
    while time.monotonic() < deadline:
        logs = adb("logcat", "-d", "-v", "brief", check=False, timeout=30)
        if "The game rendering has started" in logs:
            print("Confirmed TurtleLauncher emitted the Minecraft rendering-start callback.", flush=True)
            return
        crash = adb("logcat", "-d", "-b", "crash", "-v", "brief", check=False)
        if "FATAL EXCEPTION" in crash or "Fatal signal" in crash:
            raise RuntimeError("Android crash detected while launching Minecraft:\n" + crash[-8000:])
        time.sleep(10)
    raise TimeoutError("Minecraft did not reach TurtleLauncher's rendering-start callback before timeout")


def main() -> None:
    deadline = time.monotonic() + TIMEOUT_SECONDS
    version = latest_release()

    # The launcher screenshot traversal leaves us on a settings page. Return Home and open
    # version management. Choose the exact release from Mojang's manifest rather than relying
    # on the launcher's cached manifest's newest entry or a hardcoded version number.
    print("Navigating Home → Versions → version catalog.", flush=True)
    return_to_home()
    tap_id("sidebar_versions_button", scroll_x=.08)
    tap_id("install_new")
    # The series cards are ordered newest-first; narrow via the series search field's nearest
    # matching card by selecting the series label parsed from the manifest version identifier.
    match = re.match(r"^(\d+)\.(\d+)", version)
    if not match:
        raise RuntimeError(f"Latest release id has an unsupported series format: {version}")
    series = f"{match.group(1)}.{match.group(2)}"
    print(f"Opening release series {series} and filtering for {version}.", flush=True)
    tap_text(series, resource_id="series_label")
    tap_id("search_version_detail")
    adb("shell", "input", "text", version.replace(" ", "%s"))
    time.sleep(1)
    # Hide the soft keyboard while still on the selector so it cannot intercept the install FAB
    # after the version row navigates to the install screen.
    adb("shell", "input", "keyevent", "4")
    time.sleep(.5)
    tap_text(version, resource_id="version_row_name")
    tap_id("install_fab")
    tap_id("install_button")
    print(f"Requested installation of vanilla Minecraft {version} using TurtleLauncher UI.", flush=True)

    wait_for_version_download(version, deadline)

    # Refresh the launcher's filesystem snapshot: installation returns to Home before the
    # asynchronous download finishes, and VersionsManager can otherwise still hold its old list.
    return_to_home()
    tap_id("sidebar_versions_button", scroll_x=.08)
    tap_id("refresh_button")
    wait_for_installed_version_row(version)

    # Select the now-visible installed version in Home's picker.
    return_to_home()
    tap_id("version")
    tap_text(version, resource_id="version_name")
    adb("logcat", "-c")
    tap_id("play_button")
    print(f"Pressed Play for installed Minecraft {version}; waiting for rendering startup.", flush=True)
    wait_for_render_start(deadline)
    OUTPUT.mkdir(parents=True, exist_ok=True)
    screenshot = OUTPUT / "minecraft-latest-rendering.png"
    with screenshot.open("wb") as image:
        result = subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=image, stderr=subprocess.PIPE, timeout=30)
    if result.returncode or screenshot.stat().st_size < 1024:
        raise RuntimeError(f"Could not capture the Minecraft rendering screen: {result.stderr.decode(errors='replace')}")
    (OUTPUT / "minecraft-latest-version.txt").write_text(f"latest.release={version}\nrendering_start=confirmed\n")
    print(f"Captured Minecraft {version} rendering startup screen: {screenshot}", flush=True)


if __name__ == "__main__":
    try:
        main()
    except Exception as error:
        message = str(error).replace("%", "%25").replace("\r", " ").replace("\n", " ")
        print(f"LATEST MINECRAFT PROBE FAILED: {message}", file=sys.stderr, flush=True)
        print(f"::error title=Latest Minecraft emulator probe::{message}", file=sys.stderr, flush=True)
        try:
            adb("shell", "uiautomator", "dump", "--compressed", "/sdcard/minecraft-probe-failure.xml", check=False)
            print("Failure UI hierarchy:", adb("shell", "cat", "/sdcard/minecraft-probe-failure.xml", check=False), file=sys.stderr)
        except Exception:
            pass
        raise
