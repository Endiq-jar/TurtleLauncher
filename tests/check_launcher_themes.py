#!/usr/bin/env python3
"""Keep the reward-inspired launcher themes selectable and wired to illustrated backdrops."""
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "TurtleLauncher/src/main"
NS = {"android": "http://schemas.android.com/apk/res/android"}

arrays = ET.parse(MAIN / "res/values/headings_array.xml").getroot()
def values(name):
    node = next(item for item in arrays.findall("string-array") if item.attrib.get("name") == name)
    return [item.text for item in node.findall("item")]

names = values("launcher_theme_names")
theme_values = values("launcher_theme_values")
expected = [
    "reward_blood_moon", "reward_halloween_king", "reward_christmas",
    "reward_solar_turtle", "reward_nine_powers", "reward_evil_slayer",
    "reward_festival_of_lights", "reward_sea_guardian", "reward_final_countdown",
    "reward_anniversary",
]
assert len(names) == len(theme_values) == 14
assert theme_values[4:] == expected
assert theme_values[3] == "liquid_glass"
assert len(set(theme_values)) == len(theme_values)

manager = (MAIN / "java/com/endiq/turtlelauncher/context/LauncherThemeManager.kt").read_text()
all_theme_keys = ["system", "light", "dark", "liquid_glass", *expected]
for key in all_theme_keys:
    assert f'Preset("{key}"' in manager, f"Missing palette for {key}"
assert manager.count("Motif.") >= 9
assert "ThemeBackdropDrawable(preset)" in manager
for key in ["dark", "light", "liquid_glass", *expected]:
    assert f'"{key}" to R.drawable.theme_bg_{key}' in manager, \
        f"Wallpaper for {key} must be statically referenced so release shrinking retains it"
    assert (MAIN / "res/drawable-nodpi" / f"theme_bg_{key}.webp").is_file(), f"Missing illustrated backdrop for {key}"
assert "view.resources.getIdentifier(" not in manager, "Theme backdrops must not rely on shrinker-invisible dynamic resource names"
assert "R.id.launcher_theme_wallpaper_drawable" in manager
assert 'findOptionalView(view, "crash_card")?.background = surfaceDrawable(preset, density, 0.90f, view.context)' in manager
assert "applyTextAndIconPalette(view, preset)" in manager
assert "R.id.play_button" in manager and "R.id.home_top_bar" in manager
assert "LauncherThemeManager.current(context)" in (MAIN / "java/com/endiq/turtlelauncher/ui/miuix/MiuixTheme.kt").read_text()

home_layout = ET.parse(MAIN / "res/layout/fragment_launcher.xml").getroot()
main_panel = home_layout.find(".//*[@android:id='@+id/launcher_main_panel']", NS)
assert main_panel is not None
assert main_panel.attrib.get("{http://schemas.android.com/apk/res/android}background") == "@android:color/transparent"

lifecycle = (MAIN / "java/com/endiq/turtlelauncher/context/BrandFontLifecycleCallbacks.kt").read_text()
assert "LauncherThemeManager.applyToView(view, revealHostWallpaper)" in lifecycle
assert ".setRequiresReboot()" in (MAIN / "java/com/endiq/turtlelauncher/ui/fragment/settings/LauncherSettingsFragment.kt").read_text()

strings = ET.parse(MAIN / "res/values/strings.xml").getroot()
string_names = {item.attrib.get("name") for item in strings.findall("string")}
for key in ("liquid_glass", "blood_moon", "halloween_king", "christmas", "solar_turtle", "nine_powers",
            "evil_slayer", "festival_of_lights", "sea_guardian", "final_countdown", "anniversary"):
    assert f"setting_launcher_theme_{key}" in string_names

settings_layout = ET.parse(MAIN / "res/layout/settings_fragment_launcher.xml").getroot()
assert settings_layout.find(".//*[@android:id='@+id/launcherTheme_summary']", NS) is not None
print("All 14 launcher palettes are selectable, wired to illustrated backgrounds, and applied to UI colors.")
