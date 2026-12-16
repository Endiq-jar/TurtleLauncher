#!/usr/bin/env python3
"""Static guard for the launcher-only 04b_30 font override."""
from pathlib import Path
import re

repo = Path(__file__).resolve().parents[1]
main = repo / "TurtleLauncher/src/main"
java = main / "java"
font = main / "assets/fonts/04b_30.ttf"
assert font.is_file() and font.stat().st_size > 10_000, "bundled 04b_30 asset is missing"

# No per-layout system face can override the mandatory typeface.
for layout in (main / "res/layout").glob("*.xml"):
    text = layout.read_text()
    assert not re.search(r"android:(?:fontFamily|typeface)\s*=", text), \
        f"{layout.name} declares a system font that can override BrandFont"

brand = (java / "com/endiq/turtlelauncher/context/BrandFont.kt").read_text()
assert "Typeface.createFromAsset(context.assets, ASSET_PATH)" in brand
assert "fun newTextView(context: Context)" in brand
assert "fun stampPaint(context: Context, paint: Paint)" in brand
assert "tv.setTypeface(selectedTypeface(context, style), style)" in brand
assert "selectedTypeface" in brand and "AllSettings.fontFamily" in brand
assert '"brand"' in brand, "bundled brand face must remain the default"
assert "Typeface.SANS_SERIF" not in brand, "brand-font load failure must not silently fall back"

inflater = (java / "com/endiq/turtlelauncher/ui/miuix/MiuixViewInflater.kt").read_text()
assert "override fun createTextView" in inflater, "plain <TextView> tags must be stamped"
assert "BrandFont.stampTextView(context, view)" in inflater

lifecycle = (java / "com/endiq/turtlelauncher/context/BrandFontLifecycleCallbacks.kt").read_text()
assert "onFragmentViewCreated" in lifecycle and "BrandFont.applyTo" in lifecycle
application = (java / "net/endiq/launcher/TurtleApplication.java").read_text()
assert "BrandFontLifecycleCallbacks" in application

accessibility = (java / "com/endiq/turtlelauncher/context/AccessibilityHelper.kt").read_text()
assert "fun applyFontFamilyOverride(context: Context) = Unit" in accessibility
settings = (java / "com/endiq/turtlelauncher/ui/fragment/settings/AccessibilitySettingsFragment.kt").read_text()
assert "ListSettingsWrapper" not in settings and "fontFamilyLayout" not in settings

# Launcher toasts use their own branded TextView; SDL's toast is intentionally excluded
# because it belongs to the game/SDL runtime, not launcher UI.
for source in java.rglob("*.kt"):
    assert "Toast.makeText(" not in source.read_text(), source
for source in java.rglob("*.java"):
    if "org/libsdl/" in source.as_posix():
        continue
    assert "Toast.makeText(" not in source.read_text(), source
assert "Toast.makeText(" in (java / "org/libsdl/app/SDLActivity.java").read_text()

for source in (
    java / "com/endiq/mcgui/TextProgressBar.java",
    java / "com/endiq/turtlelauncher/feature/turtle/WeeklyPlaytimeChartView.kt",
):
    assert "BrandFont" in source.read_text(), f"canvas text missing brand face: {source.name}"

for source in (*java.rglob("*.kt"), *java.rglob("*.java")):
    if "org/libsdl/" in source.as_posix():
        continue
    text = source.read_text()
    assert "setTypeface(null" not in text, f"{source.name} resets to a system face"
    assert "Typeface.MONOSPACE" not in text, f"{source.name} sets a system monospace face"

print("Brand-font guard passed: 04b_30 remains the launcher default; user font selection and SDL/game toast are wired")
