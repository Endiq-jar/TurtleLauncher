#!/usr/bin/env python3
"""Verify every user-supplied cape texture is bundled and exposed in the cape picker."""
from pathlib import Path
import re
import struct

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "TurtleLauncher/src/main/assets/bundled_capes"
REGISTRY = ROOT / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher/feature/skin/BundledCapeGallery.kt"
PICKER = ROOT / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher/ui/dialog/SkinCapeDialog.kt"

registry = REGISTRY.read_text()
entries = re.findall(r'BundledCape\("([a-z0-9_]+)",\s*"([^"]+)"\)', registry)
assert len(entries) == 19, f"Expected 19 bundled capes, found {len(entries)}"
assert len({cape_id for cape_id, _ in entries}) == len(entries)
for cape_id, title in entries:
    path = ASSETS / f"{cape_id}.png"
    assert path.is_file(), f"Missing texture for {title}: {path.name}"
    data = path.read_bytes()
    assert data[:8] == b"\x89PNG\r\n\x1a\n", f"Invalid PNG: {path.name}"
    width, height = struct.unpack(">II", data[16:24])
    assert width == 64 and height == 32, f"Unexpected cape texture size for {path.name}: {width}x{height}"

picker = PICKER.read_text()
assert "BundledCapeGallery.capes.forEach" in picker
assert "bundledCapeAsset = cape.assetPath" in picker
assert "context.assets.open(item.bundledCapeAsset)" in picker
assert "SkinCapeHistoryStore.recordApplied(mode, destFile, item.label)" in picker
print("All 19 bundled cape textures are registered, shown in the picker, and applied through cape history.")
