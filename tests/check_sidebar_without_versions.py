#!/usr/bin/env python3
"""Ensure Minecraft version management is not exposed as a sidebar destination."""
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "TurtleLauncher/src/main"
ANDROID = "{http://schemas.android.com/apk/res/android}"

layout = ET.parse(MAIN / "res/layout/activity_launcher.xml").getroot()
ids = {node.attrib.get(ANDROID + "id", "") for node in layout.iter()}
assert not any(value.endswith("/sidebar_versions_button") for value in ids)

activity = (MAIN / "java/net/endiq/launcher/LauncherActivity.java").read_text()
assert "sidebarVersionsButton" not in activity
assert '"sidebar_versions_button"' not in (
    MAIN / "java/com/endiq/turtlelauncher/context/LauncherThemeManager.kt"
).read_text()
strings = (MAIN / "res/values/strings.xml").read_text()
assert 'name="main_nav_versions"' not in strings

print("Versions is removed from persistent left-sidebar navigation.")
