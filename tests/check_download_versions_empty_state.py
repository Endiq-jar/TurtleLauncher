#!/usr/bin/env python3
"""Prevent an empty Modrinth/platform version response from rendering as a blank pane."""
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "TurtleLauncher/src/main"
fragment = (MAIN / "java/com/endiq/turtlelauncher/ui/fragment/DownloadModFragment.kt").read_text()
base_fragment = (MAIN / "java/com/endiq/turtlelauncher/ui/subassembly/modlist/ModListFragment.kt").read_text()
layout = ET.parse(MAIN / "res/layout/fragment_mod_download.xml").getroot()
strings_root = ET.parse(MAIN / "res/values/strings.xml").getroot()
strings = {item.attrib.get("name"): (item.text or "").strip() for item in strings_root.findall("string")}

assert "?: throw IllegalStateException(\"The source returned no version data." in fragment, (
    "A null API response must be reported as a load failure, not treated like an empty success"
)
assert "setEmptyState(null)" in fragment, "Refreshing must clear any prior empty-state message"
assert "versions.isEmpty() -> getString(R.string.download_mod_versions_empty)" in fragment
assert "releaseCheckBoxChecked -> getString(R.string.download_mod_versions_filtered_empty)" in fragment
assert "setEmptyState(message: CharSequence?)" in base_fragment
ids = {node.attrib.get("{http://schemas.android.com/apk/res/android}id") for node in layout.iter()}
assert "@+id/empty_state" in ids, "The version detail pane needs a visible empty-state view"
for key in (
    "download_mod_versions_empty",
    "download_mod_versions_filtered_empty",
    "download_mod_versions_no_game_versions",
):
    assert strings.get(key), f"Missing user-facing state string: {key}"

print("Download version pane reports null and empty results instead of appearing blank.")
