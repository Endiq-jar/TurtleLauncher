#!/usr/bin/env python3
"""Ensure fresh and existing installs have usable TurtleLauncher touch controls."""
import json
from pathlib import Path

repo = Path(__file__).resolve().parents[1]
assets = repo / "TurtleLauncher/src/main/assets"
copy_source = (repo / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher/utils/CopyDefaultFromAssets.kt").read_text()
main_activity = (repo / "TurtleLauncher/src/main/java/net/endiq/launcher/MainActivity.java").read_text()
horizon_activity = (repo / "TurtleLauncher/src/main/java/dev/horizon/android/HorizonActivity.kt").read_text()
control_layout = (repo / "TurtleLauncher/src/main/java/net/endiq/launcher/customcontrols/ControlLayout.java").read_text()
control_interface = (repo / "TurtleLauncher/src/main/java/net/endiq/launcher/customcontrols/buttons/ControlInterface.java").read_text()
control_joystick = (repo / "TurtleLauncher/src/main/java/net/endiq/launcher/customcontrols/buttons/ControlJoystick.java").read_text()

# Seed the default independently of the directory state, without replacing custom user layouts.
assert 'Tools.copyAssetFile(context, "default.json", PathManager.DIR_CTRLMAP_PATH, false)' in copy_source
assert '"Survival.json"' in copy_source
assert "checkDirectoryEmpty" not in copy_source

layout = json.loads((assets / "default.json").read_text())
assert layout["mControlInfoDataList"]["author"] == "Turtle Officials"
buttons = layout["mControlDataList"]
keycodes = {code for button in buttons for code in button.get("keycodes", [])}
assert {32, -3, -4}.issubset(keycodes), "default needs jump, break and place controls"
assert all(button.get("displayInGame") for button in buttons), "gameplay controls should be available in-game"

# A thumb joystick replaces the cramped four-button WASD cluster and uses the
# existing Turtle control pipeline, so it works for Rust and the Java renderer.
joysticks = layout["mJoystickDataList"]
assert len(joysticks) == 1, "default should provide an on-screen movement joystick"
move = joysticks[0]
assert move["name"] == "MOVE" and not move["absolute"] and not move["forwardLock"]
assert move["displayInGame"] and move["dynamicX"] == "0.035 * ${screen_width}"
assert not {"W", "A", "S", "D"}.intersection(button["name"] for button in buttons), "avoid overlapping joystick and WASD controls"
for keycode in (87, 65, 83, 68):
    assert f"GLFW_KEY_{ {87: 'W', 65: 'A', 83: 'S', 68: 'D'}[keycode] }" in control_joystick
assert "CallbackBridge.sendKeyPress(key, CallbackBridge.getCurrentMods(), isDown)" in control_joystick

# Reattaching the Activity must not flip a user's control visibility off.
assert "boolean shouldShowControls = !mControlsInitialized || binding.mainControlLayout.areControlVisible()" in main_activity
assert "binding.mainControlLayout.setControlVisible(shouldShowControls)" in main_activity
assert "binding.mainControlLayout.toggleControlVisible()" not in main_activity

# Rust host overlays must not disappear when the native engine's grab signal is unavailable.
assert "controls.setHostControlsAlwaysVisible(true)" in horizon_activity
assert "controls.loadLayout(layoutPath)" in horizon_activity
assert "EXTRA_CONTROL_LAYOUT_PATH" in horizon_activity
assert "getStringExtra(EXTRA_CONTROL_LAYOUT_PATH)" in horizon_activity
assert 'LayoutConverter.loadFromAssets(getContext(), "default.json")' in control_layout
assert "return properties.displayInGame || properties.displayInMenu;" in control_layout
assert "shouldShowControl(getProperties(), isGrabbing)" in control_interface
assert "activeProcessor = if (isNativeMouseGrabbed()) inGameTouch else inMenuTouch" in horizon_activity
assert "private fun isNativeMouseGrabbed(): Boolean" in horizon_activity
assert "CallbackBridge.setGrabbingState(grabbed)" in horizon_activity

print("Default Turtle and Rust host touch controls passed: seeded safely, visible in Rust, and input routing retained")
