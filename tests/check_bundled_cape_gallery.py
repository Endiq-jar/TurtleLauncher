#!/usr/bin/env python3
"""Verify all supplied cape textures are unlocked through existing cape reward codes."""
from pathlib import Path
import json
import re
import struct
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "TurtleLauncher/src/main"
CODE_CAPES = {
    "LUNAR2027": ("moonlit", "skinmc_148953", "moonlight_trail"),
    "VASANT27": ("sakura", "skinmc_161945", "aurora_free"),
    "LOVE2027": ("royal", "skinmc_166449", "black_spade"),
    "HOLI2027": ("prism", "skinmc_174360", "community_bd645038"),
    "EARTH2027": ("verdant", "skinmc_174369"),
    "OCEAN27": ("ocean", "skinmc_174371"),
    "YOGA2027": ("aurora", "skinmc_174625"),
    "YOUTH2027": ("circuit", "skinmc_174714"),
    "FREEDOM2027": ("crimson", "skinmc_174722"),
    "SPORTS27": ("solar", "skinmc_174724"),
    "GANESHA27": ("ember", "legacy_22923c6e"),
    "NAVRATRI27": ("nebula", "crafter_twitchcon"),
    "DIWALI2027": ("frost", "millionth_customer"),
    "CHHATH27": ("desert", "snow_man"),
    "XMASEVE27": ("storm", "warden"),
    "ANN1VERSARY": ("ani1", "ani1"),
}

catalog = json.loads((MAIN / "assets/redeem_campaigns.json").read_text())
assert catalog == json.loads((ROOT / "backend/redeem_campaigns.json").read_text()), "offline and backend catalogs must match"
assert len(catalog) == 53, "Cape additions must use a campaign in the shared reward catalog"
ani1_campaign = next(entry for entry in catalog if entry["code"] == "ANN1VERSARY")
assert ani1_campaign["type"] == "cape" and ani1_campaign["cosmeticId"] == "ani1"
assert ani1_campaign["startDate"] == "2026-07-11" and ani1_campaign["endDate"] is None
by_code = {entry["code"].upper(): entry for entry in catalog}
registry = (MAIN / "java/com/endiq/turtlelauncher/feature/membership/MembershipCapes.kt").read_text()
registered_capes = re.findall(r'MembershipCape\("([^"]+)",\s*"([^"]+)"', registry)
assert len(registered_capes) == 48
assert len({cape_id for cape_id, _ in registered_capes}) == 48
assert len({title for _, title in registered_capes}) == 48, "cape display names must be unique"
assert all(not title.startswith("SkinMC Cape") for _, title in registered_capes)
regular_picker = (MAIN / "java/com/endiq/turtlelauncher/ui/dialog/SkinCapeDialog.kt").read_text()
member_picker = (MAIN / "java/com/endiq/turtlelauncher/ui/dialog/MembershipCapeDialog.kt").read_text()
all_capes = set()
formal_names = {
    "skinmc_148953": "golden_dune", "skinmc_161945": "tidal_breaker", "skinmc_166449": "frostlight_mosaic",
    "skinmc_174360": "cosmic_ember", "skinmc_174369": "deepsea_pulse", "skinmc_174371": "quartz_haze",
    "skinmc_174625": "neon_reef", "skinmc_174714": "glacier_breeze", "skinmc_174722": "celestial_drift",
    "skinmc_174724": "shadow_crest",
}
with ZipFile(MAIN / "assets/bundled_capes.zip") as cape_archive:
    cape_data = {name: cape_archive.read(name) for name in cape_archive.namelist()}
open_cape_counts = {
    "ani1": 40, "open_crystal": 32, "open_ember_runes": 40, "open_emblem_pulse": 32,
    "open_fire": 24, "open_galaxy": 32, "open_gradient_flow": 40, "open_matrix": 32,
    "open_neon_edge": 40, "open_ocean": 24, "open_portal": 24, "open_rainbow": 24,
    "open_sakura": 48, "open_storm": 32,
}
preview_only = {"ani1_hd.png"} | {f"hd_{cape_id}_{i:02d}.png" for cape_id, count in open_cape_counts.items() for i in range(count)} | {
    f"open_hq_{cape_id}.png" for cape_id in open_cape_counts
}
game_cape_textures = [name for name in cape_data if name.endswith(".png") and name not in preview_only]
assert all(struct.unpack(">II", cape_data[name][16:24]) == (64, 32) for name in game_cape_textures), \
    "every bundled game cape frame must use the 64x32 Minecraft UV atlas"
