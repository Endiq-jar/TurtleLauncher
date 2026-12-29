#!/usr/bin/env python3
"""Ensure Hollow Violet promo/cape artifacts are gone and ANN1VERSARY grants its theme."""
from pathlib import Path
import json
from zipfile import ZipFile
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "TurtleLauncher/src/main"

source_files = list((MAIN / "java").rglob("*.kt")) + list((MAIN / "java").rglob("*.java"))
for path in source_files:
    text = path.read_text(errors="ignore")
    assert "yt_hollow_violet" not in text, path
    assert "YouTubeCapeEntitlement" not in text, path
    assert "YouTubeSubscriptionVerifier" not in text, path
    assert "YouTubeCapePromoDialog" not in text, path

assert not (MAIN / "java/com/endiq/turtlelauncher/feature/membership/YouTubeCapeSubscription.kt").exists()
assert not (MAIN / "java/com/endiq/turtlelauncher/ui/dialog/YouTubeCapePromoDialog.kt").exists()
assert "YOUTUBE_API_KEY" not in (ROOT / "TurtleLauncher/build.gradle.kts").read_text()

with ZipFile(MAIN / "assets/bundled_capes.zip") as archive:
    assert not any(name.startswith("yt_hollow_violet") or name.startswith("promo_yt_hollow_violet_")
                   for name in archive.namelist())
with ZipFile(MAIN / "assets/badges.zip") as archive:
    assert "yt_hollow_violet.png" not in archive.namelist()
    assert "turtle_launcher_turtle_logo.png" not in archive.namelist()
    assert "theme_anniversary.png" in archive.namelist()
    art = archive.read("theme_anniversary.png")
    assert art.startswith(b"\x89PNG\r\n\x1a\n")
    assert int.from_bytes(art[16:20], "big") == 512 and int.from_bytes(art[20:24], "big") == 512

catalog = json.loads((MAIN / "assets/redeem_campaigns.json").read_text())
anniversary = next(entry for entry in catalog if entry["code"] == "ANN1VERSARY")
assert anniversary["bonusReward"]["type"] == "theme"
assert anniversary["bonusReward"]["cosmeticId"] == "reward_anniversary"
assert anniversary["bonusReward"]["rewardId"] == "theme_anniversary"
manager = (MAIN / "java/com/endiq/turtlelauncher/context/LauncherThemeManager.kt").read_text()
assert 'Preset("reward_anniversary", "Anniversary Celebration"' in manager
array = ET.parse(MAIN / "res/values/headings_array.xml").getroot()
themes = next(item for item in array.findall("string-array")
              if item.attrib.get("name") == "launcher_theme_values")
assert "reward_anniversary" in {item.text for item in themes.findall("item")}
assert (MAIN / "res/drawable-nodpi/theme_bg_reward_anniversary.webp").is_file()
print("Hollow Violet artifacts/UI removed; ANN1VERSARY grants the Anniversary Celebration theme.")
