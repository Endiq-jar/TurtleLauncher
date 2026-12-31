#!/usr/bin/env python3
"""Static regression checks for the bundled LTW renderer integration."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
source_root = ROOT / "TurtleLauncher/src/main"
renderer = (source_root / "java/com/endiq/turtlelauncher/renderer/renderers/LTWRenderer.kt").read_text()
registry = (source_root / "java/com/endiq/turtlelauncher/renderer/Renderers.kt").read_text()
catalog = (source_root / "java/com/endiq/turtlelauncher/renderer/RendererCatalog.kt").read_text()
launch = (source_root / "java/com/endiq/turtlelauncher/launch/LaunchGame.kt").read_text()
manager = (source_root / "java/com/endiq/turtlelauncher/ui/fragment/settings/RendererManagerFragment.kt").read_text()

assert 'const val ID = "ltw"' in renderer
assert 'override fun getRendererLibrary(): String = "libltw.so"' in renderer
assert 'override fun getRendererEGL(): String = "libltw.so"' in renderer
assert 'override fun getNativeRendererId(): String = "opengles"' in renderer
assert "LTWRenderer," in registry
assert "LTWRenderer.ID to Entry(" in catalog
assert "supportsShaderPacks = true" in catalog.split("LTWRenderer.ID to Entry(", 1)[1].split("),", 1)[0]
assert "usesAndroidOpenGlTranslationLayer = true" in catalog.split("LTWRenderer.ID to Entry(", 1)[1].split("),", 1)[0]
assert "LTWRenderer.UNIQUE_ID" in launch, "PowerVR warning must use LTW's actual picker identity"
assert "NGGL4ESRenderer.getUniqueIdentifier()" not in launch
assert '"ltw" in name' in manager, "bundled LTW should suppress the obsolete plugin download card"

for abi in ("arm64-v8a", "armeabi-v7a", "x86", "x86_64"):
    library = source_root / f"jniLibs/{abi}/libltw.so"
    assert library.is_file() and library.stat().st_size > 0, f"Missing LTW native library for {abi}"

print("Bundled LTW renderer integration checks passed")
