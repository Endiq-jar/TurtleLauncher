#!/usr/bin/env python3
"""Build the ANN1VERSARY launcher-theme wallpaper and reward badge from its source art."""
from __future__ import annotations

from io import BytesIO
from pathlib import Path
import zipfile

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "tools/source_artwork/anniversary_theme_source.png"
ASSETS = ROOT / "TurtleLauncher/src/main/assets"
WALLPAPER = ROOT / "TurtleLauncher/src/main/res/drawable-nodpi/theme_bg_reward_anniversary.webp"


def main() -> None:
    source = Image.open(SOURCE).convert("RGB")
    # The generated source is 2:3; retain its quiet upper-center wreath in the wallpaper.
    source.save(WALLPAPER, "WEBP", quality=88, method=6)

    width, height = source.size
    side = min(width, height)
    center_x, center_y = width // 2, int(height * .31)
    left = max(0, min(width - side, center_x - side // 2))
    top = max(0, min(height - side, center_y - side // 2))
    badge = source.crop((left, top, left + side, top + side)).resize((512, 512), Image.Resampling.LANCZOS)
    badge_bytes = BytesIO()
    badge.save(badge_bytes, format="PNG", optimize=True)

    archive = ASSETS / "badges.zip"
    temp = archive.with_suffix(".tmp.zip")
    removed = {"yt_hollow_violet.png", "turtle_launcher_turtle_logo.png", "theme_anniversary.png"}
    with zipfile.ZipFile(archive) as existing, zipfile.ZipFile(
        temp, "w", zipfile.ZIP_DEFLATED, compresslevel=9,
    ) as rebuilt:
        for name in existing.namelist():
            if name not in removed:
                rebuilt.writestr(name, existing.read(name))
        rebuilt.writestr("theme_anniversary.png", badge_bytes.getvalue())
    temp.replace(archive)

    capes = ASSETS / "bundled_capes.zip"
    capes_temp = capes.with_suffix(".tmp.zip")
    with zipfile.ZipFile(capes) as existing, zipfile.ZipFile(
        capes_temp, "w", zipfile.ZIP_DEFLATED, compresslevel=9,
    ) as rebuilt:
        for name in existing.namelist():
            if name.startswith("yt_hollow_violet") or name.startswith("promo_yt_hollow_violet_"):
                continue
            rebuilt.writestr(name, existing.read(name))
    capes_temp.replace(capes)
    print(f"Wrote anniversary wallpaper and reward art; removed Hollow Violet assets from {ASSETS}.")


if __name__ == "__main__":
    main()
