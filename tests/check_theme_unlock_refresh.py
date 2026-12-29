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
assert "cachedThemeUnlocks" not in api and "cachedThemeOwner" not in api, \
    "theme unlock reads must not retain a stale pre-redemption cache"
assert "device_unlocked_theme_ids" in api and "putStringSet(THEME_UNLOCKS" in api
assert "lowercase(Locale.ROOT) in unlockedThemes(context)" in api
assert "key.startsWith(OWNERSHIP_PREFIX)" in api, "theme claims should remain visible across account switches"
assert "prefs.getStringSet(THEME_UNLOCKS, emptySet())" in api
assert "RedeemApi.ownsTheme(context, preset.key)" in manager
assert "redeem_theme_unlocked" in redeem_screen

catalog = json.loads((MAIN / "assets/redeem_campaigns.json").read_text())
reward_themes = {item["bonusReward"]["cosmeticId"] for item in catalog if item.get("bonusReward")}
arrays = ET.parse(MAIN / "res/values/headings_array.xml").getroot()
values = next(item for item in arrays.findall("string-array")
              if item.attrib.get("name") == "launcher_theme_values")
assert reward_themes == {item.text for item in values.findall("item")[4:]}

# Theme palettes now use separate Minecraft-style scene images instead of canvas-drawn motifs.
assert "softenTone(rawAccent" in manager and "softenTone(rawHighlight" in manager
assert "#E1E7E2" in manager and "#B0BBB3" in manager
for key in reward_themes:
    assert f'"{key}" to R.drawable.theme_bg_{key}' in manager, \
        f"Wallpaper for {key} must be statically referenced so release shrinking retains it"
    assert (MAIN / "res/drawable-nodpi" / f"theme_bg_{key}.webp").is_file(), key
assert "view.resources.getIdentifier(" not in manager
assert "ThemeBackdropDrawable(preset)" in manager

strings = ET.parse(MAIN / "res/values/strings.xml").getroot()
assert any(item.attrib.get("name") == "redeem_theme_unlocked" for item in strings.findall("string"))
print("Redeemed themes refresh in the picker and use softer voxel theme backdrops.")
