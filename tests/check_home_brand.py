#!/usr/bin/env python3
"""Keep the home-screen sidebar brand on one line at narrow widths."""
from pathlib import Path
import xml.etree.ElementTree as ET

repo = Path(__file__).resolve().parents[1]
layout = ET.parse(repo / "TurtleLauncher/src/main/res/layout/activity_launcher.xml").getroot()
android = "{http://schemas.android.com/apk/res/android}"
brand = layout.find(f".//*[@{android}id='@+id/sidebar_brand_title']")
assert brand is not None
assert brand.get(f"{android}layout_width") == "0dp"
assert brand.get(f"{android}layout_weight") == "1"
assert brand.get(f"{android}maxLines") == "1"
assert brand.get(f"{android}autoSizeTextType") == "uniform"
assert brand.get(f"{android}autoSizeMinTextSize") == "9sp"
assert brand.get(f"{android}autoSizeMaxTextSize") == "13sp"
assert brand.get(f"{android}ellipsize") == "end"
print("Home-screen brand title stays on one line and scales to fit the sidebar.")