assert struct.unpack(">II", cape_data["ani1_hd.png"][16:24]) == (1024, 1024)
for cape_id, count in open_cape_counts.items():
    for frame in range(count):
        game_name = f"{cape_id}.png" if frame == 0 else f"{cape_id}_frame{frame}.png"
        hd_name = f"hd_{cape_id}_{frame:02d}.png"
        assert struct.unpack(">II", cape_data[game_name][16:24]) == (64, 32), game_name
        assert struct.unpack(">II", cape_data[hd_name][16:24]) == (1024, 1024), hd_name
    strip_w, strip_h = struct.unpack(">II", cape_data[f"open_hq_{cape_id}.png"][16:24])
    assert strip_w in (20, 40) and strip_h == strip_w * 16 // 10 * count, cape_id
    row = next(line for line in registry.splitlines() if f'MembershipCape("{cape_id}"' in line)
    assert f"frameCount = {count}" in row and 'unlockCosmeticId = "ani1"' in row
ani1_generator = (ROOT / "tools/generate_ani1_cape.py").read_text()
open_cape_generator = (ROOT / "tools/generate_open_capes_capes.py").read_text()
assert "generate_open_capes_capes" in ani1_generator
assert "open_capes_sources/capes" in open_cape_generator
assert "aurora" in open_cape_generator and "sakura" in open_cape_generator
assert "MIT-licensed" in (ROOT / "tools/open_capes_sources/README.md").read_text()
assert "OPEN_CAPES_LICENSE.txt" in cape_data
assert (MAIN / "assets/open_capes_license.txt").is_file()
bridge = (MAIN / "java/com/endiq/turtlelauncher/feature/membership/JavaAnimatedCapeBridge.kt").read_text()
assert "bitmap.width == 64 && bitmap.height == 32" in bridge
assert "bitmap.width in setOf(20, 40)" in bridge and "open_hq_${cape.id}.png" in bridge
assert "bitmap.getPixels(it, 0, CAPE_WIDTH, 1, 1, CAPE_WIDTH, CAPE_HEIGHT)" in bridge
assert "config/capecreator" in bridge and "design.png" in bridge
assert "bounds.outWidth == 64 && bounds.outHeight == 32" in registry
cape_dialog = (MAIN / "java/com/endiq/turtlelauncher/ui/dialog/SkinCapeDialog.kt").read_text()
assert "private fun recordAppliedTexture" in cape_dialog
assert 'mode == "cape"' in cape_dialog and "Cape images must be standard 64×32" in cape_dialog
skin_server = (MAIN / "java/com/endiq/turtlelauncher/feature/skin/TurtleSkinServer.kt").read_text()
assert "isStandardCapeTexture" in skin_server and "bounds.outWidth == 64 && bounds.outHeight == 32" in skin_server
ani1_doc = (ROOT / "docs/ANI1_CAPE.md").read_text()
assert "14 animated cape designs" in ani1_doc
assert "MIT-licensed" in ani1_doc and "open-capes" in ani1_doc
assert "do not dynamically track a player's position" in ani1_doc
assert not (MAIN / "assets/membership_capes").exists()

for code, cape_ids in CODE_CAPES.items():
    reward = by_code[code]
    assert reward["type"] == "cape" and reward["cosmeticId"] == cape_ids[0]
    for cape_id in cape_ids[1:]:
        all_capes.add(cape_id)
        registry_entry = next(line for line in registry.splitlines() if f'MembershipCape("{cape_id}"' in line)
        assert f'unlockCosmeticId = "{reward["cosmeticId"]}"' in registry_entry
        asset_name = formal_names.get(cape_id, cape_id) + ".png"
        data = cape_data[asset_name]
        assert data[:8] == b"\x89PNG\r\n\x1a\n", f"Invalid cape PNG: {asset_name}"
        assert struct.unpack(">II", data[16:24]) == (64, 32), asset_name

assert len(all_capes) == 20
assert "BundledCapeGallery" not in regular_picker, "new textures must not be freely selectable before redeeming"
assert "MembershipCapes.available(localOwned)" in member_picker
assert not any("yt_hollow_violet" in name or name.startswith("promo_yt_hollow_violet_") for name in cape_data)
assert "YouTubeCapeEntitlement" not in registry and "YouTubeCapeEntitlement" not in member_picker
assert "RedeemApi.collection(context.applicationContext, selectedAccount)" in registry
assert 'it.type.equals("cape", ignoreCase = true) && it.cosmeticId == cape.unlockCosmeticId' in registry
assert "BundledCosmeticAssets.open(context, cape.assetPath)" in registry
print("All 20 campaign capes and 14 ANI1 internet capes are available in Wardrobe.")
