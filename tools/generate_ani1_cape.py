#!/usr/bin/env python3
"""Generate ANI1 from the official logo head: transparent previews + vanilla cape atlases."""
from __future__ import annotations

import math
import zipfile
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "TurtleLauncher/src/main/assets"
CAPE_ZIP = ASSETS / "bundled_capes.zip"
BADGE_ZIP = ASSETS / "badges.zip"
LOGO = ASSETS / "turtle_launcher_turtle_logo.png"
MASTER = ASSETS / "ani1_cape_hd.png"
SIZE = 1024
FRAME_COUNT = 60
# The logo's isolated, front-facing head (the body, shell, and legs are excluded).
HEAD_BOX = (184, 256, 328, 376)
LOGO_GREEN = (139, 218, 121, 255)
LOGO_WHITE = (235, 255, 217, 255)
ATLAS_SIZE = (64, 32)
CAPE_FRONT = (1, 1, 10, 16)  # vanilla cape UV: front face, 10 x 16 texels


def gaze_offset(frame: int) -> tuple[int, int]:
    """A slow, looped glance animation. This is texture animation, not player tracking."""
    phase = math.tau * frame / FRAME_COUNT
    return round(4 * math.sin(phase)), round(3 * math.sin(phase + math.pi / 2))


def official_head(frame: int) -> Image.Image:
    """Extract the original logo head and shift only its two white eye highlights."""
    logo = Image.open(LOGO).convert("RGBA")
    head = logo.crop(HEAD_BOX)
    logo.close()
    dx, dy = gaze_offset(frame)
    source_pixels = head.load()
    # In the supplied logo, each white eye highlight is a 4x5 pixel block. Restore
    # those pixels to the face green, then place the blocks inside their dark sockets.
    eyes = ((31, 55), (103, 55))
    for x0, y0 in eyes:
        for y in range(y0, y0 + 5):
            for x in range(x0, x0 + 4):
                source_pixels[x, y] = LOGO_GREEN
    for x0, y0 in eyes:
        for y in range(y0 + dy, y0 + dy + 5):
            for x in range(x0 + dx, x0 + dx + 4):
                if 0 <= x < head.width and 0 <= y < head.height:
                    source_pixels[x, y] = LOGO_WHITE
    return head


def hd_frame(frame: int) -> Image.Image:
    """Crisp, head-only 1024px preview with a fully transparent canvas."""
    head = official_head(frame)
    # Preserve the source pixel-art character while making the expression legible.
    head = head.resize((920, round(920 * head.height / head.width)), Image.Resampling.NEAREST)
    canvas = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    canvas.alpha_composite(head, ((SIZE - head.width) // 2, (SIZE - head.height) // 2))
    head.close()
    return canvas


def game_texture(frame: int) -> Image.Image:
    """A valid 64x32 vanilla cape UV atlas; head artwork is on the front face only."""
    head = official_head(frame)
    # The native front face is only 10x16. Use nearest-neighbour sampling so the
    # official pixel-art palette and silhouette remain clean in the game texture.
    face = head.resize((10, 10), Image.Resampling.NEAREST)
    head.close()
    dx, dy = gaze_offset(frame)
    # Keep pupils readable at Minecraft's 10x16 cape-face resolution: enlarge the
    # logo's two square eye sockets to 3x3 texels and move one bright pupil in each.
    draw = ImageDraw.Draw(face)
    dark = (19, 38, 35, 255)
    green = LOGO_GREEN
    white = LOGO_WHITE
    eye_xs = (1, 6)
    for left in eye_xs:
        draw.rectangle((left, 3, left + 2, 5), fill=dark)
        draw.rectangle((left + 1, 4, left + 1, 4), fill=green)
        px = left + 1 + max(-1, min(1, round(dx / 4)))
        py = 4 + max(-1, min(1, round(dy / 3)))
        draw.point((px, py), fill=white)
    atlas = Image.new("RGBA", ATLAS_SIZE, (0, 0, 0, 0))
    # Center the extracted head vertically on the cape's front UV island. Empty
    # pixels around it remain transparent, including every other UV island.
    atlas.alpha_composite(face, (1, 4))
    face.close()
    return atlas


def make_badge(frame: int = 0) -> Image.Image:
    badge = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    head = official_head(frame)
    head = head.resize((220, round(220 * head.height / head.width)), Image.Resampling.NEAREST)
    badge.alpha_composite(head, ((256 - head.width) // 2, (256 - head.height) // 2))
    head.close()
    return badge


def replace_zip_assets(source_path: Path, output_path: Path, replacements: dict[str, Path], prefixes: tuple[str, ...]) -> None:
    temp = output_path.with_suffix(output_path.suffix + ".ani1.tmp")
    with zipfile.ZipFile(source_path) as source, zipfile.ZipFile(temp, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as out:
        for name in source.namelist():
            if name in replacements or name.startswith(prefixes):
                continue
            out.writestr(name, source.read(name))
        for name, path in replacements.items():
            out.write(path, name)
    temp.replace(output_path)


def main() -> None:
    master = hd_frame(0)
    master.save(MASTER, optimize=True)
    temporary: list[Path] = []
    cape_replacements: dict[str, Path] = {"ani1_hd.png": MASTER}
    for i in range(FRAME_COUNT):
        hd_path = ASSETS / f".ani1_hd_{i:02d}.png"
        game_path = ASSETS / f".ani1_game_{i:02d}.png"
        hd_frame(i).save(hd_path, optimize=True)
        game_texture(i).save(game_path, optimize=True)
        temporary.extend((hd_path, game_path))
        cape_replacements[f"hd_ani1_{i:02d}.png"] = hd_path
        cape_replacements["ani1.png" if i == 0 else f"ani1_frame{i}.png"] = game_path
    replace_zip_assets(CAPE_ZIP, CAPE_ZIP, cape_replacements, ("hd_ani1_", "ani1_frame"))
    for path in temporary:
        path.unlink()

    badge_path = ASSETS / ".ani1_badge.png"
    make_badge().save(badge_path, optimize=True)
    replace_zip_assets(BADGE_ZIP, BADGE_ZIP, {"ani1.png": badge_path}, ())
    badge_path.unlink()
    print(f"Generated ANI1: official logo head, transparent 1024px preview, {FRAME_COUNT} 64x32 vanilla cape atlases")
    print("The eye loop is animated texture art; it does not track a live player's position.")


if __name__ == "__main__":
    main()
