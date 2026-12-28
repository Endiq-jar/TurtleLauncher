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

# Keep the three longest sidebar actions readable in the fixed-width navigation rail.
resource_xml = MAIN / "res/values/strings.xml"
string_root = ET.parse(resource_xml).getroot()
string_values = {node.get("name"): (node.text or "").strip() for node in string_root.findall("string")}
for row_id, key in (
    ("sidebar_run_jar_button", "sidebar_run_jar"),
    ("sidebar_import_modpack_button", "sidebar_import_pack"),
    ("sidebar_share_logs_button", "sidebar_share_logs"),
):
    row = next(node for node in layout.iter() if node.attrib.get(ANDROID + "id") == f"@+id/{row_id}")
    label = next(node for node in row.iter() if node.tag == "TextView")
    assert label.attrib.get(ANDROID + "text") == f"@string/{key}"
    assert label.attrib.get(ANDROID + "textSize") == "10sp"
    assert 0 < len(string_values[key]) <= 16, f"sidebar action label too long: {key}"

print("Versions is removed from the sidebar; long action names now fit the fixed-width navigation rail.")
