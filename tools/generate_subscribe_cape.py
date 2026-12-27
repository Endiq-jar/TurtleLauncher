#!/usr/bin/env python3
"""Build the 60-frame Hollow Violet cape and launcher promo animation.

Requires Pillow. The game cape's 10x16 usable pixels follow Open Capes' documented format;
HD 512px promotional frames are bundled alongside it for the in-launcher presentation.
"""
from __future__ import annotations

import math
import zipfile
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter, ImageChops

ROOT = Path(__file__).resolve().parents[1]
ASSET_DIR = ROOT / "TurtleLauncher/src/main/assets"
ARCHIVE = ASSET_DIR / "bundled_capes.zip"
HERO = ASSET_DIR / "subscribe_cape_sorcerer.png"
ICON = ROOT / "TurtleLauncher/src/main/res/drawable/ic_turtle_full.webp"
FRAMES = 60


def radial_glow(size: int, color: tuple[int, int, int], radius: float) -> Image.Image:
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    px = img.load()
    center = (size - 1) / 2
    for y in range(size):
        for x in range(size):
            dist = math.hypot(x - center, y - center) / max(1, radius)
            alpha = int(220 * max(0.0, 1.0 - dist) ** 2)
            if alpha:
                px[x, y] = (*color, alpha)
    return img


