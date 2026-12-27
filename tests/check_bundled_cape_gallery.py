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
}

catalog = json.loads((MAIN / "assets/redeem_campaigns.json").read_text())
assert len(catalog) == 61, "Cape additions must use a campaign in the shared reward catalog"
by_code = {entry["code"].upper(): entry for entry in catalog}
registry = (MAIN / "java/com/endiq/turtlelauncher/feature/membership/MembershipCapes.kt").read_text()
registered_capes = re.findall(r'MembershipCape\("([^"]+)",\s*"([^"]+)"', registry)
assert len(registered_capes) == 34
assert len({cape_id for cape_id, _ in registered_capes}) == 34
assert len({title for _, title in registered_capes}) == 34, "cape display names must be unique"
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

assert len(all_capes) == 19
assert "BundledCapeGallery" not in regular_picker, "new textures must not be freely selectable before redeeming"
assert "MembershipCapes.available(localOwned)" in member_picker
assert 'id = "yt_hollow_violet"' in registry and "frameCount = 60" in registry
assert "YouTubeCapeEntitlement.owns(activity)" in member_picker
assert "RedeemApi.collection(context.applicationContext, selectedAccount)" in registry
assert 'it.type.equals("cape", ignoreCase = true) && it.cosmeticId == cape.unlockCosmeticId' in registry
assert "BundledCosmeticAssets.open(context, cape.assetPath)" in registry
print("All 19 supplied capes use their existing cape campaigns; added theme campaigns do not change cape gating.")
