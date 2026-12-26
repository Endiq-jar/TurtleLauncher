#!/usr/bin/env python3
"""Protect 48dp minimum heights for commonly used social actions."""
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
LAYOUTS = ROOT / "TurtleLauncher/src/main/res/layout"
A = "{http://schemas.android.com/apk/res/android}"


def assert_height(layout_name, view_ids, attribute="layout_height"):
    root = ET.parse(LAYOUTS / layout_name).getroot()
    views = {
        node.get(A + "id", "").removeprefix("@+id/"): node
        for node in root.iter()
    }
    for view_id in view_ids:
        assert view_id in views, f"{layout_name}: missing @{view_id}"
        assert views[view_id].get(A + attribute) == "48dp", (
            f"{layout_name}: @{view_id} must have {attribute}=48dp"
        )


assert_height("fragment_friends.xml", (
    "add_friend_button", "refresh_button", "create_party_button", "join_party_button",
    "voice_join_button", "leave_voice_button", "mute_button", "deafen_button",
    "ptt_button", "noise_button", "link_channel_button", "unlink_channel_button",
))
assert_height("fragment_friends.xml", ("add_friend_input", "party_code_input"))
assert_height("fragment_social_conversation.xml", ("send_button", "message_input"))
assert_height("item_social_request.xml", ("accept_button", "reject_button"))
# The send button explicitly disables the theme's default minimum, so guard its override too.
conversation = ET.parse(LAYOUTS / "fragment_social_conversation.xml").getroot()
send = next(node for node in conversation.iter() if node.get(A + "id") == "@+id/send_button")
assert send.get(A + "minHeight") == "48dp"
message_input = next(node for node in conversation.iter()
                     if node.get(A + "id") == "@+id/message_input")
assert message_input.get(A + "layout_height") == "48dp"
print("15 social action buttons and the conversation composer meet 48dp minimum height.")
