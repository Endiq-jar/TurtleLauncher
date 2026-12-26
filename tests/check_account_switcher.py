#!/usr/bin/env python3
"""Check account switching entry points in launcher settings and the in-game menu."""
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "TurtleLauncher/src/main"

settings_layout = ET.parse(MAIN / "res/layout/settings_fragment_launcher.xml").getroot()
in_game_layout = ET.parse(MAIN / "res/layout/view_game_menu.xml").getroot()
settings_ids = {node.attrib.get("{http://schemas.android.com/apk/res/android}id", "") for node in settings_layout.iter()}
ingame_ids = {node.attrib.get("{http://schemas.android.com/apk/res/android}id", "") for node in in_game_layout.iter()}
assert any(value.endswith("/account_switcher_card") for value in settings_ids)
assert any(value.endswith("/account_switcher_button") for value in settings_ids)
assert any(value.endswith("/account_switcher_manage_button") for value in settings_ids)
assert any(value.endswith("/in_game_account_switcher") for value in ingame_ids)
assert any(value.endswith("/in_game_account_name") for value in ingame_ids)

switcher = (MAIN / "java/com/endiq/turtlelauncher/ui/dialog/AccountSwitcherDialog.kt").read_text()
settings = (MAIN / "java/com/endiq/turtlelauncher/ui/fragment/settings/LauncherSettingsFragment.kt").read_text()
activity = (MAIN / "java/net/endiq/launcher/MainActivity.java").read_text()
assert "AccountsManager.reload()" in switcher
assert "AccountsManager.currentAccount = selected" in switcher
assert "next game launch" in switcher
assert "AccountSwitcherSettingsBinder.bind" in settings
assert "AccountSwitcherDialog.show" in activity
assert "refreshInGameAccountSwitcher" in activity
strings = ET.parse(MAIN / "res/values/strings.xml").getroot()
string_names = {item.attrib.get("name") for item in strings.findall("string")}
assert {"account_switcher_title", "account_switcher_description", "account_switcher_selected", "account_manage"} <= string_names
print("Launcher settings and the in-game menu both expose saved-account switching for the next launch.")
