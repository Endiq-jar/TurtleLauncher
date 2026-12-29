#!/usr/bin/env python3
"""Regression checks for the free, low-overhead Liquid Glass launcher theme."""
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "TurtleLauncher/src/main"
NS = {"android": "http://schemas.android.com/apk/res/android"}

arrays = ET.parse(MAIN / "res/values/headings_array.xml").getroot()
values = next(node for node in arrays.findall("string-array")
              if node.attrib.get("name") == "launcher_theme_values")
assert [item.text for item in values.findall("item")][3] == "liquid_glass"

manager = (MAIN / "java/com/endiq/turtlelauncher/context/LauncherThemeManager.kt").read_text()
assert 'Preset("liquid_glass", "Liquid Glass"' in manager
assert 'setOf("system", "light", "dark", "liquid_glass")' in manager
assert '"liquid_glass" to R.drawable.theme_bg_liquid_glass' in manager
assert "themeWallpaperResources[preset.key]" in manager
assert "LiquidGlassSurfaceDrawable" in manager
assert "Build.VERSION.SDK_INT >= 33 && !lowRam" in manager
assert "backgroundView.setRenderEffect(null)" in manager
assert "RenderEffect.createBlurEffect" not in manager
assert 'ColorDrawable(Color.TRANSPARENT)' in manager and "backgroundView.alpha = 1f" in manager
assert "oldPrimary = presets.map { it.textPrimary }.toSet()" in manager
assert "bg.color?.defaultColor?.let(roleMap::get)" in manager
assert '"category"' in manager
assert (MAIN / "res/drawable-nodpi/theme_bg_liquid_glass.webp").is_file()
lifecycle = (MAIN / "java/com/endiq/turtlelauncher/context/BrandFontLifecycleCallbacks.kt").read_text()
assert "LauncherThemeManager.applyToView(view, revealHostWallpaper)" in lifecycle

glass = (MAIN / "java/com/endiq/turtlelauncher/context/LiquidGlassSurfaceDrawable.kt").read_text()
assert "android.graphics.RuntimeShader(SOURCE)" in glass
assert "@RequiresApi(33)" in glass
assert "canvas.isHardwareAccelerated" in glass
assert "if (!drewShader)" in glass  # Static Canvas fallback for older / software-rendered devices.
assert 'state.contains(android.R.attr.state_pressed)' in glass
assert 'setFloatUniform("touch", hotspotX, hotspotY)' in glass
assert "smoothstep" in glass and "cornerRadius" in glass
assert "SensorManager" not in glass  # No background sensor listener or battery drain.

print("Liquid Glass is free, has a bundled backdrop, and uses a guarded AGSL/fallback surface renderer.")
