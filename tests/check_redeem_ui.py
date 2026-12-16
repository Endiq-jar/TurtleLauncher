#!/usr/bin/env python3
"""Static wiring checks for the in-Settings redeem experience and guarded API client."""
from pathlib import Path
import json
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "TurtleLauncher/src/main"
ANDROID = "{http://schemas.android.com/apk/res/android}"

strings_root = ET.parse(MAIN / "res/values/strings.xml").getroot()
strings = {node.attrib["name"]: node.text or "" for node in strings_root.findall("string")}
assert strings["redeem_code_hint"] == "Enter your redeem code..."
assert strings["redeem_button"] == "Redeem"
assert strings["redeem_section_description"].strip()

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
assert "binding.redeemCodeButton.setOnClickListener" in fragment
assert "RedeemApi.redeem(code)" in fragment and "RedeemApi.collection()" in fragment
assert "badges/${reward.artId}.png" in fragment
assert 'uri.scheme != "https"' in api
assert '"/v1/redeem"' in api and '"/v1/collection"' in api
assert "AccountsManager.currentAccount" in api
assert "isMicrosoftAccount(account)" in api
assert "SERVICE_NOT_CONFIGURED" in api

catalog = json.loads((ROOT / "backend/redeem_campaigns.json").read_text())
art = MAIN / "assets/badges"
assert len(catalog) == 52 and len({entry["code"].upper() for entry in catalog}) == 52
assert all((art / f"{entry['artId']}.png").is_file() for entry in catalog)
print("Settings redeem UI, HTTPS/account-bound API wiring, and 52 badge assets passed.")
