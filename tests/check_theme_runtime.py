#!/usr/bin/env python3
"""Regression checks for live launcher palette and extraction-onboarding wiring."""
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "TurtleLauncher/src/main"
ANDROID = "{http://schemas.android.com/apk/res/android}"

manager = (MAIN / "java/com/endiq/turtlelauncher/context/LauncherThemeManager.kt").read_text()
backgrounds = (MAIN / "java/com/endiq/turtlelauncher/feature/background/BackgroundManager.kt").read_text()
lifecycle = (MAIN / "java/com/endiq/turtlelauncher/context/BrandFontLifecycleCallbacks.kt").read_text()
miuix = (MAIN / "java/com/endiq/turtlelauncher/ui/miuix/MiuixTheme.kt").read_text()
assert "backgroundView.alpha = 1f" in manager
assert "backgroundView.alpha = if (imageId != 0)" not in manager
assert "themeWallpaperResources[preset.key]" in manager
assert "R.drawable.theme_bg_dark" in manager and "R.drawable.theme_bg_light" in manager
assert "R.id.launcher_theme_wallpaper_drawable" in manager
assert "backgroundView.background = ThemeBackdropDrawable(preset)" in manager
assert "LauncherThemeManager.applyToView(backgroundView.rootView)" in backgrounds
assert "LauncherThemeManager.applyToView(it)" in lifecycle
assert "LauncherThemeManager.applyToView(view, revealHostWallpaper)" in lifecycle
assert "findViewById<android.view.View>(com.endiq.turtlelauncher.R.id.background_view)" in lifecycle
assert "fun applyToView(view: View, revealHostWallpaper: Boolean = false)" in manager
assert "if (revealHostWallpaper || (preset.key == \"liquid_glass\" && hasWallpaperView))" in manager
assert "ColorDrawable(Color.TRANSPARENT)" in manager
launcher_layout = ET.parse(MAIN / "res/layout/activity_launcher.xml").getroot()
launcher_ids = [node.attrib.get(ANDROID + "id", "") for node in launcher_layout.iter()]
assert launcher_ids.index("@+id/background_view") < launcher_ids.index("@+id/container_fragment"), \
    "launcher wallpaper must be drawn below every fragment screen"
assert "fun colors(context: Context?): MiuixColorScheme" in miuix
for token in ("primaryText", "secondaryText", "accents", "highlights", "surfaces", "backgrounds", "borders"):
    assert f"val {token} = colorResources" in manager
assert "progressTintList = ColorStateList.valueOf(preset.accent)" in manager
assert "buttonTintList = ColorStateList.valueOf(preset.accent)" in manager

splash = ET.parse(MAIN / "res/layout/activity_splash.xml").getroot()
ids = {node.attrib.get(ANDROID + "id", "") for node in splash.iter()}
for id_name in ("splash_root", "onboarding_steps", "onboarding_art_card", "extraction_orbit",
                "extraction_status", "extraction_progress", "setup_percent", "setup_progress_count",
                "recycler_view", "start_button", "setup_note"):
    assert f"@+id/{id_name}" in ids, f"missing redesigned onboarding control: {id_name}"
activity = (MAIN / "java/com/endiq/turtlelauncher/ui/activity/SplashActivity.kt").read_text()
adapter = (MAIN / "java/com/endiq/turtlelauncher/ui/activity/InstallableAdapter.kt").read_text()
assert "LauncherThemeManager.applyToView(binding.root)" in activity
assert "setProgressListener" in activity and "setProgressListener" in adapter
assert "binding.extractionOrbit.setProgress" in activity
assert "splash_onboarding_status_working" in activity
assert "singleFilesTaskStarted" in activity and "onSingleFilesReady()" in activity
assert "onComponentTasksCompleted()" in activity
orbit = (MAIN / "java/com/endiq/turtlelauncher/ui/activity/ExtractionOrbitView.kt").read_text()
assert "LauncherThemeManager.current(context)" in orbit and "canvas.drawArc" in orbit

props = (ROOT / "TurtleLauncher/gradle.properties").read_text()
assert "launcher_version_name=5" in props
assert "launcher_version_code=500000" in props
print("Theme runtime and v5 extraction onboarding checks passed.")
