#!/usr/bin/env python3
"""Regression checks for redeemed-theme visibility and softer 3D theme backdrops."""
from pathlib import Path
import json
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "TurtleLauncher/src/main"

manager = (MAIN / "java/com/endiq/turtlelauncher/context/LauncherThemeManager.kt").read_text()
settings = (MAIN / "java/com/endiq/turtlelauncher/ui/fragment/settings/LauncherSettingsFragment.kt").read_text()
redeem_screen = (MAIN / "java/com/endiq/turtlelauncher/ui/fragment/settings/SettingsFragment.kt").read_text()
api = (MAIN / "java/com/endiq/turtlelauncher/feature/rewards/RedeemApi.kt").read_text()
assert "setupLauncherThemePicker(context)" in settings
assert "override fun onResume()" in settings
assert "setupLauncherThemePicker(requireContext())" in settings
assert "LauncherThemeManager.availableThemes(context)" in settings
assert "pickerValues.toList() == lastThemePickerValues" in settings
picker = (MAIN / "java/com/endiq/turtlelauncher/ui/fragment/settings/wrapper/ListSettingsWrapper.kt").read_text()
assert "LauncherThemeManager.applyPaletteToDialog(content)" in picker
assert "checkMarkTintList = android.content.res.ColorStateList.valueOf(colors.primary)" in picker
assert "cachedThemeUnlocks = emptySet()" in api
assert "RedeemApi.ownsTheme(context, preset.key)" in manager
assert "redeem_theme_unlocked" in redeem_screen

catalog = json.loads((MAIN / "assets/redeem_campaigns.json").read_text())
reward_themes = {item["cosmeticId"] for item in catalog if item.get("type") == "theme"}
arrays = ET.parse(MAIN / "res/values/headings_array.xml").getroot()
values = next(item for item in arrays.findall("string-array")
              if item.attrib.get("name") == "launcher_theme_values")
assert reward_themes == {item.text for item in values.findall("item")[3:]}

# Guard both requested visual changes: softened palette roles and actual shaded voxel faces.
assert "softenTone(rawAccent" in manager and "softenTone(rawHighlight" in manager
assert "#D5DBE0" in manager and "#AEB8C1" in manager
assert "drawVoxelBackdrop(canvas, w, h)" in manager
assert "drawIsoCube(" in manager
assert "canvas.drawPath(left, motifPaint)" in manager
assert "canvas.drawPath(right, motifPaint)" in manager
assert "canvas.drawPath(top, motifPaint)" in manager
assert "drawMotif(canvas)" not in manager[manager.index("override fun draw(canvas: Canvas)"):manager.index("private fun drawVoxelBackdrop")]

strings = ET.parse(MAIN / "res/values/strings.xml").getroot()
assert any(item.attrib.get("name") == "redeem_theme_unlocked" for item in strings.findall("string"))
print("Redeemed themes refresh in the picker and use softer voxel theme backdrops.")
