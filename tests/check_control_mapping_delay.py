#!/usr/bin/env python3
"""Guard four-slot custom-control mapping serialization and 24 ms spacing."""
from pathlib import Path

root = Path(__file__).resolve().parents[1]
controls = root / "TurtleLauncher/src/main/java/net/endiq/launcher/customcontrols"
button = (controls / "buttons/ControlButton.java").read_text()
data = (controls / "ControlData.java").read_text()
editor = (controls / "handleview/EditControlPopup.java").read_text()

assert data.count("GLFW_KEY_UNKNOWN") >= 5, "ControlData must retain its four initialized mapping slots"
assert "new Spinner[4]" in editor, "the editor must expose four mapping slots"
assert "MULTI_MAPPING_DELAY_MS = 24L" in button
assert "if (mappedCount > 1)" in button
assert "enqueueMappingEvent(keycode, isDown)" in button
assert "postDelayed(this::dispatchNextMappingEvent, MULTI_MAPPING_DELAY_MS)" in button
assert "keycode != GLFW_KEY_UNKNOWN" in button
assert "mMappingEventQueue.addLast" in button
assert "sendKeyPress(keycode, CallbackBridge.getCurrentMods(), isDown)" in button

# Press and release events must share the queue so a fast tap cannot leave a
# delayed key-down active after its release has already been sent.
send_keys = button.split("public void sendKeyPresses(boolean isDown)", 1)[1].split("private void enqueueMappingEvent", 1)[0]
assert "enqueueMappingEvent(keycode, isDown)" in send_keys

print("Custom-control mapping check passed: four mappings spaced by 24 ms")
