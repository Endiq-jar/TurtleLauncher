#!/usr/bin/env python3
"""Guard the account wardrobe badge equip path and compact account actions."""
from pathlib import Path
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
assert 'activity.assets.open("badges/$artId.png")' in wardrobe
assert "EquippedBadgeStore.set(activity, account, rewardId)" in wardrobe
assert "wardrobe_badges_equipped" in wardrobe
assert "TurtleToast.make" in wardrobe and "Toast.makeText(" not in wardrobe
assert "onBadgeEquipped?.invoke()" in wardrobe
account_fragment = (MAIN / "java/com/endiq/turtlelauncher/ui/fragment/AccountFragment.kt").read_text()
assert "onBadgeEquipped = { updateAccountDetail() }" in account_fragment
assert 'detailBadge.setImageBitmap(BitmapFactory.decodeStream(stream))' in account_fragment
assert "EquippedBadgeStore.get(requireContext(), account)" in account_fragment
assert "editor.commit()" in store and 'return "account_$digest"' in store

account_detail = ET.parse(MAIN / "res/layout/view_account_detail.xml").getroot()
ns = {"android": "http://schemas.android.com/apk/res/android"}
play = account_detail.find(".//*[@android:id='@+id/detail_play']", ns)
actions = account_detail.find(".//*[@android:id='@+id/action_row']", ns)
assert play is not None and play.attrib["{http://schemas.android.com/apk/res/android}layout_width"] == "match_parent"
assert actions is not None and actions.attrib["{http://schemas.android.com/apk/res/android}orientation"] == "vertical"
strings = ET.parse(MAIN / "res/values/strings.xml").getroot()
assert any(s.attrib.get("name") == "wardrobe_badges" for s in strings.findall("string"))
print("Wardrobe badge collection/equip persistence and full-width account action buttons passed.")
