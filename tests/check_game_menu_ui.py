#!/usr/bin/env python3
"""Guard the in-game menu panel and hotbar-type dropdown layout."""
from pathlib import Path
import xml.etree.ElementTree as ET

repo = Path(__file__).resolve().parents[1]
res = repo / "TurtleLauncher/src/main/res"
android = "{http://schemas.android.com/apk/res/android}"
app = "{http://schemas.android.com/apk/res-auto}"

menu = ET.parse(res / "layout/view_game_menu.xml").getroot()
assert menu.get(f"{android}background") == "@drawable/background_game_menu_panel"
assert menu.get(f"{android}elevation") == "@dimen/_8sdp"
panel = ET.parse(res / "drawable/background_game_menu_panel.xml").getroot()
assert panel.tag == "shape" and panel.get(f"{android}shape") == "rectangle"
assert panel.find("corners") is None, "game-menu drawer should have square corners"

spinner = menu.find(".//com.skydoves.powerspinner.PowerSpinnerView")
assert spinner is not None
assert spinner.get(f"{android}layout_height") == "56dp"
assert spinner.get(f"{app}spinner_item_height") == "56dp"
assert spinner.get(f"{android}maxLines") == "2"
assert spinner.get(f"{android}singleLine") == "false"
assert spinner.get(f"{android}includeFontPadding") == "false"

adapter = (repo / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher/ui/subassembly/adapter/ObjectSpinnerAdapter.kt").read_text()
assert "maxLines = 2" in adapter
assert "ellipsize = TextUtils.TruncateAt.END" in adapter
assert "includeFontPadding = false" in adapter

print("Game-menu UI passed: square foreground panel and two-line hotbar dropdown")
