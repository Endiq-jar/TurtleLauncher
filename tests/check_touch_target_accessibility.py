#!/usr/bin/env python3
"""Guard the minimum touch target and readable-label fixes on high-use controls."""
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "TurtleLauncher/src/main/res/layout"
A = "{http://schemas.android.com/apk/res/android}"

keyboard = ET.parse(MAIN / "dialog_keyboard.xml").getroot()
keys = [node for node in keyboard.iter()
        if node.get(A + "id", "").startswith("@+id/keyboard_")]
assert len(keys) == 98, f"Expected every virtual-keyboard control to be covered; found {len(keys)}"
assert all(node.get(A + "minWidth") == "48dp" and node.get(A + "minHeight") == "48dp" for node in keys)
assert all(float(node.get(A + "textSize", "12sp").removesuffix("sp")) >= 12 for node in keys)
keyboard_area = next(node for node in keyboard.iter()
                     if node.tag.endswith("HorizontalScrollView"))
assert keyboard_area.get(A + "layout_height") == "320dp", "Six keyboard rows need enough vertical room for 48dp targets"

sidebar = ET.parse(MAIN / "activity_launcher.xml").getroot()
sidebar_ids = (
    "sidebar_home_button", "sidebar_downloads_button", "sidebar_library_button",
    "sidebar_friends_button", "sidebar_tools_button", "sidebar_run_jar_button",
    "sidebar_import_modpack_button", "sidebar_share_logs_button",
    "sidebar_settings_button", "sidebar_about_button", "sidebar_help_button",
)
by_id = {node.get(A + "id", "").removeprefix("@+id/"): node for node in sidebar.iter()}
assert all(node_id in by_id for node_id in sidebar_ids)
assert all(by_id[node_id].get(A + "layout_height") == "48dp" for node_id in sidebar_ids)
for node_id in ("sidebar_run_jar_button", "sidebar_import_modpack_button", "sidebar_share_logs_button"):
    label = next(node for node in by_id[node_id].iter() if node.tag.endswith("TextView"))
    assert label.get(A + "maxLines") == "1" and label.get(A + "ellipsize") == "end"
    assert label.get(A + "textSize") == "11sp"

media = ET.parse(MAIN / "activity_media_gallery.xml").getroot()
media_ids = {node.get(A + "id", "").removeprefix("@+id/"): node for node in media.iter()}
assert all(media_ids[key].get(A + "minHeight") == "48dp"
           for key in ("media_gallery_tab_screenshots", "media_gallery_tab_recordings"))
home = ET.parse(MAIN / "fragment_launcher.xml").getroot()
account = next(node for node in home.iter()
               if node.get(A + "id") == "@+id/top_bar_account_chip")
assert account.get(A + "layout_height") == "48dp"
print("112 high-use touch targets now meet 48dp minimums, with larger keyboard labels and non-wrapping sidebar actions.")
