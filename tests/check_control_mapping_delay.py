#!/usr/bin/env python3
"""Guard four-slot custom-control macro taps at 24 ms intervals."""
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
assert "if (isDown) enqueueMappingTapSequence();" in button
assert "keycode == GLFW_KEY_UNKNOWN" in button
assert "sendKeyPress(keycode, CallbackBridge.getCurrentMods(), isDown)" in button

sequence = button.split("private void enqueueMappingTapSequence()", 1)[1].split("private void enqueueMappingEvent", 1)[0]
assert "for (int keycode : mProperties.keycodes)" in sequence
assert "enqueueMappingEvent(keycode, true, MULTI_MAPPING_DELAY_MS)" in sequence
assert "enqueueMappingEvent(keycode, false, 0L)" in sequence

dispatch = button.split("private void dispatchNextMappingEvent()", 1)[1].split("private void dispatchMappingEvent", 1)[0]
assert "postDelayed(this::dispatchNextMappingEvent, event.delayAfterMs)" in dispatch
assert "mMappingHandler.post(this::dispatchNextMappingEvent)" in dispatch

# A button-up must not queue releases ahead of taps that have not fired yet.
send_keys = button.split("public void sendKeyPresses(boolean isDown)", 1)[1].split("private void enqueueMappingTapSequence", 1)[0]
assert "if (isDown) enqueueMappingTapSequence();" in send_keys
assert "enqueueMappingEvent(keycode, false" not in send_keys

print("Custom-control mapping check passed: up to four tap pulses spaced by 24 ms")
