#!/usr/bin/env python3
"""Static regression checks for subscription removal, cape support, and in-game AI."""
from pathlib import Path
import xml.etree.ElementTree as ET

repo = Path(__file__).resolve().parents[1]
main = repo / "TurtleLauncher/src/main"

plans_path = main / "java/com/endiq/turtlelauncher/ui/dialog/SubscriptionDialog.kt"
menu = (main / "java/net/endiq/launcher/fragments/MainMenuFragment.java").read_text()
layout = ET.parse(main / "res/layout/fragment_launcher.xml").getroot()
ids = {node.attrib.get("{http://schemas.android.com/apk/res/android}id", "") for node in layout.iter()}

assert not plans_path.exists(), "the subscription/tier picker must be removed"
assert not any(value.endswith("/top_bar_subscription_button") for value in ids)
assert any(value.endswith("/top_bar_minecraft_name") for value in ids)
assert not any(value.endswith("/top_bar_membership_badge") for value in ids)
assert "SubscriptionDialog" not in menu
assert "topBarMembershipBadge" not in menu

quick = ET.parse(main / "res/layout/view_game_menu_quick_access.xml").getroot()
quick_ids = {node.attrib.get("{http://schemas.android.com/apk/res/android}id", "") for node in quick.iter()}
activity = (main / "java/net/endiq/launcher/MainActivity.java").read_text()
panel = (main / "java/com/endiq/turtlelauncher/ui/dialog/InGameTurtleAiDialog.kt").read_text()
assert any(value.endswith("/quick_access_ai_button") for value in quick_ids)
assert "InGameTurtleAiDialog(this).show()" in activity
assert "TurtleAssistant.respond" in panel and "MotionEvent.ACTION_MOVE" in panel
assert "heightPixels * .48f" in panel
capes = (main / "java/com/endiq/turtlelauncher/feature/membership/MembershipCapes.kt").read_text()
cape_assets = main / "assets/membership_capes"
cape_pngs = list(cape_assets.glob("*.png"))
assert len(cape_pngs) == 27
import struct
base_capes = [cape_assets / f"{name}.png" for name in (
    "aurora", "ember", "ocean", "royal", "sakura", "prism", "circuit", "frost", "desert", "nebula", "verdant", "crimson", "storm", "solar", "moonlit"
)]
assert len({p.read_bytes() for p in base_capes}) == 15, "cape designs must be distinct"
for path in base_capes:
    assert path.read_bytes()[:4] == bytes((137, 80, 78, 71))
    assert struct.unpack(">II", path.read_bytes()[16:24]) == (64, 32), path.name
assert "SkinCapeHistoryStore.recordApplied" in capes
assert not plans_path.exists(), "capes must no longer be sold or unlocked through a tier picker"
assert "RedeemApi.ownsCosmetic(context.applicationContext, cape.unlockCosmeticId)" in capes
assert "it.unlockCosmeticId in ownedCosmeticIds" in capes
assert "MembershipCapeDialog(" in (main / "java/com/endiq/turtlelauncher/ui/fragment/settings/SettingsFragment.kt").read_text()
new_cape_ids = (
    "skinmc_148953", "skinmc_161945", "skinmc_166449", "skinmc_174360", "skinmc_174369",
    "skinmc_174371", "skinmc_174625", "skinmc_174714", "skinmc_174722", "skinmc_174724",
    "legacy_22923c6e", "aurora_free", "community_bd645038", "crafter_twitchcon",
    "millionth_customer", "moonlight_trail", "snow_man", "black_spade", "warden",
)
assert len(new_cape_ids) == 19
for cape_id in new_cape_ids:
    texture = main / "assets/bundled_capes" / f"{cape_id}.png"
    assert texture.is_file()
    assert f'MembershipCape("{cape_id}"' in capes
    assert f'"{cape_id}"' in capes

assert "membershipTier" not in (main / "java/com/endiq/turtlelauncher/setting/AllSettings.kt").read_text()
java_capes = (main / "java/com/endiq/turtlelauncher/feature/membership/JavaAnimatedCapeBridge.kt").read_text()
assert "config/capecreator" in java_capes and "design.png" in java_capes
assert "StarlingUtils.isStarlingVersion" in java_capes and "ModLoader.FABRIC" in java_capes
assert "ModrinthDirectApi.findCompatibleVersion" in java_capes
assert "expectedSha1" in java_capes and "fabric.mod.json" in java_capes
assert "JavaAnimatedCapeBridge.installAndApply" in (main / "java/com/endiq/turtlelauncher/ui/dialog/MembershipCapeDialog.kt").read_text()
settings = (main / "java/com/endiq/turtlelauncher/ui/fragment/settings/GameSettingsFragment.kt").read_text()
settings_layout = ET.parse(main / "res/layout/settings_fragment_game.xml").getroot()
assert "AutoSettingsOptimizer.apply(requireContext())" in settings
assert "applyPerformancePresetLayout" in settings
assert "game_performance_preset_title" in (main / "res/values/strings.xml").read_text()
assert any("apply_performance_preset_layout" in value for value in (
    node.attrib.get("{http://schemas.android.com/apk/res/android}id", "")
    for node in settings_layout.iter()
))
maintenance = (main / "java/com/endiq/turtlelauncher/feature/mod/ModAutoMaintenance.kt").read_text()
assert '"resourcepacks"' in maintenance and '"shaderpacks"' in maintenance
assert "autoResourcePackUpdateCheck" in maintenance and "autoShaderPackUpdateCheck" in maintenance
font = (main / "java/com/endiq/turtlelauncher/context/BrandFont.kt").read_text()
assert "selectedTypeface" in font and "AllSettings.fontFamily" in font
crash = (main / "java/com/endiq/turtlelauncher/ui/activity/ErrorActivity.kt").read_text()
assert "allRepairsSucceeded" in crash and "LaunchGame.preLaunch(this, gameVersion)" in crash
assert "crash_auto_relaunch_guard" in crash and "10 * 60 * 1000L" in crash
print("Subscription removal, 34 redeem-gated cape designs, AI, update checks, fonts, presets and guarded crash relaunch passed.")
