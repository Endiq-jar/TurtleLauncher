#!/usr/bin/env python3
"""Static checks for the offline Settings redemption path and bundled catalog."""
from pathlib import Path
import json
import struct
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "TurtleLauncher/src/main"
ANDROID = "{http://schemas.android.com/apk/res/android}"

strings_root = ET.parse(MAIN / "res/values/strings.xml").getroot()
strings = {node.attrib["name"]: node.text or "" for node in strings_root.findall("string")}
assert strings["redeem_code_hint"] == "Enter your redeem code..."
assert strings["redeem_button"] == "Redeem"
assert strings["redeem_section_description"].strip()
assert "saved only on this device" in strings["redeem_local_notice"]

layout = ET.parse(MAIN / "res/layout/fragment_settings.xml").getroot()
ids = {node.attrib.get(ANDROID + "id", "") for node in layout.iter()}
assert any(value.endswith("/redeem_section") for value in ids)
assert any(value.endswith("/redeem_code_input") for value in ids)
assert any(value.endswith("/redeem_code_button") for value in ids)
assert any(value.endswith("/redeem_collection_grid") for value in ids)
children = list(layout.iter())
redeem_index = next(i for i, node in enumerate(children) if node.attrib.get(ANDROID + "id", "").endswith("/redeem_section"))
empty_index = next(i for i, node in enumerate(children) if node.attrib.get(ANDROID + "id", "").endswith("/settings_empty_result"))
assert redeem_index < empty_index, "redeem card belongs at the end of Settings content"

fragment = (MAIN / "java/com/endiq/turtlelauncher/ui/fragment/settings/SettingsFragment.kt").read_text()
api = (MAIN / "java/com/endiq/turtlelauncher/feature/rewards/RedeemApi.kt").read_text()
capes = (MAIN / "java/com/endiq/turtlelauncher/feature/membership/MembershipCapes.kt").read_text()
assert "binding.redeemCodeButton.setOnClickListener" in fragment
assert "RedeemApi.redeem(appContext, code)" in fragment
assert "RedeemApi.collection(appContext)" in fragment
assert "badges/${reward.artId}.png" in fragment
cosmetic_assets = (MAIN / "java/com/endiq/turtlelauncher/feature/unpack/BundledCosmeticAssets.kt").read_text()
assert 'context.applicationContext.assets.open(normalized)' in cosmetic_assets
assert 'File(root, "badges").deleteRecursively()' in cosmetic_assets
assert 'private const val VERSION = "5"' in cosmetic_assets
assert "redeem_campaigns.json" in api and "TrustedRedeemTime.now()" in api
assert "isTemporaryDateOverrideActive" in (MAIN / "java/com/endiq/turtlelauncher/feature/rewards/TrustedRedeemTime.kt").read_text()
assert "2027, 1, 5" in (MAIN / "java/com/endiq/turtlelauncher/feature/rewards/TrustedRedeemTime.kt").read_text()
catalog_entries = json.loads((MAIN / "assets/redeem_campaigns.json").read_text())
assert 'string("id") ?: error("missing campaign id")' in api
assert all("id" in entry and entry["id"] == entry["rewardId"] for entry in catalog_entries)
assert len({entry["id"] for entry in catalog_entries}) == len(catalog_entries), "campaign IDs must be unique"
trusted_time = (MAIN / "java/com/endiq/turtlelauncher/feature/rewards/TrustedRedeemTime.kt").read_text()
assert 'https://www.google.com/generate_204' in trusted_time
assert 'https://www.cloudflare.com/cdn-cgi/trace' in trusted_time
assert "FORCE_NETWORK" in trusted_time and "MAX_SOURCE_SKEW_SECONDS" in trusted_time
assert "getSharedPreferences(PREFS" in api and "commit()" in api
assert "RedeemApi.collection(context.applicationContext, selectedAccount)" in capes
assert 'it.type.equals("cape", ignoreCase = true) && it.cosmeticId == cape.unlockCosmeticId' in capes
assert "REDEEM_API_BASE_URL" not in api and "OkHttpClient" not in api

catalog_path = MAIN / "assets/redeem_campaigns.json"
catalog = json.loads(catalog_path.read_text())
backend_catalog = json.loads((ROOT / "backend/redeem_campaigns.json").read_text())
assert catalog == backend_catalog, "Android and backend catalog copies must remain identical"
assert len(catalog) == 53 and len({entry["code"].upper() for entry in catalog}) == 53
assert len({entry["rewardId"] for entry in catalog}) == 53
assert len({entry["artId"] for entry in catalog}) == 53
assert all(entry["enabled"] for entry in catalog)
assert {entry["timezone"] for entry in catalog} == {"Pacific/Auckland"}
bonus_rewards = [entry["bonusReward"] for entry in catalog if entry.get("bonusReward")]
assert len(bonus_rewards) == 10 and all(item["type"] == "theme" for item in bonus_rewards)
assert len({item["rewardId"] for item in bonus_rewards}) == 10
assert len({item["artId"] for item in bonus_rewards}) == 10
badge_dir = MAIN / "assets/badges"
assert not (MAIN / "assets/badges.zip").exists(), "badge artwork must not use the retired archive"
art_ids = {entry["artId"] for entry in catalog} | {entry["artId"] for entry in bonus_rewards}
assert {path.stem for path in badge_dir.glob("*.png")} == art_ids
for art_id in art_ids:
    data = (badge_dir / f"{art_id}.png").read_bytes()
    assert data.startswith(bytes.fromhex("89504e470d0a1a0a"))
    assert struct.unpack(">II", data[16:24]) == (256, 256)
arrays_root = ET.parse(MAIN / "res/values/headings_array.xml").getroot()
theme_keys = next(node for node in arrays_root.findall("string-array")
                  if node.attrib.get("name") == "launcher_theme_values")
assert {entry["cosmeticId"] for entry in bonus_rewards} == {item.text for item in theme_keys.findall("item")[4:]}
api_source = api
assert "fun unlockedThemes(context: Context): Set<String>" in api_source
assert "fun ownsTheme(context: Context, themeId: String)" in api_source
manager = (MAIN / "java/com/endiq/turtlelauncher/context/LauncherThemeManager.kt").read_text()
assert "RedeemApi.ownsTheme(context, preset.key)" in manager
settings = (MAIN / "java/com/endiq/turtlelauncher/ui/fragment/settings/LauncherSettingsFragment.kt").read_text()
assert "LauncherThemeManager.availableThemes(context)" in settings
application = (MAIN / "java/net/endiq/launcher/TurtleApplication.java").read_text()
assert 'TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Auckland"))' in application
jre = (MAIN / "java/net/endiq/launcher/utils/JREUtils.java").read_text()
assert 'TimeZone.getDefault().getID()' in jre, "Java game process should inherit launcher timezone"
print("Offline redemption, Pacific/Auckland timezone, 53 single-code campaigns with 10 combined theme bonuses, and badge assets passed.")
