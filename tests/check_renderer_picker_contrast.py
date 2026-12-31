#!/usr/bin/env python3
"""Regression guard for readable, palette-aware settings choice dialogs."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
source = (
    ROOT
    / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher/ui/fragment/settings/wrapper/ListSettingsWrapper.kt"
).read_text()

assert "ContextThemeWrapper(context, R.style.CustomAlertDialogTheme)" in source
assert "ArrayAdapter<String>(" in source
assert "android.R.layout.select_dialog_singlechoice" in source
assert "setTextColor(colors.onSurface)" in source
assert "checkMarkTintList = android.content.res.ColorStateList.valueOf(colors.primary)" in source
assert "setBackgroundColor(colors.background)" in source
assert "fillColor = colors.background" in source

print("Renderer/settings picker rows and surface use matching readable palette colors")
