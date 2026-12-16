#!/usr/bin/env python3
"""Ensure fresh and existing installs have usable TurtleLauncher touch controls."""
import json
from pathlib import Path

repo = Path(__file__).resolve().parents[1]
assets = repo / "TurtleLauncher/src/main/assets"
copy_source = (repo / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher/utils/CopyDefaultFromAssets.kt").read_text()
main_activity = (repo / "TurtleLauncher/src/main/java/net/endiq/launcher/MainActivity.java").read_text()

# Seed the default independently of the directory state, without replacing custom user layouts.
assert 'Tools.copyAssetFile(context, "default.json", PathManager.DIR_CTRLMAP_PATH, false)' in copy_source
assert '"Survival.json"' in copy_source
assert "checkDirectoryEmpty" not in copy_source

layout = json.loads((assets / "default.json").read_text())
assert layout["mControlInfoDataList"]["author"] == "Turtle Officials"
buttons = layout["mControlDataList"]
keycodes = {code for button in buttons for code in button.get("keycodes", [])}
assert {87, 65, 83, 68, 32, -3, -4}.issubset(keycodes), "default needs WASD, jump, break and place controls"
assert all(button.get("displayInGame") for button in buttons), "gameplay controls should be available in-game"

# Reattaching the Activity must not flip a user's control visibility off.
assert "boolean shouldShowControls = !mControlsInitialized || binding.mainControlLayout.areControlVisible()" in main_activity
assert "binding.mainControlLayout.setControlVisible(shouldShowControls)" in main_activity
assert "binding.mainControlLayout.toggleControlVisible()" not in main_activity

print("Default Turtle touch controls passed: seeded non-destructively and shown idempotently on game attach")
