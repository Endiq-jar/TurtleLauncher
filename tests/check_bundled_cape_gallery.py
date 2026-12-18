#!/usr/bin/env python3
"""Verify supplied cape textures can be applied only after their matching reward code is redeemed."""
from pathlib import Path
import json
import re
import struct

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "TurtleLauncher/src/main"
EXPECTED = {
    "skinmc_148953": "SKINMC148953",
    "skinmc_161945": "SKINMC161945",
    "skinmc_166449": "SKINMC166449",
    "skinmc_174360": "SKINMC174360",
    "skinmc_174369": "SKINMC174369",
    "skinmc_174371": "SKINMC174371",
    "skinmc_174625": "SKINMC174625",
    "skinmc_174714": "SKINMC174714",
    "skinmc_174722": "SKINMC174722",
    "skinmc_174724": "SKINMC174724",
    "legacy_22923c6e": "LEGACY22923C6E",
    "aurora_free": "AURORAFREE",
    "community_bd645038": "COMMUNITYBD645038",
    "crafter_twitchcon": "CRAFTERTWITCHCON",
    "millionth_customer": "MILLIONTHCUSTOMER",
    "moonlight_trail": "MOONLIGHTTRAIL",
    "snow_man": "SNOWMAN",
    "black_spade": "BLACKSPADE",
    "warden": "WARDEN",
}

catalog = json.loads((MAIN / "assets/redeem_campaigns.json").read_text())
entries = {entry["cosmeticId"]: entry for entry in catalog if entry["type"] == "cape"}
registry = (MAIN / "java/com/endiq/turtlelauncher/feature/membership/MembershipCapes.kt").read_text()
regular_picker = (MAIN / "java/com/endiq/turtlelauncher/ui/dialog/SkinCapeDialog.kt").read_text()
member_picker = (MAIN / "java/com/endiq/turtlelauncher/ui/dialog/MembershipCapeDialog.kt").read_text()
apply_logic = (MAIN / "java/com/endiq/turtlelauncher/feature/membership/MembershipCapes.kt").read_text()

for cape_id, code in EXPECTED.items():
    entry = entries[cape_id]
    assert entry["code"] == code
    assert entry["rewardId"] == entry["id"]
    assert entry["cosmeticId"] == cape_id
    assert entry["perAccountLimit"] == 1 and entry["enabled"]
    assert f'MembershipCape("{cape_id}"' in registry
    texture = MAIN / "assets/bundled_capes" / f"{cape_id}.png"
    badge = MAIN / "assets/badges" / f"{entry['artId']}.png"
    for path in (texture, badge):
        data = path.read_bytes()
        assert data[:8] == b"\x89PNG\r\n\x1a\n", f"Invalid PNG: {path}"
        assert struct.unpack(">II", data[16:24]) == (64, 32), path.name
    assert badge.read_bytes() == texture.read_bytes()

assert "BundledCapeGallery" not in regular_picker, "unredeemed cape designs must not be offered in the public picker"
assert "MembershipCapes.available(ownedCosmeticIds)" in member_picker
assert "RedeemApi.ownsCosmetic(context.applicationContext, cape.id)" in apply_logic
assert "context.assets.open(cape.assetPath)" in apply_logic
print("All 19 supplied capes are code-gated, registered, and previewed/applied from their reward collection.")
