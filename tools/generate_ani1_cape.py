#!/usr/bin/env python3
"""Generate the ANI1 sky-blue turtle cape: 60 smooth 1024px frames plus game-compatible atlases."""
from __future__ import annotations

import math
import zipfile
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter, ImageChops

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "TurtleLauncher/src/main/assets"
CAPE_ZIP = ASSETS / "bundled_capes.zip"
BADGE_ZIP = ASSETS / "badges.zip"
MASTER = ASSETS / "ani1_cape_hd.png"
SIZE = 1024
FRAME_COUNT = 60


def cubic(points, steps=44):
    (x0, y0), (x1, y1), (x2, y2), (x3, y3) = points
    result = []
    for i in range(steps + 1):
        t = i / steps
        u = 1 - t
        result.append((
            2 * (u**3*x0 + 3*u*u*t*x1 + 3*u*t*t*x2 + t**3*x3),
            2 * (u**3*y0 + 3*u*u*t*y1 + 3*u*t*t*y2 + t**3*y3),
        ))
    return result


def turtle_mark() -> Image.Image:
    """Smooth, flat front-view turtle mark with a truly transparent background."""
    s = 2
    im = Image.new("RGBA", (SIZE*s, SIZE*s), (0, 0, 0, 0))
    d = ImageDraw.Draw(im, "RGBA")
    box = lambda r: tuple(round(v*s) for v in r)
    dark = (17, 61, 57, 255)
    green = (70, 174, 106, 255)
    lime = (148, 226, 145, 255)
    mint = (190, 244, 185, 255)
    # Side feet and rear feet sit behind the shell/head; no perspective or extrusion.
    for r in ((205, 443, 365, 566), (659, 443, 819, 566),
              (298, 598, 418, 710), (606, 598, 726, 710)):
        d.ellipse(box(r), fill=dark)
        d.ellipse(box((r[0]+9, r[1]+9, r[2]-9, r[3]-9)), fill=green)
    d.rounded_rectangle(box((386, 536, 638, 790)), radius=75*s, fill=dark)
    d.rounded_rectangle(box((397, 547, 627, 779)), radius=65*s, fill=lime)
    # Broad smooth shell and simple symmetrical plate seams.
    d.ellipse(box((230, 245, 794, 610)), fill=dark)
    d.ellipse(box((244, 259, 780, 596)), fill=green)
    d.arc(box((264, 278, 760, 578)), 190, 350, fill=mint, width=12*s)
    seam = (30, 112, 85, 225)
    d.line([(512*s, 282*s), (512*s, 570*s)], fill=seam, width=8*s)
    d.arc(box((285, 312, 512, 552)), 190, 350, fill=seam, width=8*s)
    d.arc(box((512, 312, 739, 552)), 190, 350, fill=seam, width=8*s)
    d.arc(box((305, 398, 512, 588)), 12, 168, fill=seam, width=8*s)
    d.arc(box((512, 398, 719, 588)), 12, 168, fill=seam, width=8*s)
    # Friendly, readable front face.
    for x in (466, 558):
        d.ellipse(box((x-17, 655-17, x+17, 655+17)), fill=dark)
        d.ellipse(box((x-6, 647, x+2, 655)), fill=(250, 255, 236, 255))
    d.arc(box((484, 676, 540, 715)), 14, 166, fill=(37, 117, 81, 255), width=6*s)
    return im.resize((SIZE, SIZE), Image.Resampling.LANCZOS)


def cape_mask() -> Image.Image:
    s = 2
    segments = [
        ((282, 116), (382, 132), (640, 132), (742, 116)),
        ((742, 116), (800, 145), (823, 197), (816, 254)),
        ((816, 254), (806, 486), (835, 725), (862, 839)),
        ((862, 839), (810, 904), (690, 938), (512, 944)),
        ((512, 944), (334, 938), (214, 904), (162, 839)),
        ((162, 839), (189, 725), (218, 486), (208, 254)),
        ((208, 254), (201, 197), (224, 145), (282, 116)),
    ]
    path = []
    for seg in segments:
        part = cubic(seg)
        path.extend(part if not path else part[1:])
    hi = Image.new("L", (SIZE*s, SIZE*s), 0)
    ImageDraw.Draw(hi).polygon(path, fill=255)
    return hi.resize((SIZE, SIZE), Image.Resampling.LANCZOS)


