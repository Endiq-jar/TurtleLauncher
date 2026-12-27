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
LOGO = ASSET_DIR / "turtle_launcher_voxel_3d_logo.png"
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


def build_voxel_logo() -> Image.Image:
    """Draw an isolated, transparent 3D voxel turtle mark (no app tile/background)."""
    size=512
    art=Image.new("RGBA",(size,size),(0,0,0,0))
    front=ImageDraw.Draw(art,"RGBA")
    cell=28
    depth=8
    left=58
    base_y=346
    shell_rows={5:range(5,7),4:range(4,8),3:range(3,9),2:range(2,10),1:range(2,10)}
    voxels=[]
    for z,xs in shell_rows.items():
        for x in xs: voxels.append((x,z,"shell"))
    for x in range(2,11): voxels.append((x,0,"body"))
    for x in range(3,10): voxels.append((x,-1,"body"))
    for x in range(10,13):
        for z in (1,2): voxels.append((x,z,"head"))
    voxels += [(1,1,"body"),(3,-2,"leg"),(4,-2,"leg"),(8,-2,"leg"),(9,-2,"leg")]

    def palette(kind: str,x: int,z: int):
        if kind=="shell":
            if z==5: return (153,239,111,255)
            if (x+z)%4==0: return (117,210,80,255)
            return (85,175,63,255)
        if kind=="head": return (132,220,117,255)
        if kind=="leg": return (93,183,95,255)
        return (75,151,77,255)

    # Extruded rear layers first, then front blocks. Each cube has individually lit faces.
    for layer in (2,1,0):
        shift_x=layer*depth
        shift_y=-layer*depth
        for x,z,kind in sorted(voxels,key=lambda v:(v[1],v[0])):
            px=left+x*cell+shift_x
            py=base_y-z*cell+shift_y
            r,g,b,a=palette(kind,x,z)
            outline=(18,31,35,255)
            top=(min(255,r+50),min(255,g+55),min(255,b+35),255)
            side=(max(0,r-35),max(0,g-40),max(0,b-25),255)
            # Right-hand side and top polygons give each pixel block real cube depth.
            front.polygon([(px+cell,py+2),(px+cell+depth,py-depth+2),
                           (px+cell+depth,py+cell-depth),(px+cell,py+cell)],fill=side,outline=outline)
            front.polygon([(px+2,py+2),(px+depth+2,py-depth+2),
                           (px+cell+depth-2,py-depth+2),(px+cell-2,py+2)],fill=top,outline=outline)
            front.rectangle((px+2,py+2,px+cell-2,py+cell-2),fill=(r,g,b,a),outline=outline,width=2)
            # Block-facet accents resemble bright Minecraft grass/specular pixels.
            if kind=="shell" and (x+z)%3==0:
                front.rectangle((px+6,py+6,px+cell//2,py+10),fill=(190,255,150,210))

    # Shell plates are distinct green voxels; a black square eye defines the right-facing head.
    eye_x=left+12*cell+6
    eye_y=base_y-2*cell+7
    front.rectangle((eye_x,eye_y,eye_x+8,eye_y+8),fill=(15,29,34,255))
    front.rectangle((eye_x+1,eye_y+1,eye_x+3,eye_y+3),fill=(226,255,214,255))

    # Purple rim glow is alpha-only around the silhouette; no tile or backdrop is added.
    alpha=art.getchannel("A")
    glow_mask=alpha.filter(ImageFilter.GaussianBlur(5))
    glow=Image.new("RGBA",art.size,(159,68,255,0))
    glow.putalpha(glow_mask.point(lambda value:int(value*.14)))
    result=Image.new("RGBA",art.size,(0,0,0,0))
    result.alpha_composite(glow)
    result.alpha_composite(art)
    return result


def energy_sphere(diameter: int, phase: float) -> Image.Image:
    """Create a shaded, glossy 3D violet plasma sphere with a hot core."""
    diameter=max(16,diameter)
    image=Image.new("RGBA",(diameter,diameter),(0,0,0,0))
    pixels=image.load()
    center=(diameter-1)/2
    radius=diameter*.47
    for y in range(diameter):
        ny=(y-center)/radius
        for x in range(diameter):
            nx=(x-center)/radius
            r2=nx*nx+ny*ny
            if r2>1.0: continue
            z=math.sqrt(max(0,1-r2))
            diffuse=max(0,(-.42*nx-.52*ny+.74*z))
            spec=math.exp(-((nx+.36)**2+(ny+.40)**2)/.026)
            core=math.exp(-r2/.19)
            rim=max(0,min(1,(1-math.sqrt(r2))*9))
            pulse=.88+.12*math.sin(phase)
            red=int(min(255,35+70*diffuse+125*spec+105*core*pulse))
            green=int(min(255,10+24*diffuse+118*spec+68*core*pulse))
            blue=int(min(255,112+88*diffuse+130*spec+44*core*pulse))
            alpha=int(255*min(1,rim+.18))
            pixels[x,y]=(red,green,blue,alpha)
    d=ImageDraw.Draw(image,"RGBA")
    d.ellipse((2,2,diameter-3,diameter-3),outline=(220,159,255,220),width=max(2,diameter//40))
    return image


def vortex_layer(frame: int, scale: float) -> Image.Image:
    """Layered spiraling plasma arms, shaded rings and orbiting debris for a 3D vortex."""
    size=512
    crisp=Image.new("RGBA",(size,size),(0,0,0,0))
    d=ImageDraw.Draw(crisp,"RGBA")
    cx,cy=256,256
    phase=frame*.105
    scale=max(.035,scale)
    rx,ry=164*scale,128*scale
    # Three helical bands wind into the singularity; variable widths simulate depth.
    for arm in range(3):
        pts=[]
        for n in range(190):
            u=n/189
            theta=u*math.tau*1.75 + phase + arm*math.tau/3
            r=(14+u*148)*scale
            pts.append((cx+math.cos(theta)*r, cy+math.sin(theta)*r*.76))
        for i in range(len(pts)-1):
            u=i/(len(pts)-1)
            color=((193,94,255),(99,49,224),(236,190,255))[arm]
            alpha=int((48+142*u)*min(1,scale*2.3))
            width=max(2,int((3+7*u)*min(1,scale*2)))
            d.line((pts[i],pts[i+1]),fill=(*color,alpha),width=width)
    # Sculpted outer lip and inner event-horizon rim.
    d.ellipse((cx-rx,cy-ry,cx+rx,cy+ry),outline=(121,54,245,int(145*min(1,scale*2))),width=max(2,int(10*scale)))
    d.ellipse((cx-rx*.70,cy-ry*.70,cx+rx*.70,cy+ry*.70),outline=(215,137,255,int(170*min(1,scale*2))),width=max(2,int(5*scale)))
    glow=crisp.filter(ImageFilter.GaussianBlur(max(2,int(8*scale))))
    glow.alpha_composite(crisp)
    # A deep shaded eye keeps the center visibly hollow behind the logo medallion.
    eye=Image.new("RGBA",(size,size),(0,0,0,0))
    ed=ImageDraw.Draw(eye,"RGBA")
    er=max(2,int(46*scale))
    ed.ellipse((cx-er,cy-er*.74,cx+er,cy+er*.74),fill=(7,5,21,135),outline=(159,82,255,135),width=max(2,int(4*scale)))
    glow.alpha_composite(eye)
    return glow


def turtle_logo_float(icon: Image.Image, frame: int) -> Image.Image:
    """Float the transparent 3D voxel crest; never add a square tile behind it."""
    size=282+int(14*math.sin((frame-46)*.48))
    mark=icon.convert("RGBA").resize((size,size),Image.Resampling.LANCZOS)
    angle=3.2*math.sin((frame-46)*.35)
    return mark.rotate(angle,resample=Image.Resampling.BICUBIC,expand=True)


def promo_frame(base: Image.Image, icon: Image.Image, frame: int) -> Image.Image:
    """Cinematic 60-beat, character-free 3D energy animation around the launcher turtle."""
    cx,cy=256,252
    # Camera recoil during release adds impact to the debris plate.
    shake=0
    if 40 <= frame <= 48:
        shake=int(math.sin(frame*2.5)*(49-frame)*1.35)
    im=base.copy().convert("RGBA")
    if shake:
        im=im.transform(im.size,Image.Transform.AFFINE,(1,0,shake,0,1,-shake//2),resample=Image.Resampling.BICUBIC)
    t=frame/(FRAMES-1)
    draw=ImageDraw.Draw(im,"RGBA")

    # Opening awakening: blue and red plasma meteors spiral inward with volumetric aura.
    if frame <= 21:
        phase=min(1,frame/21)
        orbit=132-82*phase
        for color,offset in [((55,145,255),0),((255,48,96),math.pi)]:
            angle=frame*.47+offset
            for trail in range(7):
                a=angle-trail*.105
                x=cx+math.cos(a)*(orbit+trail*5)
                y=cy+math.sin(a)*(orbit*.72+trail*3)
                r=max(2,9-trail)
                glow=radial_glow(r*8,color,r*4)
                im.alpha_composite(glow,(int(x-glow.width/2),int(y-glow.height/2)))
                ImageDraw.Draw(im,"RGBA").ellipse((x-r,y-r,x+r,y+r),fill=(*color,max(50,235-trail*24)))
        aura=radial_glow(220+int(95*phase),(148,43,255),105+48*phase)
        im.alpha_composite(aura,(cx-aura.width//2,cy-aura.height//2))

    # Purple sparks orbit the growing core.
    d=ImageDraw.Draw(im,"RGBA")
    if frame <= 32:
        for j in range(32):
            a=j*math.tau/32-frame*.14
            r=42+((j*13)%48)*(0.35+frame/45)
            x,y=cx+math.cos(a)*r,cy+math.sin(a)*r*.70
            rad=1+(j%3)
            d.ellipse((x-rad,y-rad,x+rad,y+rad),fill=(224,178,255,210-(j%4)*25))

    # Formation then dramatic collapse: helical vortex grows, rips across frame and contracts.
    if 12 <= frame <= 57:
        if frame < 35:
            v=(frame-12)/23
            scale=.18+1.0*v
        else:
            collapse=max(.025,(57-frame)/22)
            scale=1.18*collapse
        im.alpha_composite(vortex_layer(frame,scale),(0,0))

    # A 3D plasma sphere builds at the core before it launches toward camera.
    if 19 <= frame <= 44:
        if frame < 34:
            radius=18+(frame-19)*2.4
            x=cx+math.sin(frame*.22)*7
        else:
            launch=(frame-34)/10
            radius=54+launch*112
            x=cx+launch*30
        sphere=energy_sphere(int(radius*2.55),frame*.55)
        glow=radial_glow(int(radius*4.2),(177,71,255),radius*2.1)
        im.alpha_composite(glow,(int(x-glow.width/2),int(cy-glow.height/2)))
        im.alpha_composite(sphere,(int(x-sphere.width/2),int(cy-sphere.height/2)))
        # Hot specular flare sweeps over the sphere as it rushes forward.
        d=ImageDraw.Draw(im,"RGBA")
        d.ellipse((x-radius*.45,cy-radius*.55,x-radius*.10,cy-radius*.20),fill=(255,247,255,180))

    # Release: backward shock cone, expanding 3D pressure rings, fractured lightning and debris.
    if 34 <= frame <= 49:
        p=(frame-34)/15
        d=ImageDraw.Draw(im,"RGBA")
        # Receding cone streaks, tapered and independently broken up for anime speed.
        for j in range(22):
            angle=math.tau*j/22+frame*.027
            inner=27+((j*7)%24)
            outer=115+((j*19)%90)
            x1,y1=cx+math.cos(angle)*inner,cy+math.sin(angle)*inner*.75
            x2,y2=cx+math.cos(angle)*outer,cy+math.sin(angle)*outer*.75
            d.line((x1,y1,x2,y2),fill=(172,81,255,max(12,int(135*(1-p*.35)))),width=1+(j%4))
        # Shock ring expands past the frame like a visible hit.
        ring=22+p*320
        d.ellipse((cx-ring,cy-ring*.72,cx+ring,cy+ring*.72),outline=(228,185,255,max(0,int(255*(1-p)))),width=max(2,int(10*(1-p)+2)))
        d.ellipse((cx-ring*.88,cy-ring*.63,cx+ring*.88,cy+ring*.63),outline=(132,54,255,max(0,int(170*(1-p)))),width=max(1,int(5*(1-p)+1)))
        # Jagged branching bolts arc outward from the release point.
        import random
        rng=random.Random(frame*313)
        bolts=Image.new("RGBA",im.size,(0,0,0,0)); bd=ImageDraw.Draw(bolts,"RGBA")
        for j in range(8):
            a=j*math.tau/8+frame*.12
            length=105+int(p*150)
            points=[(cx,cy)]
            for step in range(1,8):
                dist=length*step/8
                jitter=rng.uniform(-13,13)*(1-step/10)
                points.append((cx+math.cos(a)*dist+math.cos(a+math.pi/2)*jitter,
                              cy+math.sin(a)*dist+math.sin(a+math.pi/2)*jitter))
            bd.line(points,fill=(178,93,255,185),width=6,joint="curve")
            bd.line(points,fill=(245,223,255,240),width=2,joint="curve")
        bolts=bolts.filter(ImageFilter.GaussianBlur(2))
        im.alpha_composite(bolts)

    # Full violet-white impact flash, then debris motes blast outward around the logo.
    if 42 <= frame <= 47:
        amount=max(0,1-abs(frame-44.2)/3.1)
        if amount:
            flash=Image.new("RGBA",im.size,(193,128,255,int(198*amount)))
            im=Image.alpha_composite(im,flash)
    if frame >= 47:
        d=ImageDraw.Draw(im,"RGBA")
        scatter=min(1,(frame-46)/12)
        for j in range(62):
            angle=j*2.399+frame*.04
            distance=(j%15+4)*scatter*7
            x,y=cx+math.cos(angle)*distance,cy+math.sin(angle)*distance
            radius=1+(j%4)
            d.ellipse((x-radius,y-radius,x+radius,y+radius),fill=(218,168,255,max(20,210-int(scatter*115))))

    # The isolated voxel turtle logo arrives as a glowing 3D crest as the vortex implodes behind it.
    if frame >= 46:
        progress=min(1,(frame-45)/3)
        medallion=turtle_logo_float(icon,frame)
        shadow=Image.new("RGBA",(medallion.width+90,medallion.height+90),(0,0,0,0))
        sd=ImageDraw.Draw(shadow,"RGBA")
        sd.ellipse((10,22,shadow.width-10,shadow.height-10),fill=(105,32,239,int(145*progress)))
        shadow=shadow.filter(ImageFilter.GaussianBlur(28))
        im.alpha_composite(shadow,(cx-shadow.width//2,cy-shadow.height//2+8))
        medallion.putalpha(medallion.getchannel("A").point(lambda a:int(a*progress)))
        im.alpha_composite(medallion,(cx-medallion.width//2,cy-medallion.height//2))
        if frame >= 56:
            d=ImageDraw.Draw(im,"RGBA")
            pulse=1+.02*math.sin(frame*.9)
            d.ellipse((cx-133*pulse,cy-133*pulse,cx+133*pulse,cy+133*pulse),outline=(203,146,255,170),width=3)
    # A 2x nearest-neighbor pixel grid unifies the scene with Minecraft voxel art.
    return im.convert("RGB").resize((256,256),Image.Resampling.BILINEAR).resize((512,512),Image.Resampling.NEAREST)


def cape_texture(frame: int, logo: Image.Image) -> Image.Image:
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
        # Add the isolated 3D turtle mark with transparent pixels; the cape fabric is not
        # wrapped in a background tile or medallion.
        logo_alpha=logo.getchannel("A")
        bbox=logo_alpha.getbbox()
        mini=logo.crop(bbox).resize((8,8),Image.Resampling.NEAREST)
        if frame < 55:
            fade=min(1,(frame-45)/5)
            mini.putalpha(mini.getchannel("A").point(lambda value:int(value*fade)))
        tile.alpha_composite(mini,(1,4))
        if frame >= 55:
            # A few detached glow pixels finish the stable Minecraft cape design.
            for x,y,color in [(0,3,(190,124,255,255)),(9,4,(130,70,237,255)),
                              (0,12,(130,70,237,255)),(9,11,(190,124,255,255))]:
                p[x,y]=color
    sheet = Image.new("RGBA",(64,64),(0,0,0,0))
    # Open Capes crop region (x=1,y=1,10x16), plus a larger, clear backside preview panel.
    sheet.alpha_composite(tile,(1,1))
    back = tile.resize((20,32),Image.Resampling.NEAREST)
    sheet.alpha_composite(back,(22,1))
    return sheet


def main() -> None:
    base_image = Image.open(HERO).convert("RGB").resize((512,512),Image.Resampling.LANCZOS)
    icon = build_voxel_logo()
    icon.save(LOGO,optimize=True)
    badge_archive = ASSET_DIR / "badges.zip"
    badge_source = promo_frame(base_image, icon, 53).crop((148, 117, 368, 337)).resize((256,256),Image.Resampling.LANCZOS)
    badge_mask = Image.new("L", (256,256), 0)
    ImageDraw.Draw(badge_mask).ellipse((5,5,251,251), fill=255)
    badge_source.putalpha(badge_mask)
    badge_source.save(ASSET_DIR / ".yt_hollow_violet_badge.png", optimize=True)
    badge_temp = badge_archive.with_suffix(".tmp.zip")
    with zipfile.ZipFile(badge_archive) as original, zipfile.ZipFile(badge_temp,"w",zipfile.ZIP_DEFLATED,compresslevel=9) as out:
        for name in original.namelist():
            if name not in ("yt_hollow_violet.png","turtle_launcher_voxel_3d_logo.png"): out.writestr(name, original.read(name))
        out.write(ASSET_DIR / ".yt_hollow_violet_badge.png", "yt_hollow_violet.png")
        out.write(LOGO,"turtle_launcher_voxel_3d_logo.png")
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
            cape_texture(i,icon).save(ASSET_DIR/f".cape_{i:02d}.png",optimize=True)
            promo_path=ASSET_DIR/f".promo_{i:02d}.png"
            cape_path=ASSET_DIR/f".cape_{i:02d}.png"
            out.write(promo_path,f"promo_yt_hollow_violet_{i:02d}.png")
            out.write(cape_path,"yt_hollow_violet.png" if i==0 else f"yt_hollow_violet_frame{i}.png")
            promo_path.unlink(); cape_path.unlink()
    temp.replace(ARCHIVE)
    print(f"Wrote {FRAMES} promotional frames and {FRAMES} cape frames to {ARCHIVE} ({ARCHIVE.stat().st_size:,} bytes)")

if __name__ == "__main__":
    main()
