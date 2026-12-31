#!/usr/bin/env python3
"""Guard the account wardrobe badge equip path and compact account actions."""
from pathlib import Path
import json
import struct
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "TurtleLauncher/src/main"

wardrobe_xml = ET.parse(MAIN / "res/layout/dialog_wardrobe.xml").getroot()
wardrobe_ids = {view.attrib.get("{http://schemas.android.com/apk/res/android}id", "") for view in wardrobe_xml.iter()}
assert any(value.endswith("/wardrobe_badges") for value in wardrobe_ids)

wardrobe = (MAIN / "java/com/endiq/turtlelauncher/ui/dialog/WardrobeDialog.kt").read_text()
store = (MAIN / "java/com/endiq/turtlelauncher/feature/rewards/EquippedBadgeStore.kt").read_text()
assert "binding.wardrobeBadges.setOnClickListener { showBadgePicker() }" in wardrobe
assert 'RedeemApi.collection(activity).filter { it.type.equals("badge", ignoreCase = true) }' in wardrobe
assert 'BundledCosmeticAssets.open(activity, "badges/$artId.png")' in wardrobe
assert "EquippedBadgeStore.set(activity, account, rewardId)" in wardrobe
assert "wardrobe_badges_equipped" in wardrobe
assert "TurtleToast.make" in wardrobe and "Toast.makeText(" not in wardrobe
assert "onBadgeEquipped?.invoke()" in wardrobe
account_fragment = (MAIN / "java/com/endiq/turtlelauncher/ui/fragment/AccountFragment.kt").read_text()
assert account_fragment.count("mAccountAdapter.notifyDataSetChanged()") >= 1
assert "onBadgeEquipped = {" in account_fragment and "updateAccountDetail()" in account_fragment
assert 'detailBadge.setImageBitmap(BitmapFactory.decodeStream(stream))' in account_fragment
assert "EquippedBadgeStore.get(requireContext(), account)" in account_fragment
assert "editor.commit()" in store and 'return "account_$digest"' in store

# Every bundled campaign has an artwork file, and the account list binds the
# equipped reward for that specific account (not only the currently selected one).
catalog = json.loads((MAIN / "assets/redeem_campaigns.json").read_text())
badge_dir = MAIN / "assets/badges"
assert not (MAIN / "assets/badges.zip").exists(), "badge artwork must be individual APK assets"
assert len({item["artId"] for item in catalog}) == len(catalog) == 53
art_ids = {item["artId"] for item in catalog}
art_ids.update(item["bonusReward"]["artId"] for item in catalog if item.get("bonusReward"))
assert {path.stem for path in badge_dir.glob("*.png")} == art_ids
for art_id in art_ids:
    name = f"{art_id}.png"
    data = (badge_dir / name).read_bytes()
    assert data[:8] == bytes.fromhex("89504e470d0a1a0a"), f"Invalid badge PNG: {name}"
    assert struct.unpack(">II", data[16:24]) == (256, 256), f"Unexpected badge dimensions: {name}"

adapter = (MAIN / "java/com/endiq/turtlelauncher/ui/subassembly/account/AccountAdapter.java").read_text()
account_row = ET.parse(MAIN / "res/layout/item_account_manager.xml").getroot()
assert "EquippedBadgeStore.equippedReward(mContext, account)" in adapter
redeem_api = (MAIN / "java/com/endiq/turtlelauncher/feature/rewards/RedeemApi.kt").read_text()
assert 'fun collection(context: Context, account: MinecraftAccount)' in redeem_api
assert 'RedeemApi.collection(context, account)' in store
assert '"badges/" + reward.getArtId() + ".png"' in adapter
assert 'android:id="@+id/equipped_badge"' in (MAIN / "res/layout/item_account_manager.xml").read_text()
assert account_row is not None

home_layout = (MAIN / "res/layout/fragment_launcher.xml").read_text()
home_fragment = (MAIN / "java/net/endiq/launcher/fragments/MainMenuFragment.java").read_text()
assert 'android:id="@+id/top_bar_equipped_badge"' in home_layout
assert home_layout.index("top_bar_minecraft_name") < home_layout.index("top_bar_equipped_badge")
assert "refreshEquippedBadge(account)" in home_fragment
assert "EquippedBadgeStore.equippedReward(requireContext(), account)" in home_fragment
assert 'BundledCosmeticAssets.open(requireContext(), "badges/" + reward.getArtId() + ".png")' in home_fragment
assert "refreshAccountButton();" in home_fragment.split("public void onResume()", 1)[1].split("private void refreshStatistics", 1)[0]

account_detail = ET.parse(MAIN / "res/layout/view_account_detail.xml").getroot()
ns = {"android": "http://schemas.android.com/apk/res/android"}
play = account_detail.find(".//*[@android:id='@+id/detail_play']", ns)
actions = account_detail.find(".//*[@android:id='@+id/action_row']", ns)
assert play is not None and play.attrib["{http://schemas.android.com/apk/res/android}layout_width"] == "match_parent"
assert actions is not None and actions.attrib["{http://schemas.android.com/apk/res/android}orientation"] == "vertical"
strings = ET.parse(MAIN / "res/values/strings.xml").getroot()
assert any(s.attrib.get("name") == "wardrobe_badges" for s in strings.findall("string"))
print("Wardrobe badge collection/equip persistence and full-width account action buttons passed.")