def build_cape_base(mark: Image.Image) -> tuple[Image.Image, Image.Image]:
    mask = cape_mask()
    # Sky-blue satin gradient inside the cape; the surrounding canvas stays transparent.
    horiz = Image.new("RGB", (SIZE, 1))
    hp = horiz.load()
    for x in range(SIZE):
        center = 1 - abs(x - SIZE/2)/(SIZE/2)
        hp[x, 0] = (int(33 + 24*center), int(151 + 55*center), int(211 + 38*center))
    horiz = horiz.resize((SIZE, SIZE))
    vert = Image.new("RGB", (1, SIZE))
    vp = vert.load()
    for y in range(SIZE):
        t = y/(SIZE-1)
        vp[0, y] = (int(39 - 8*t), int(169 - 37*t), int(225 - 18*t))
    fabric = Image.blend(horiz, vert.resize((SIZE, SIZE)), .47).convert("RGBA")
    fabric.putalpha(mask)

    # Soft textile folds and flowing sea-glass lines, clipped to the cape silhouette.
    folds = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    fd = ImageDraw.Draw(folds, "RGBA")
    for index, curve in enumerate((
        [(262, 170), (305, 365), (273, 650), (226, 826)],
        [(354, 150), (396, 400), (364, 680), (330, 884)],
        [(670, 150), (628, 400), (660, 680), (694, 884)],
        [(762, 170), (719, 365), (751, 650), (798, 826)],
    )):
        pts = [(x/2, y/2) for x, y in cubic(curve, 48)]
        fd.line(pts, fill=(219, 250, 255, 36 if index % 2 else 50), width=5 if index % 2 else 10, joint="curve")
    for curve in (
        [(255, 340), (350, 280), (420, 300), (482, 362)],
        [(542, 362), (620, 300), (690, 280), (770, 340)],
        [(255, 735), (370, 800), (650, 800), (770, 735)],
    ):
        pts = [(x/2, y/2) for x, y in cubic(curve, 48)]
        fd.line(pts, fill=(226, 255, 255, 74), width=3, joint="curve")
    folds = folds.filter(ImageFilter.GaussianBlur(7))
    folds.putalpha(ImageChops.multiply(folds.getchannel("A"), mask))
    fabric.alpha_composite(folds)

    # Fine pale-cyan piping around the cape edge.
    path = []
    segments = [
        ((282, 116), (382, 132), (640, 132), (742, 116)),
        ((742, 116), (800, 145), (823, 197), (816, 254)),
        ((816, 254), (806, 486), (835, 725), (862, 839)),
        ((862, 839), (810, 904), (690, 938), (512, 944)),
        ((512, 944), (334, 938), (214, 904), (162, 839)),
        ((162, 839), (189, 725), (218, 486), (208, 254)),
        ((208, 254), (201, 197), (224, 145), (282, 116)),
    ]
    for seg in segments:
        part = cubic(seg)
        path.extend(part if not path else part[1:])
    edge_hi = Image.new("RGBA", (SIZE*2, SIZE*2), (0, 0, 0, 0))
    ImageDraw.Draw(edge_hi).line(path, fill=(193, 250, 255, 220), width=5, joint="curve")
    fabric.alpha_composite(edge_hi.resize((SIZE, SIZE), Image.Resampling.LANCZOS))

    # Centered turtle mark with no tile, ring, or background plate.
    mark_layer = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    mark = mark.resize((460, 460), Image.Resampling.LANCZOS)
    mark_layer.alpha_composite(mark, (282, 282))
    fabric.alpha_composite(mark_layer)
    return fabric, mask