def promo_frame(base: Image.Image, icon: Image.Image, frame: int) -> Image.Image:
    im = base.copy().convert("RGBA")
    draw = ImageDraw.Draw(im, "RGBA")
    t = frame / (FRAMES - 1)
    cx, cy = 258, 227
    # Orbiting blue and red energy awaken, merge, and become a purple sphere.
    if frame < 31:
        phase = frame / 30
        orbit = 72 * (1 - 0.72 * phase)
        angle = frame * 0.42
        for color, offset in [((75, 150, 255), 0), ((255, 64, 91), math.pi)]:
            a = angle + offset
            x = cx + math.cos(a) * orbit
            y = cy + math.sin(a) * orbit * 0.58
            r = 8 + int(phase * 16)
            glow = radial_glow(r * 5, color, r * 2.5)
            im.alpha_composite(glow, (int(x - glow.width / 2), int(y - glow.height / 2)))
            ImageDraw.Draw(im, "RGBA").ellipse((x-r, y-r, x+r, y+r), fill=(*color, 225))
        if frame > 13:
            r = 7 + (frame - 13) * 1.3
            glow = radial_glow(int(r * 5), (178, 83, 255), r * 2.5)
            im.alpha_composite(glow, (int(cx-glow.width/2), int(cy-glow.height/2)))
            ImageDraw.Draw(im, "RGBA").ellipse((cx-r, cy-r, cx+r, cy+r), fill=(217, 154, 255, 245))
    # Dense purple ring forms behind the launched sphere.
    if 17 <= frame <= 57:
        d = ImageDraw.Draw(im, "RGBA")
        pulse = 1 + 0.09 * math.sin(frame * 0.8)
        rx, ry = 100 * pulse, 65 * pulse
        for k in range(5):
            alpha = max(28, 150 - k * 23)
            d.ellipse((cx-rx-k*4, cy-ry-k*3, cx+rx+k*4, cy+ry+k*3), outline=(177, 67, 255, alpha), width=4)
        for j in range(20):
            a = j * math.tau / 20 + frame * 0.09
            x = cx + math.cos(a) * rx
            y = cy + math.sin(a) * ry
            r = 2 + j % 3
            d.ellipse((x-r,y-r,x+r,y+r),fill=(218,178,255,190))
    # Attack launches toward camera: projectile expands and trails toward its origin.
    if 29 <= frame <= 45:
        p = (frame - 29) / 16
        r = 16 + p * 150
        ox = cx - p * 74
        oy = cy - p * 54
        d = ImageDraw.Draw(im, "RGBA")
        for k in range(9):
            d.line((ox-k*6, oy+k*3, cx, cy), fill=(146, 48, 255, max(12, 90-k*8)), width=4+k//3)
        glow = radial_glow(int(r*2.6), (185, 94, 255), r*1.3)
        im.alpha_composite(glow, (int(cx-r*1.3), int(cy-r*1.3)))
        ImageDraw.Draw(im, "RGBA").ellipse((cx-r,cy-r,cx+r,cy+r),fill=(223,190,255,190),outline=(255,239,255,255),width=5)
    # The release briefly washes the entire screen violet-white.
    if 42 <= frame <= 49:
        fade = 1 - abs(frame - 45.5) / 4.5
        if fade > 0:
            wash = Image.new("RGBA", im.size, (144, 44, 255, int(208 * fade)))
            im = Image.alpha_composite(im, wash)
    # After the flash the Turtle mark appears inside the collapsing vortex.
    if 48 <= frame <= 57:
        strength = min(1.0, (frame - 47) / 3, (58 - frame) / 4)
        if strength > 0:
            icon_size = 92 + int(20 * math.sin(frame * 0.4))
            mark = icon.copy().convert("RGBA").resize((icon_size, icon_size), Image.Resampling.LANCZOS)
            alpha = mark.getchannel("A").point(lambda a: int(a * strength))
            mark.putalpha(alpha)
            halo = Image.new("RGBA", (icon_size+46, icon_size+46), (0,0,0,0))
            ImageDraw.Draw(halo).ellipse((2,2,icon_size+44,icon_size+44), fill=(141,62,255,int(110*strength)))
            halo = halo.filter(ImageFilter.GaussianBlur(15))
            im.alpha_composite(halo, (cx-icon_size//2-23,cy-icon_size//2-23))
            im.alpha_composite(mark, (cx-icon_size//2,cy-icon_size//2))
    # Sparks disperse and the cape palette settles into the final logo treatment.
    if frame >= 50:
        d = ImageDraw.Draw(im, "RGBA")
        scatter = (frame - 49) / 10
        for j in range(36):
            seed = j * 17 + frame * 3
            angle = j * 2.399 + frame * 0.055
            distance = (j % 11 + 6) * scatter * 5
            x = cx + math.cos(angle) * distance
            y = cy + math.sin(angle) * distance
            r = 1 + (j % 3)
            d.ellipse((x-r,y-r,x+r,y+r),fill=(202,154,255,max(20,180-int(scatter*40))))
    # Use a subtle, consistent vignette while preserving the generated anime art.
    if frame in (0, 59):
        d = ImageDraw.Draw(im, "RGBA")
        d.rectangle((0,0,511,511), outline=(119,55,205,85), width=5)
    return im.convert("RGB")


def cape_texture(frame: int) -> Image.Image:
    # Render a crisp 10x16 Open Capes frame, then place it in a standard 64x64 cape template.
    tile = Image.new("RGBA", (10, 16), (14, 11, 38, 255))
    p = tile.load()
    for y in range(16):
        for x in range(10):
            # Deep indigo woven base with flowing violet filaments.
            wave = (x * 2 + y + frame // 5) % 9
            p[x,y] = (17 + wave*2, 11 + wave, 45 + wave*7, 255)
    if frame < 13:
        for color, offset in [((54,157,255,255),0),((255,65,99,255),math.pi)]:
            angle = frame * .38 + offset
            x = round(4.5 + math.cos(angle)*3.0)
            y = round(7.0 + math.sin(angle)*4.5)
            for dy in range(-1,2):
                for dx in range(-1,2):
                    if 0 <= x+dx < 10 and 0 <= y+dy < 16:
                        p[x+dx,y+dy] = color
    if 9 <= frame < 37:
        phase = min(1,(frame-9)/19)
        cx = 5
        cy = min(13, 5 + max(0,frame-27)//2)
        rad = min(3,1+int(phase*2))
        for y in range(16):
            for x in range(10):
                d=math.hypot(x-cx,y-cy)
                if d <= rad+0.3:
                    p[x,y] = (212,151,255,255) if d < rad*.45 else (128,59,237,255)
    # Flash, moving projectile, collapsing halo, and then a recognizable turtle-shell mark.
    if 37 <= frame <= 45:
        v = frame - 37
        for y in range(16):
            for x in range(10):
                p[x,y] = (min(255,112+v*17), min(255,42+v*14), 255,255)
    if 46 <= frame <= 54:
        cx, cy = 5, 8
        for y in range(16):
            for x in range(10):
                if abs(math.hypot(x-cx,y-cy)-((55-frame)*.45+1.2)) < .8:
                    p[x,y] = (196,118,255,255)
        # Shell/turtle emblem: shell body plus tiny head and feet.
        for x,y,c in [(4,6,(99,241,197,255)),(5,6,(99,241,197,255)),
                      (3,7,(99,241,197,255)),(4,7,(161,255,218,255)),(5,7,(99,241,197,255)),(6,7,(99,241,197,255)),
                      (3,8,(99,241,197,255)),(4,8,(63,190,161,255)),(5,8,(99,241,197,255)),(6,8,(99,241,197,255)),
                      (4,9,(63,190,161,255)),(5,9,(63,190,161,255)),(7,7,(190,255,222,255))]:
            p[x,y]=c
    # final stable glowing insignia with fading sparks
    if frame >= 55:
        for y in range(4,12):
            p[2,y]=(69,29,119,255)
            p[7,y]=(69,29,119,255)
        for x in range(2,8):
            p[x,4]=(84,39,145,255)
            p[x,11]=(84,39,145,255)
    sheet = Image.new("RGBA",(64,64),(0,0,0,0))
    # Open Capes crop region (x=1,y=1,10x16), plus a larger, clear backside preview panel.
    sheet.alpha_composite(tile,(1,1))
    back = tile.resize((20,32),Image.Resampling.NEAREST)
    sheet.alpha_composite(back,(22,1))
    return sheet


def main() -> None:
    base_image = Image.open(HERO).convert("RGB").resize((512,512),Image.Resampling.LANCZOS)
    icon = Image.open(ICON).convert("RGBA")
    badge_archive = ASSET_DIR / "badges.zip"
    badge_source = promo_frame(base_image, icon, 53).crop((148, 117, 368, 337)).resize((256,256),Image.Resampling.LANCZOS)
    badge_mask = Image.new("L", (256,256), 0)
    ImageDraw.Draw(badge_mask).ellipse((5,5,251,251), fill=255)
    badge_source.putalpha(badge_mask)
    badge_source.save(ASSET_DIR / ".yt_hollow_violet_badge.png", optimize=True)
    badge_temp = badge_archive.with_suffix(".tmp.zip")
    with zipfile.ZipFile(badge_archive) as original, zipfile.ZipFile(badge_temp,"w",zipfile.ZIP_DEFLATED,compresslevel=9) as out:
        for name in original.namelist():
            if name != "yt_hollow_violet.png": out.writestr(name, original.read(name))
        out.write(ASSET_DIR / ".yt_hollow_violet_badge.png", "yt_hollow_violet.png")
    badge_temp.replace(badge_archive)
    (ASSET_DIR / ".yt_hollow_violet_badge.png").unlink()
    temp = ARCHIVE.with_suffix(".tmp.zip")
    with zipfile.ZipFile(ARCHIVE) as original, zipfile.ZipFile(temp,"w",zipfile.ZIP_DEFLATED,compresslevel=9) as out:
        for name in original.namelist():
            if name.startswith("yt_hollow_violet") or name.startswith("promo_yt_hollow_violet_"):
                continue
            out.writestr(name,original.read(name))
        for i in range(FRAMES):
            promo_frame(base_image,icon,i).save(ASSET_DIR/f".promo_{i:02d}.png",optimize=True)
            cape_texture(i).save(ASSET_DIR/f".cape_{i:02d}.png",optimize=True)
            promo_path=ASSET_DIR/f".promo_{i:02d}.png"
            cape_path=ASSET_DIR/f".cape_{i:02d}.png"
            out.write(promo_path,f"promo_yt_hollow_violet_{i:02d}.png")
            out.write(cape_path,"yt_hollow_violet.png" if i==0 else f"yt_hollow_violet_frame{i}.png")
            promo_path.unlink(); cape_path.unlink()
    temp.replace(ARCHIVE)
    print(f"Wrote {FRAMES} promotional frames and {FRAMES} cape frames to {ARCHIVE} ({ARCHIVE.stat().st_size:,} bytes)")

if __name__ == "__main__":
    main()
