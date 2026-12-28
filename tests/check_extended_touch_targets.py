#!/usr/bin/env python3
"""Guard minimum touch areas for controller, game-menu, and account navigation controls."""
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
LAYOUTS = ROOT / "TurtleLauncher/src/main/res/layout"
A = "{http://schemas.android.com/apk/res/android}"


def check(layout, ids, attribute="minHeight", value="48dp"):
    root = ET.parse(LAYOUTS / layout).getroot()
    by_id = {node.get(A + "id", "").removeprefix("@+id/"): node
             for node in root.iter()}
    for view_id in ids:
        assert view_id in by_id, f"{layout}: missing {view_id}"
        assert by_id[view_id].get(A + attribute) == value, (
            f"{layout}: {view_id} needs {attribute}={value}"
        )


check("item_controller_mapping.xml", (
    "controller_mapper_key_spinner1", "controller_mapper_key_spinner2",
    "controller_mapper_key_spinner3", "controller_mapper_key_spinner4",
), attribute="layout_height")
check("fragment_controller_remapper.xml", ("gamepad_remapper_mode_spinner",))
check("view_game_menu.xml", (
    "in_game_account_switcher", "tab_btn_debug", "tab_btn_recording",
    "tab_btn_control", "tab_btn_hotbar",
))
check("fragment_friends.xml", ("account_button",))
check("settings_fragment_launcher.xml", (
    "account_switcher_manage_button", "account_switcher_button",
))
check("settings_fragment_hud.xml", ("openScreenshotsGallery_layout",))
check("settings_fragment_recording.xml", ("openRecordingsGallery_layout",))
print("15 controller, game-menu, account, and gallery controls meet 48dp minimum touch height.")