def hd_frame(base: Image.Image, mask: Image.Image, frame: int) -> Image.Image:
    image = base.copy()
    phase = frame / FRAME_COUNT
    # A soft moving sky-glint sweeps down the fabric and is clipped to its silhouette.
    sheen = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    d = ImageDraw.Draw(sheen, "RGBA")
    y = int(90 + phase * 900)
    d.line((200, y+180, 840, y-100), fill=(242, 255, 255, 78), width=42)
    d.line((230, y+177, 820, y-82), fill=(255, 255, 255, 100), width=8)
    sheen = sheen.filter(ImageFilter.GaussianBlur(18))
    sheen.putalpha(ImageChops.multiply(sheen.getchannel("A"), mask))
    image.alpha_composite(sheen)
    # Three small, smooth glints travel around the shell, keeping the emblem flat and frontal.
    glints = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glints, "RGBA")
    for j in range(3):
        angle = phase * math.tau + j * math.tau / 3
        x = 512 + math.cos(angle) * 215
        yy = 510 + math.sin(angle) * 180
        r = 7 + 2 * math.sin(angle * 2)
        gd.ellipse((x-r*2, yy-r*2, x+r*2, yy+r*2), fill=(224, 255, 255, 52))
        gd.ellipse((x-r/2, yy-r/2, x+r/2, yy+r/2), fill=(255, 255, 255, 225))
    image.alpha_composite(glints)
    return image


def game_texture(hd: Image.Image) -> Image.Image:
    """Make the standard atlas; Java Open Capes reads its 10x16 region at (1,1)."""
    tile = hd.crop((162, 116, 862, 944)).resize((10, 16), Image.Resampling.LANCZOS)
    sheet = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    sheet.alpha_composite(tile, (1, 1))
    return sheet


def make_badge(mark: Image.Image) -> Image.Image:
    badge = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    d = ImageDraw.Draw(badge, "RGBA")
    d.ellipse((7, 7, 249, 249), fill=(35, 163, 218, 255), outline=(210, 250, 255, 255), width=7)
    icon = mark.resize((204, 204), Image.Resampling.LANCZOS)
    badge.alpha_composite(icon, (26, 26))
    return badge


def main() -> None:
    mark = turtle_mark()
    base, mask = build_cape_base(mark)
    master = hd_frame(base, mask, 59)
    master.save(MASTER, optimize=True)
    temp_capes = CAPE_ZIP.with_suffix(".ani1.tmp.zip")
    with zipfile.ZipFile(CAPE_ZIP) as source, zipfile.ZipFile(temp_capes, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as out:
        for name in source.namelist():
            if name == "ani1_hd.png" or name.startswith("hd_ani1_") or name == "ani1.png" or name.startswith("ani1_frame"):
                continue
            out.writestr(name, source.read(name))
        out.write(MASTER, "ani1_hd.png")
        for i in range(FRAME_COUNT):
            hd = hd_frame(base, mask, i)
            game = game_texture(hd)
            hd_path = ASSETS / f".ani1_hd_{i:02d}.png"
            game_path = ASSETS / f".ani1_game_{i:02d}.png"
            hd.save(hd_path, optimize=True)
            game.save(game_path, optimize=True)
            out.write(hd_path, f"hd_ani1_{i:02d}.png")
            out.write(game_path, "ani1.png" if i == 0 else f"ani1_frame{i}.png")
            hd_path.unlink()
            game_path.unlink()
    temp_capes.replace(CAPE_ZIP)

    badge = make_badge(mark)
    badge_path = ASSETS / ".ani1_badge.png"
    badge.save(badge_path, optimize=True)
    temp_badges = BADGE_ZIP.with_suffix(".ani1.tmp.zip")
    with zipfile.ZipFile(BADGE_ZIP) as source, zipfile.ZipFile(temp_badges, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as out:
        for name in source.namelist():
            if name == "ani1.png":
                continue
            out.writestr(name, source.read(name))
        out.write(badge_path, "ani1.png")
    temp_badges.replace(BADGE_ZIP)
    badge_path.unlink()
    print(f"Generated ANI1: {FRAME_COUNT} 1024x1024 HD frames + {FRAME_COUNT} 64x32 game atlases; start 2026-07-11, no end date")


if __name__ == "__main__":
    main()
