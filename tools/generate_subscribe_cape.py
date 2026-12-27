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
HERO = ASSET_DIR / "subscribe_cape_turtle_vortex.png"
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
    """One beat in a character-free, Turtle Launcher-branded energy sequence."""
    im = base.copy().convert("RGBA")
    t = frame / (FRAMES - 1)
    cx, cy = 256, 256
    draw = ImageDraw.Draw(im, "RGBA")

    # 0-15: awakening. Blue and red plasma sparks orbit inward as the violet aura swells.
    if frame <= 21:
        phase = min(1.0, frame / 21.0)
        orbit = 118 - 68 * phase
        for color, offset in [((61, 153, 255), 0.0), ((255, 55, 105), math.pi)]:
            angle = frame * 0.43 + offset
            for trail in range(5):
                a = angle - trail * 0.12
                x = cx + math.cos(a) * (orbit + trail * 4)
                y = cy + math.sin(a) * (orbit * 0.70 + trail * 3)
                r = max(2, 8 - trail)
                glow = radial_glow(r * 7, color, r * 3.5)
                im.alpha_composite(glow, (int(x-glow.width/2), int(y-glow.height/2)))
                ImageDraw.Draw(im, "RGBA").ellipse((x-r,y-r,x+r,y+r), fill=(*color, 225-trail*25))
        aura_r = int(42 + 48 * phase)
        aura = radial_glow(aura_r * 4, (142, 43, 255), aura_r * 2)
        im.alpha_composite(aura, (cx-aura.width//2, cy-aura.height//2))
        draw = ImageDraw.Draw(im, "RGBA")
        for j in range(14):
            a = j * math.tau / 14 + frame * .17
            r = 50 + (j % 4) * 9
            x, y = cx + math.cos(a)*r, cy + math.sin(a)*r
            draw.ellipse((x-2,y-2,x+2,y+2), fill=(224,182,255,180))

    # 16-38: Hollow Violet forms. The luminous vortex grows into a huge ring BEHIND the logo.
    if 15 <= frame <= 49:
        if frame < 35:
            grow = (frame - 15) / 20
            collapse = 1.0
        else:
            grow = 1.0
            collapse = max(0.025, (57 - frame) / 22)
        pulse = 1 + .035 * math.sin(frame * .8)
        rx = (60 + 104 * grow) * collapse * pulse
        ry = (44 + 78 * grow) * collapse * pulse
        d = ImageDraw.Draw(im, "RGBA")
        # Multi-layered vortex rims; the center stays clear for the official Turtle mark.
        for k in range(9):
            inset = k * 5
            alpha = max(10, int((158-k*13) * collapse))
            d.ellipse((cx-rx-inset, cy-ry-inset*.72, cx+rx+inset, cy+ry+inset*.72),
                      outline=(168,65,255,alpha), width=max(2,6-k//2))
        # Counter-rotating sparks make the ring read as a collapsing spiral, not a static halo.
        for j in range(36):
            a = j * math.tau / 36 + frame * (.13 if j % 2 else -.095)
            x = cx + math.cos(a) * rx
            y = cy + math.sin(a) * ry
            r = 2 + (j % 3)
            d.ellipse((x-r,y-r,x+r,y+r), fill=(221,184,255,max(16,int(220*collapse))))

    # 34-44: release. A bright projectile rushes forward with a long tapered violet trail.
    if 34 <= frame <= 44:
        p = (frame - 34) / 10
        radius = 15 + 91 * p
        d = ImageDraw.Draw(im, "RGBA")
        # Several tapered rays converge behind the expanding sphere toward the camera.
        for k in range(13):
            spread = k - 6
            tail_x = cx - 135 - p*26
            tail_y = cy + spread * (5 + p*2)
            d.line((tail_x,tail_y,cx,cy), fill=(144,52,255,max(14,130-abs(spread)*15)), width=2+max(0,4-abs(spread)//2))
        glow = radial_glow(int(radius*3.5), (179,78,255), radius*1.75)
        im.alpha_composite(glow, (int(cx-radius*1.75),int(cy-radius*1.75)))
        d=ImageDraw.Draw(im,"RGBA")
        d.ellipse((cx-radius,cy-radius,cx+radius,cy+radius), fill=(219,178,255,190), outline=(255,244,255,255), width=5)
        d.ellipse((cx-radius*.55,cy-radius*.55,cx+radius*.55,cy+radius*.55), fill=(248,232,255,225))

    # 42-47: a short violet-white release flash, with no character or silhouette.
    if 42 <= frame <= 47:
        fade = max(0, 1 - abs(frame - 44.5) / 3.5)
        if fade:
            im = Image.alpha_composite(im, Image.new("RGBA", im.size, (172,82,255,int(188*fade))))

    # 46-59: the actual launcher turtle emblem resolves, sharp and large, as the vortex collapses.
    # The logo remains on the final held frames while the residual sparks drift away.
    if frame >= 46:
        strength = min(1.0, (frame - 45) / 3.0)
        icon_size = 190 + int(8 * math.sin(frame * .34))
        mark = icon.convert("RGBA").resize((icon_size,icon_size),Image.Resampling.LANCZOS)
        mark.putalpha(mark.getchannel("A").point(lambda a: int(a*strength)))
        halo = Image.new("RGBA",(icon_size+92,icon_size+92),(0,0,0,0))
        hd=ImageDraw.Draw(halo,"RGBA")
        hd.ellipse((8,8,icon_size+84,icon_size+84),fill=(137,50,255,int(100*strength)),outline=(202,145,255,int(170*strength)),width=5)
        halo=halo.filter(ImageFilter.GaussianBlur(20))
        im.alpha_composite(halo,(cx-icon_size//2-46,cy-icon_size//2-46))
        im.alpha_composite(mark,(cx-icon_size//2,cy-icon_size//2))

    # 49-59: the outer vortex contracts, motes scatter, then settle into a calm branded finish.
    if frame >= 49:
        scatter=(frame-48)/11
        d=ImageDraw.Draw(im,"RGBA")
        for j in range(54):
            angle=j*2.399 + frame*.037
            distance=(j%13+4)*scatter*5.2
            x=cx+math.cos(angle)*distance
            y=cy+math.sin(angle)*distance
            radius=1+(j%3)
            alpha=max(12,190-int(scatter*130))
            d.ellipse((x-radius,y-radius,x+radius,y+radius),fill=(210,164,255,alpha))
        # A stable twin-violet crest around the Turtle icon on the held end frame.
        if frame >= 56:
            pulse=1+0.025*math.sin(frame*.9)
            d.ellipse((cx-104*pulse,cy-104*pulse,cx+104*pulse,cy+104*pulse),
                      outline=(173,101,255,95),width=3)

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
    # Release flash, then a collapsing vortex around a Turtle Launcher turtle crest.
    if 37 <= frame <= 45:
        v = frame - 37
        for y in range(16):
            for x in range(10):
                p[x,y] = (min(255,112+v*17), min(255,42+v*14), 255,255)
    if frame >= 46:
        if frame >= 55:
            # The cape settles into a stable violet weave with a persistent glow and crest.
            for y in range(16):
                for x in range(10):
                    wave=(x*2+y)%6
                    p[x,y]=(18+wave*2,10+wave,48+wave*7,255)
            for x,y in [(1,3),(8,3),(1,12),(8,12),(0,7),(9,8)]:
                p[x,y]=(115,58,214,255)
        # A small purple vortex ring contracts through frame 54, then becomes the final halo.
        cx,cy=5,8
        radius=4.2 if frame>=55 else max(1.0,(55-frame)*.43)
        for y in range(16):
            for x in range(10):
                distance=math.hypot(x-cx,y-cy)
                if abs(distance-radius)<.75:
                    p[x,y]=(198,128,255,255) if frame<55 else (132,72,224,255)
        # Pixel-art Turtle Launcher mark: domed shell, right-facing head, feet and dark outline.
        outline=[(3,5),(4,4),(5,4),(6,5),(7,6),(8,6),(9,7),(8,8),(7,8),
                 (6,9),(3,9),(2,8),(2,6),(3,5),(3,10),(6,10)]
        for x,y in outline:
            if 0<=x<10 and 0<=y<16: p[x,y]=(12,18,37,255)
        for x,y in [(3,5),(4,5),(5,5),(6,5),(3,6),(4,6),(5,6),(6,6),
                    (3,7),(4,7),(5,7),(6,7),(3,8),(4,8),(5,8),(6,8),
                    (7,6),(8,7),(7,8),(3,10),(6,10)]:
            p[x,y]=(102,211,150,255)
        # Shell panel glint and a crisp eye keep the tiny emblem readable at cape scale.
        for x,y in [(4,5),(5,6),(4,7)]: p[x,y]=(177,255,198,255)
        p[8,6]=(8,15,30,255)
        if frame >= 55:
            # Stable cape border and four violet corner sparks on all final held frames.
            for x in range(1,9):
                p[x,2]=(87,47,151,255); p[x,13]=(87,47,151,255)
            for y in range(2,14):
                p[1,y]=(87,47,151,255); p[8,y]=(87,47,151,255)
            for x,y in [(2,3),(7,3),(2,12),(7,12)]: p[x,y]=(201,155,255,255)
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
