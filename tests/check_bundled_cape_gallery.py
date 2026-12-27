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
    "ANI1": ("ani1", "ani1"),
}

catalog = json.loads((MAIN / "assets/redeem_campaigns.json").read_text())
assert catalog == json.loads((ROOT / "backend/redeem_campaigns.json").read_text()), "offline and backend catalogs must match"
assert len(catalog) == 62, "Cape additions must use a campaign in the shared reward catalog"
ani1_campaign = next(entry for entry in catalog if entry["code"] == "ANI1")
assert ani1_campaign["type"] == "cape" and ani1_campaign["cosmeticId"] == "ani1"
assert ani1_campaign["startDate"] == "2026-07-11" and ani1_campaign["endDate"] is None
by_code = {entry["code"].upper(): entry for entry in catalog}
registry = (MAIN / "java/com/endiq/turtlelauncher/feature/membership/MembershipCapes.kt").read_text()
registered_capes = re.findall(r'MembershipCape\("([^"]+)",\s*"([^"]+)"', registry)
assert len(registered_capes) == 35
assert len({cape_id for cape_id, _ in registered_capes}) == 35
assert len({title for _, title in registered_capes}) == 35, "cape display names must be unique"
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
preview_only = {"ani1_hd.png"} | {f"hd_ani1_{i:02d}.png" for i in range(60)} | {
    f"promo_yt_hollow_violet_{i:02d}.png" for i in range(60)
}
game_cape_textures = [name for name in cape_data if name.endswith(".png") and name not in preview_only]
assert all(struct.unpack(">II", cape_data[name][16:24]) == (64, 32) for name in game_cape_textures), \
    "every bundled game cape frame must use the 64x32 Minecraft UV atlas"
ani1_hd_frames = [f"hd_ani1_{i:02d}.png" for i in range(60)]
assert all(name in cape_data for name in ani1_hd_frames), "ANI1 must include all 60 HD animation frames"
assert struct.unpack(">II", cape_data[ani1_hd_frames[-1]][16:24]) == (1024, 1024)
assert struct.unpack(">II", cape_data["ani1_hd.png"][16:24]) == (1024, 1024)
assert all(struct.unpack(">II", cape_data["ani1.png" if i == 0 else f"ani1_frame{i}.png"][16:24]) == (64, 32) for i in range(60))
ani1_generator = (ROOT / "tools/generate_ani1_cape.py").read_text()
assert 'LOGO = ASSETS / "turtle_launcher_turtle_logo.png"' in ani1_generator
assert "HEAD_BOX = (184, 256, 328, 376)" in ani1_generator
assert "CAPE_FRONT = (1, 1, 10, 16)" in ani1_generator
assert "def gaze_offset(" in ani1_generator and "does not track a live player's position" in ani1_generator
bridge = (MAIN / "java/com/endiq/turtlelauncher/feature/membership/JavaAnimatedCapeBridge.kt").read_text()
assert "bitmap.width == 64 && bitmap.height == 32" in bridge
assert "bitmap.getPixels(pixels, 0, CAPE_WIDTH, 1, 1, CAPE_WIDTH, CAPE_HEIGHT)" in bridge
assert "config/capecreator" in bridge and "design.png" in bridge
assert "bounds.outWidth == 64 && bounds.outHeight == 32" in registry
cape_dialog = (MAIN / "java/com/endiq/turtlelauncher/ui/dialog/SkinCapeDialog.kt").read_text()
assert "private fun recordAppliedTexture" in cape_dialog
assert 'mode == "cape"' in cape_dialog and "Cape images must be standard 64×32" in cape_dialog
skin_server = (MAIN / "java/com/endiq/turtlelauncher/feature/skin/TurtleSkinServer.kt").read_text()
assert "isStandardCapeTexture" in skin_server and "bounds.outWidth == 64 && bounds.outHeight == 32" in skin_server
ani1_doc = (ROOT / "docs/ANI1_CAPE.md").read_text()
assert "standard **64×32 PNG UV atlases**" in ani1_doc
assert "does not actually track or follow a live player" in ani1_doc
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
assert 'id = "yt_hollow_violet"' in registry and "frameCount = 60" in registry
assert "YouTubeCapeEntitlement.owns(activity)" in member_picker
assert "RedeemApi.collection(context.applicationContext, selectedAccount)" in registry
assert 'it.type.equals("cape", ignoreCase = true) && it.cosmeticId == cape.unlockCosmeticId' in registry
assert "BundledCosmeticAssets.open(context, cape.assetPath)" in registry
print("All 20 code capes use the shared reward catalog and are available to Wardrobe.")
