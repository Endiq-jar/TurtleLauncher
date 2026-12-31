#!/usr/bin/env python3
"""Generate the reward-catalog icons as crisp Minecraft-style pixel-art shields.

Requires Pillow. Artwork is built from chunky geometric pixels (not a sprite sheet) and
written as separate 256x256 transparent PNGs under Android's assets/badges directory.
"""
from __future__ import annotations

import json
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
CATALOG = ROOT / "TurtleLauncher/src/main/assets/redeem_campaigns.json"
OUTPUT = ROOT / "TurtleLauncher/src/main/assets/badges"
SIZE = 64
SCALE = 4

# Raised Minecraft inventory-icon palette. Each campaign selects a palette from its art and
# event identity; the metallic shield rim still communicates rarity consistently.
RIM_BY_RARITY = {
    "COMMON": (157, 172, 179),
    "UNCOMMON": (74, 204, 123),
    "RARE": (83, 171, 255),
    "EPIC": (185, 111, 255),
    "LEGENDARY": (255, 196, 67),
    "MYTHIC": (255, 89, 143),
}


def rgb(hex_color: str) -> tuple[int, int, int]:
    return tuple(bytes.fromhex(hex_color))  # type: ignore[return-value]


def theme_palette(art_id: str, campaign: dict) -> tuple[tuple[int, int, int], ...]:
    identity = f"{art_id} {campaign.get('code', '')} {campaign.get('name', '')}".lower()
    if any(word in identity for word in ("tricolor", "republic", "freedom", "india")):
        return tuple(map(rgb, ("ffad35", "f5f0df", "35bd75", "53baff")))
    if any(word in identity for word in ("christmas", "winter", "snow", "xmas", "gift_bell")):
        return tuple(map(rgb, ("d9f5ff", "54d38a", "64c9ff", "f8f4db")))
    if any(word in identity for word in ("halloween", "pumpkin", "blood_moon", "dussehra", "evil_slayer")):
        return tuple(map(rgb, ("ff9e32", "f04d53", "b56bff", "ffdc6a")))
    if any(word in identity for word in ("eid", "crescent", "moon", "lunar", "dragon")):
        return tuple(map(rgb, ("f5d36d", "56d7bd", "6d89ff", "f8f3d8")))
    if any(word in identity for word in ("diwali", "diya", "festival", "sun", "fire", "light")):
        return tuple(map(rgb, ("ffd55b", "ff853f", "ff5d68", "fff0b3")))
    if any(word in identity for word in ("holi", "color", "rainbow", "prism")):
        return tuple(map(rgb, ("ff6eb2", "66d7ff", "ffca4d", "80e078")))
    if any(word in identity for word in ("ocean", "sea", "wave", "navy", "anchor")):
        return tuple(map(rgb, ("66d8ff", "4289ed", "42dcc3", "f5df8b")))
    if any(word in identity for word in ("earth", "nature", "tree", "leaf", "garden")):
        return tuple(map(rgb, ("8be275", "4db779", "d7b36e", "e8f0c1")))
    if any(word in identity for word in ("hope", "love", "heart", "mother", "women")):
        return tuple(map(rgb, ("ff91bd", "ff6076", "f6d26d", "ffe8ea")))
    return tuple(map(rgb, ("65d9ff", "68dcaa", "ffc95e", "e9f4ff")))


def pixel_rows(draw: ImageDraw.ImageDraw, x: int, y: int, rows: tuple[str, ...], color, step: int = 2) -> None:
    for row, data in enumerate(rows):
        for col, bit in enumerate(data):
            if bit == "1":
                draw.rectangle((x + col * step, y + row * step,
                                x + col * step + step - 1, y + row * step + step - 1), fill=color)


def star(draw: ImageDraw.ImageDraw, cx: int, cy: int, size: int, color) -> None:
    points = []
    for i in range(10):
        import math
        radius = size if i % 2 == 0 else size * .43
        angle = -math.pi / 2 + i * math.pi / 5
        points.append((round(cx + math.cos(angle) * radius), round(cy + math.sin(angle) * radius)))
    draw.polygon(points, fill=color)


def draw_crescent(draw, colors):
    gold, teal, blue, pale = colors
    pixel_rows(draw, 22, 11, ("001111", "011111", "111111", "111111", "111111", "011111", "001111"), gold, 3)
    pixel_rows(draw, 29, 11, ("0011", "0111", "1111", "1111", "1111", "0111", "0011"), (20, 28, 54, 255), 3)
    star(draw, 40, 17, 4, pale)


def draw_sun(draw, colors, y=19):
    gold, hot, cool, pale = colors
    draw.rectangle((25, y, 39, y + 14), fill=gold)
    draw.rectangle((21, y + 4, 43, y + 11), fill=gold)
    draw.rectangle((28, y + 3, 36, y + 11), fill=hot)
    for box in ((30, y - 5, 34, y - 1), (30, y + 16, 34, y + 20),
                (17, y + 4, 21, y + 8), (43, y + 4, 47, y + 8),
                (21, y - 1, 25, y + 2), (39, y - 1, 43, y + 2)):
        draw.rectangle(box, fill=pale)


def draw_tree(draw, colors):
    light, green, trunk, snow = colors
    for box in ((28, 10, 35, 17), (23, 16, 40, 24), (18, 22, 45, 31), (14, 29, 49, 37)):
        draw.polygon(((32, box[1]), (box[0], box[3]), (box[2], box[3])), fill=green)
    draw.rectangle((29, 35, 35, 43), fill=trunk)
    for x, y in ((26, 17), (34, 23), (20, 29), (39, 31), (27, 36)):
        draw.rectangle((x, y, x + 3, y + 1), fill=snow)
    for x, y in ((29, 19), (38, 27), (23, 33)):
        draw.rectangle((x, y, x + 2, y + 2), fill=light)


def draw_pumpkin(draw, colors):
    orange, red, violet, pale = colors
    draw.rectangle((20, 19, 44, 37), fill=orange)
    draw.rectangle((24, 16, 40, 39), fill=orange)
    draw.rectangle((29, 13, 35, 19), fill=(73, 181, 98, 255))
    draw.rectangle((31, 10, 36, 14), fill=(111, 219, 115, 255))
    draw.rectangle((24, 26, 28, 30), fill=(35, 35, 48, 255))
    draw.rectangle((37, 26, 41, 30), fill=(35, 35, 48, 255))
    draw.polygon(((27, 34), (37, 34), (32, 30)), fill=pale)
    draw.rectangle((18, 22, 20, 34), fill=red)
    draw.rectangle((44, 22, 46, 34), fill=red)
    for x in (22, 27, 38, 42): draw.rectangle((x, 21, x + 1, 24), fill=pale)


def draw_fireworks(draw, colors):
    gold, red, blue, pale = colors
    for cx, cy, color, radius in ((23, 19, red, 10), (42, 28, gold, 8), (37, 13, blue, 6)):
        draw.rectangle((cx - 2, cy - 2, cx + 2, cy + 2), fill=pale)
        for dx, dy in ((0, -radius), (0, radius), (-radius, 0), (radius, 0),
                       (-radius + 2, -radius + 2), (radius - 2, radius - 2),
                       (radius - 2, -radius + 2), (-radius + 2, radius - 2)):
            draw.rectangle((cx + dx - 1, cy + dy - 1, cx + dx + 1, cy + dy + 1), fill=color)


def draw_kite(draw, colors):
    gold, red, blue, pale = colors
    draw.polygon(((32, 10), (44, 22), (32, 34), (20, 22)), fill=red)
    draw.polygon(((32, 12), (41, 22), (32, 22)), fill=gold)
    draw.line(((32, 11), (32, 34), (21, 22), (43, 22)), fill=pale, width=2)
    draw.line(((32, 34), (37, 39), (30, 43), (38, 47)), fill=blue, width=2)
    for x, y in ((36, 38), (31, 43), (36, 47)): draw.polygon(((x, y), (x + 3, y + 2), (x, y + 4)), fill=gold)
    draw.rectangle((44, 11, 49, 16), fill=pale)


def draw_torch(draw, colors):
    flame, ember, handle, pale = colors
    pixel_rows(draw, 26, 10, ("001100", "011110", "111111", "111111", "011110", "001100"), flame, 3)
    draw.rectangle((29, 24, 35, 41), fill=handle)
    draw.rectangle((26, 26, 38, 31), fill=ember)
    draw.rectangle((29, 27, 35, 31), fill=flame)
    draw.rectangle((31, 34, 33, 40), fill=pale)
    draw.rectangle((26, 41, 38, 44), fill=(74, 45, 35, 255))


def draw_tricolor(draw, colors):
    saffron, white, green, blue = colors
    draw.rectangle((18, 16, 46, 35), fill=white)
    draw.rectangle((18, 16, 46, 21), fill=saffron)
    draw.rectangle((18, 30, 46, 35), fill=green)
    draw.rectangle((30, 22, 34, 29), fill=blue)
    draw.ellipse((30, 22, 34, 26), outline=blue, width=1)
    star(draw, 32, 12, 5, white)
    draw.rectangle((16, 14, 18, 38), fill=(226, 226, 218, 255))


def draw_ribbon(draw, colors):
    pink, red, gold, pale = colors
    draw.polygon(((24, 23), (32, 28), (27, 43), (22, 39)), fill=red)
    draw.polygon(((40, 23), (32, 28), (37, 43), (42, 39)), fill=pink)
    draw.ellipse((22, 11, 34, 25), fill=gold)
    draw.ellipse((30, 11, 42, 25), fill=pink)
    draw.ellipse((27, 16, 37, 26), fill=(24, 31, 55, 255))
    draw.ellipse((29, 16, 35, 22), fill=pale)


def draw_dragon(draw, colors):
    green, red, blue, gold = colors
    draw.polygon(((17, 15), (30, 11), (40, 15), (46, 22), (43, 31), (35, 35), (28, 32), (22, 39), (17, 33), (22, 27)), fill=green)
    draw.polygon(((22, 18), (12, 10), (16, 24), (11, 30), (24, 27)), fill=red)
    draw.polygon(((35, 17), (48, 10), (44, 24), (52, 29), (39, 27)), fill=blue)
    draw.polygon(((26, 12), (23, 6), (31, 11), (37, 6), (36, 14)), fill=gold)
    draw.rectangle((38, 19, 40, 21), fill=(18, 24, 36, 255))
    draw.rectangle((43, 25, 50, 27), fill=gold)
    draw.line(((24, 34), (18, 41), (12, 41)), fill=green, width=3)
    draw.rectangle((34, 31, 37, 34), fill=gold)


def draw_lotus(draw, colors):
    pink, red, green, pale = colors
    draw.polygon(((32, 37), (19, 28), (23, 23), (32, 31)), fill=pink)
    draw.polygon(((32, 37), (45, 28), (41, 23), (32, 31)), fill=red)
    draw.polygon(((31, 34), (26, 19), (32, 11), (38, 19), (33, 34)), fill=pale)
    draw.polygon(((31, 37), (20, 35), (14, 29), (25, 31)), fill=green)
    draw.polygon(((33, 37), (44, 35), (50, 29), (39, 31)), fill=green)
    draw.rectangle((22, 38, 42, 40), fill=golden(colors))


def golden(colors): return colors[0]


def draw_heart(draw, colors):
    pink, red, gold, pale = colors
    pixel_rows(draw, 20, 16, ("01100110", "11111111", "11111111", "01111110", "00111100", "00011000"), red, 3)
    draw.rectangle((23, 18, 27, 21), fill=pale)
    draw.rectangle((36, 18, 39, 21), fill=pink)
    star(draw, 46, 14, 3, gold)


def draw_trident(draw, colors):
    gold, blue, teal, pale = colors
    draw.rectangle((30, 16, 34, 43), fill=gold)
    draw.line(((32, 19), (22, 9), (22, 21)), fill=gold, width=4)
    draw.line(((32, 19), (42, 9), (42, 21)), fill=gold, width=4)
    draw.rectangle((29, 9, 35, 20), fill=gold)
    draw.rectangle((30, 11, 34, 18), fill=teal)
    draw.rectangle((28, 25, 36, 28), fill=pale)
    draw.polygon(((22, 34), (32, 40), (42, 34), (41, 40), (32, 46), (23, 40)), fill=blue)


def draw_flower(draw, colors):
    pink, red, green, gold = colors
    center = (32, 22)
    for box in ((27, 9, 37, 20), (20, 16, 30, 27), (34, 16, 44, 27), (24, 25, 33, 34), (31, 25, 40, 34)):
        draw.ellipse(box, fill=pink)
    draw.rectangle((29, 19, 35, 25), fill=gold)
    draw.line(((32, 31), (32, 43)), fill=green, width=3)
    draw.polygon(((31, 36), (22, 32), (24, 39), (32, 41)), fill=red)
    draw.polygon(((33, 39), (42, 34), (41, 41), (33, 43)), fill=green)


def draw_infinity(draw, colors):
    blue, pink, gold, pale = colors
    draw.arc((17, 17, 34, 34), 305, 230, fill=blue, width=4)
    draw.arc((30, 17, 47, 34), 125, 50, fill=pink, width=4)
    draw.line(((23, 21), (40, 31)), fill=gold, width=3)
    draw.line(((23, 31), (40, 21)), fill=pale, width=3)
    star(draw, 32, 12, 4, gold)


def draw_rainbow(draw, colors):
    pink, blue, gold, green = colors
    for index, color in enumerate((pink, gold, green, blue)):
        draw.arc((16 + index, 11 + index, 48 - index, 45 - index), 195, 345, fill=color, width=3)
    draw.rectangle((17, 28, 21, 34), fill=pink)
    draw.rectangle((43, 28, 47, 34), fill=blue)
    for x, y in ((20, 15), (43, 16), (25, 10), (37, 9)): star(draw, x, y, 2, gold)


def draw_mask(draw, colors):
    gold, violet, red, pale = colors
    draw.polygon(((15, 19), (25, 15), (32, 19), (39, 15), (49, 19), (45, 31), (37, 34), (32, 29), (27, 34), (19, 31)), fill=violet)
    draw.polygon(((17, 20), (27, 20), (31, 25), (24, 27), (19, 25)), fill=pale)
    draw.polygon(((37, 20), (47, 20), (45, 25), (40, 27), (33, 25)), fill=pale)
    draw.rectangle((29, 21, 34, 24), fill=gold)
    draw.rectangle((26, 30, 38, 33), fill=red)
    draw.rectangle((21, 31, 25, 35), fill=gold)
    draw.rectangle((39, 31, 43, 35), fill=gold)


def draw_leaf(draw, colors):
    green, gold, teal, pale = colors
    draw.polygon(((17, 37), (18, 25), (25, 14), (37, 10), (47, 12), (46, 24), (39, 35), (28, 42)), fill=green)
    draw.polygon(((22, 34), (26, 23), (36, 16), (42, 15), (40, 23), (32, 33)), fill=teal)
    draw.line(((16, 43), (29, 31), (43, 16)), fill=gold, width=3)
    for x, y in ((24, 28), (31, 23), (36, 18)): draw.rectangle((x, y, x + 2, y + 2), fill=pale)


def draw_scales(draw, colors):
    gold, blue, teal, pale = colors
    draw.rectangle((30, 12, 34, 41), fill=gold)
    draw.rectangle((21, 16, 43, 19), fill=pale)
    draw.line(((24, 18), (19, 31)), fill=gold, width=2)
    draw.line(((24, 18), (29, 31)), fill=gold, width=2)
    draw.line(((40, 18), (35, 31)), fill=gold, width=2)
    draw.line(((40, 18), (45, 31)), fill=gold, width=2)
    draw.polygon(((17, 30), (31, 30), (28, 35), (20, 35)), fill=blue)
    draw.polygon(((33, 30), (47, 30), (44, 35), (36, 35)), fill=teal)
    draw.rectangle((24, 41, 40, 44), fill=gold)


def draw_globe(draw, colors):
    blue, teal, green, pale = colors
    draw.ellipse((17, 10, 47, 40), fill=blue, outline=pale, width=2)
    draw.polygon(((20, 20), (26, 17), (29, 20), (27, 25), (31, 28), (27, 33), (22, 30)), fill=green)
    draw.polygon(((35, 15), (41, 16), (43, 20), (39, 23), (40, 28), (35, 30), (33, 24)), fill=teal)
    draw.arc((23, 10, 41, 40), 80, 280, fill=pale, width=1)
    draw.arc((17, 18, 47, 33), 0, 180, fill=pale, width=1)


def draw_gear(draw, colors):
    steel, blue, gold, pale = colors
    draw.ellipse((20, 13, 44, 37), fill=steel)
    draw.ellipse((26, 19, 38, 31), fill=blue)
    draw.ellipse((29, 22, 35, 28), fill=gold)
    for box in ((28, 8, 36, 15), (28, 35, 36, 42), (15, 21, 22, 29), (42, 21, 49, 29),
                (19, 11, 24, 17), (40, 34, 45, 40), (40, 11, 45, 17), (19, 34, 24, 40)):
        draw.rectangle(box, fill=steel)
    draw.rectangle((30, 21, 34, 24), fill=pale)


def draw_book(draw, colors):
    gold, blue, green, pale = colors
    draw.polygon(((17, 15), (30, 18), (30, 40), (17, 37)), fill=blue)
    draw.polygon(((34, 18), (47, 15), (47, 37), (34, 40)), fill=green)
    draw.rectangle((30, 18, 33, 41), fill=gold)
    for y in (22, 27, 32):
        draw.line(((20, y), (27, y + 2)), fill=pale, width=1)
        draw.line(((36, y + 2), (44, y)), fill=pale, width=1)
    star(draw, 32, 10, 4, gold)


def draw_wheel(draw, colors):
    gold, teal, blue, pale = colors
    draw.ellipse((19, 10, 45, 36), outline=gold, width=3)
    draw.ellipse((28, 19, 36, 27), fill=teal)
    for angle in range(0, 360, 45):
        import math
        x = round(32 + math.cos(math.radians(angle)) * 11)
        y = round(23 + math.sin(math.radians(angle)) * 11)
        draw.line(((32, 23), (x, y)), fill=pale if angle % 90 else blue, width=2)
    draw.rectangle((22, 38, 42, 41), fill=gold)


def draw_anchor(draw, colors):
    steel, blue, gold, pale = colors
    draw.ellipse((28, 10, 36, 18), outline=pale, width=3)
    draw.rectangle((30, 18, 34, 38), fill=steel)
    draw.rectangle((21, 23, 43, 26), fill=gold)
    draw.arc((17, 24, 47, 46), 0, 180, fill=blue, width=4)
    draw.polygon(((17, 36), (17, 45), (25, 40)), fill=gold)
    draw.polygon(((47, 36), (47, 45), (39, 40)), fill=gold)
    draw.rectangle((27, 39, 37, 42), fill=steel)


def draw_lamp(draw, colors):
    gold, orange, blue, pale = colors
    draw.polygon(((25, 14), (39, 14), (42, 19), (37, 28), (27, 28), (22, 19)), fill=gold)
    draw.rectangle((24, 18, 40, 24), fill=orange)
    draw.polygon(((28, 23), (36, 23), (34, 29), (30, 29)), fill=pale)
    draw.rectangle((27, 29, 37, 32), fill=gold)
    draw.line(((32, 32), (32, 38)), fill=blue, width=2)
    draw.rectangle((24, 38, 40, 41), fill=gold)
    star(draw, 22, 12, 3, pale)


def draw_chess(draw, colors):
    gold, dark, violet, pale = colors
    draw.rectangle((20, 37, 44, 41), fill=gold)
    draw.rectangle((24, 33, 40, 37), fill=gold)
    draw.rectangle((27, 22, 37, 33), fill=dark)
    draw.polygon(((26, 22), (24, 15), (29, 19), (31, 10), (34, 18), (39, 13), (37, 23)), fill=gold)
    draw.rectangle((30, 25, 34, 29), fill=pale)
    draw.rectangle((31, 30, 33, 33), fill=violet)


def draw_kite_sun(draw, colors):
    draw_sun(draw, colors, 10)
    draw.polygon(((32, 19), (41, 27), (32, 35), (23, 27)), fill=colors[1])
    draw.line(((32, 20), (32, 35), (24, 27), (40, 27)), fill=colors[3], width=1)
    draw.line(((32, 35), (36, 39), (30, 43), (37, 47)), fill=colors[2], width=2)


def draw_medallion_icon(draw, art_id, colors):
    # Art IDs correspond to the campaign subject; each group has a distinct block silhouette.
    if art_id in {"moon", "crescent_star", "crescent_lantern", "theme_blood_moon"}:
        draw_crescent(draw, colors)
        if art_id == "theme_blood_moon": draw.ellipse((38, 24, 43, 29), fill=colors[1])
        if art_id == "crescent_lantern":
            draw.rectangle((38, 23, 46, 34), fill=colors[2])
            draw.rectangle((40, 25, 44, 32), fill=colors[0])
            draw.rectangle((41, 27, 43, 30), fill=colors[3])
            draw.line(((42, 22), (42, 19)), fill=colors[3], width=2)
    elif art_id in {"pumpkin_crown", "theme_halloween_king"}:
        draw_pumpkin(draw, colors)
    elif art_id in {"winter_tree", "tree", "theme_christmas"}:
        draw_tree(draw, colors)
    elif art_id in {"fireworks", "clock_firework", "theme_final_countdown", "theme_anniversary"}:
        draw_fireworks(draw, colors)
        if art_id in {"clock_firework", "theme_final_countdown"}:
            draw.ellipse((24, 26, 40, 42), outline=colors[3], width=2)
            draw.line(((32, 34), (32, 29)), fill=colors[3], width=2)
            draw.line(((32, 34), (37, 36)), fill=colors[3], width=2)
    elif art_id in {"sunrise", "sun_offering", "theme_solar_turtle"}:
        draw_sun(draw, colors, 14)
        if art_id == "sunrise":
            draw.rectangle((15, 34, 49, 39), fill=colors[2])
            draw.rectangle((20, 40, 44, 43), fill=colors[1])
        elif art_id == "sun_offering":
            draw.polygon(((19, 38), (32, 31), (45, 38), (42, 42), (22, 42)), fill=colors[2])
        elif art_id == "theme_solar_turtle":
            draw.ellipse((25, 29, 39, 40), fill=colors[2])
            draw.rectangle((29, 32, 35, 38), fill=colors[1])
            for x, y in ((23, 32), (39, 32), (27, 39), (35, 39)):
                draw.rectangle((x, y, x + 2, y + 2), fill=colors[1])
    elif art_id == "kite_sun": draw_kite_sun(draw, colors)
    elif art_id in {"khanda", "trident", "wave_trident", "theme_sea_guardian"}:
        draw_trident(draw, colors)
        if art_id in {"wave_trident", "theme_sea_guardian"}:
            draw.arc((15, 31, 49, 46), 0, 180, fill=colors[2], width=3)
    elif art_id in {"torch", "tricolor_torch"}:
        draw_torch(draw, colors)
        if art_id == "tricolor_torch":
            draw.rectangle((25, 25, 39, 28), fill=colors[2])
    elif art_id == "tricolor_star": draw_tricolor(draw, colors)
    elif art_id == "hope_ribbon": draw_ribbon(draw, colors)
    elif art_id == "dragon": draw_dragon(draw, colors)
    elif art_id in {"lotus", "lotus_flame", "nine_petals", "diya_lotus", "modak_lotus", "flower_heart", "theme_nine_powers", "theme_festival_of_lights"}:
        draw_lotus(draw, colors)
        if art_id in {"lotus_flame", "diya_lotus", "theme_festival_of_lights"}:
            pixel_rows(draw, 29, 6, ("0011", "0111", "1111", "0111"), colors[1], 2)
        if art_id in {"nine_petals", "theme_nine_powers"}:
            for x, y in ((15, 17), (49, 17), (16, 32), (48, 32)): star(draw, x, y, 3, colors[3])
        if art_id == "modak_lotus":
            draw.polygon(((25, 34), (39, 34), (37, 43), (27, 43)), fill=colors[0])
            draw.polygon(((25, 34), (32, 27), (39, 34)), fill=colors[3])
    elif art_id in {"heart", "pi_infinity"}:
        draw_heart(draw, colors) if art_id == "heart" else draw_infinity(draw, colors)
    elif art_id == "color_burst": draw_rainbow(draw, colors)
    elif art_id == "jester_mask": draw_mask(draw, colors)
    elif art_id in {"mango_leaf", "earth_leaf"}: draw_leaf(draw, colors)
    elif art_id in {"justice_scales", "parchment_scale", "theme_evil_slayer"}:
        draw_scales(draw, colors)
        if art_id == "theme_evil_slayer":
            draw.line(((44, 12), (39, 23), (45, 27), (39, 40)), fill=colors[1], width=3)
            star(draw, 46, 13, 3, colors[3])
    elif art_id == "people_globe": draw_globe(draw, colors)
    elif art_id in {"hammer_sun", "gear"}:
        draw_gear(draw, colors)
        if art_id == "hammer_sun":
            draw.rectangle((18, 28, 37, 32), fill=colors[2])
            draw.polygon(((36, 28), (44, 23), (48, 27), (39, 34)), fill=colors[0])
    elif art_id == "flute_peacock":
        draw_flower(draw, colors)
        draw.line(((20, 12), (44, 35)), fill=colors[2], width=3)
        for x, y in ((21, 13), (29, 21), (36, 28), (42, 34)): draw.rectangle((x, y, x + 2, y + 2), fill=colors[3])
    elif art_id in {"chariot_wheel", "spinning_wheel"}: draw_wheel(draw, colors)
    elif art_id == "wisdom_lamp": draw_lamp(draw, colors)
    elif art_id == "chess_king": draw_chess(draw, colors)
    elif art_id == "comet":
        star(draw, 38, 21, 10, colors[0])
        draw.polygon(((30, 27), (19, 41), (31, 36), (26, 46), (40, 28)), fill=colors[1])
        for x, y in ((18, 17), (48, 15), (49, 33)): star(draw, x, y, 2, colors[3])
    elif art_id == "laurel_ball":
        draw.ellipse((24, 16, 40, 32), fill=colors[1], outline=colors[3], width=2)
        for offset in range(4):
            draw.ellipse((13 + offset * 3, 18 + offset * 2, 19 + offset * 3, 24 + offset * 2), fill=colors[0])
            draw.ellipse((40 + offset * 2, 24 - offset * 2, 46 + offset * 2, 30 - offset * 2), fill=colors[0])
        star(draw, 32, 24, 4, colors[3])
    elif art_id == "book_star": draw_book(draw, colors)
    elif art_id == "dove_branch":
        draw.polygon(((18, 27), (28, 20), (38, 23), (46, 17), (43, 28), (36, 34), (27, 33), (20, 38)), fill=colors[3])
        draw.polygon(((26, 25), (30, 15), (38, 24), (31, 29)), fill=colors[1])
        draw.line(((25, 38), (39, 42), (47, 37)), fill=colors[2], width=2)
        for x, y in ((34, 40), (39, 38), (43, 39)): draw.ellipse((x, y, x + 3, y + 2), fill=colors[0])
    elif art_id == "oak_shield":
        draw.polygon(((21, 14), (43, 14), (42, 31), (32, 42), (22, 31)), fill=colors[1])
        draw.polygon(((25, 18), (39, 18), (38, 30), (32, 36), (26, 30)), fill=colors[2])
        draw.line(((32, 19), (32, 32)), fill=colors[3], width=2)
        draw.line(((26, 25), (38, 25)), fill=colors[3], width=2)
    elif art_id == "yoga_sun":
        draw_sun(draw, colors, 8)
        draw.arc((18, 26, 46, 43), 185, 355, fill=colors[2], width=3)
        draw.ellipse((29, 25, 35, 31), fill=colors[3])
        draw.line(((32, 31), (32, 39)), fill=colors[3], width=3)
        draw.line(((32, 34), (24, 31)), fill=colors[3], width=2)
        draw.line(((32, 34), (40, 31)), fill=colors[3], width=2)
    elif art_id == "gift_bell":
        draw.rectangle((19, 22, 45, 40), fill=colors[0])
        draw.rectangle((17, 18, 47, 24), fill=colors[1])
        draw.rectangle((29, 19, 35, 41), fill=colors[3])
        draw.arc((24, 10, 32, 22), 180, 360, fill=colors[2], width=3)
        draw.arc((32, 10, 40, 22), 180, 360, fill=colors[2], width=3)
        star(draw, 20, 13, 3, colors[3])
    elif art_id == "courage_star":
        star(draw, 32, 24, 15, colors[0])
        star(draw, 32, 24, 8, colors[3])
        draw.rectangle((30, 39, 34, 45), fill=colors[2])
    elif art_id == "victory_bow":
        draw.arc((17, 14, 47, 42), 265, 95, fill=colors[0], width=4)
        draw.arc((17, 14, 47, 42), 85, 275, fill=colors[1], width=4)
        draw.polygon(((32, 26), (48, 20), (43, 34)), fill=colors[3])
        draw.line(((17, 28), (49, 28)), fill=colors[2], width=2)
        draw.rectangle((30, 24, 34, 32), fill=colors[0])
    elif art_id == "paper_plane":
        draw.polygon(((14, 23), (50, 12), (39, 43), (31, 32)), fill=colors[0])
        draw.polygon(((18, 24), (45, 16), (31, 29)), fill=colors[3])
        draw.polygon(((31, 29), (39, 39), (35, 28)), fill=colors[1])
        draw.line(((31, 29), (21, 25)), fill=colors[2], width=2)
    elif art_id == "anchor_star":
        draw_anchor(draw, colors)
        star(draw, 32, 8, 4, colors[3])
    elif art_id == "ani1":
        draw.polygon(((20, 13), (44, 13), (41, 39), (32, 47), (23, 39)), fill=colors[1])
        for index, color in enumerate(colors):
            draw.line(((21 + index, 18 + index * 4), (43 - index, 18 + index * 4)), fill=color, width=2)
        star(draw, 26, 22, 3, colors[3])
        star(draw, 38, 31, 3, colors[0])
    else:
        # Explicitly assert on catalog growth so every new redeem reward receives its own icon.
        raise ValueError(f"No event badge motif registered for {art_id!r}")

    # Small campaign-specific pixels distinguish related symbols that share a base silhouette.
    if art_id == "parchment_scale":
        draw.rectangle((41, 12, 46, 17), fill=colors[3])
        draw.line(((42, 14), (45, 14)), fill=colors[1], width=1)
    elif art_id == "justice_scales":
        draw.rectangle((29, 9, 35, 12), fill=colors[3])
    elif art_id == "theme_christmas":
        for x, y, color in ((28, 22, colors[3]), (37, 30, colors[0]), (29, 38, colors[2])):
            draw.rectangle((x, y, x + 3, y + 3), fill=color)
    elif art_id == "winter_tree":
        star(draw, 32, 9, 4, colors[3])
    elif art_id == "theme_sea_guardian":
        draw.rectangle((35, 23, 39, 27), fill=colors[3])
        draw.rectangle((36, 24, 37, 26), fill=colors[1])
    elif art_id == "wave_trident":
        draw.arc((18, 37, 46, 48), 0, 180, fill=colors[3], width=2)
    elif art_id == "earth_leaf":
        draw.line(((21, 38), (42, 17)), fill=colors[2], width=2)
        draw.rectangle((20, 39, 26, 42), fill=colors[1])
    elif art_id == "mango_leaf":
        draw.line(((23, 38), (41, 20)), fill=colors[3], width=2)
    elif art_id == "theme_halloween_king":
        draw.polygon(((23, 17), (26, 9), (30, 15), (34, 8), (38, 15), (42, 10), (43, 18)), fill=colors[3])
    elif art_id == "pumpkin_crown":
        draw.rectangle((29, 12, 35, 16), fill=colors[1])
    elif art_id == "spinning_wheel":
        draw.ellipse((28, 28, 36, 36), fill=colors[3])
        draw.line(((32, 18), (32, 43)), fill=colors[3], width=1)
    elif art_id == "chariot_wheel":
        draw.ellipse((29, 29, 35, 35), fill=colors[1])
    elif art_id == "khanda":
        draw.rectangle((28, 12, 36, 15), fill=colors[3])
    elif art_id == "trident":
        draw.rectangle((29, 11, 35, 14), fill=colors[0])


def render_badge(art_id: str, campaign: dict) -> Image.Image:
    image = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    rim = RIM_BY_RARITY.get(str(campaign.get("rarity", "COMMON")).upper(), RIM_BY_RARITY["COMMON"])
    colors = theme_palette(art_id, campaign)
    dark = (19, 28, 48, 255)
    shadow = (9, 13, 27, 255)
    highlight = (255, 255, 255, 255)

    # Layered beveled shield, built from coarse pixels like a rare Minecraft loot icon.
    outer = ((11, 3), (52, 3), (61, 12), (57, 42), (32, 61), (7, 42), (3, 12))
    inner = ((13, 6), (51, 6), (57, 13), (53, 40), (32, 56), (11, 40), (7, 13))
    face = ((16, 9), (48, 9), (53, 14), (49, 38), (32, 52), (15, 38), (11, 14))
    draw.polygon(outer, fill=shadow)
    draw.polygon(inner, fill=rim + (255,))
    draw.polygon(face, fill=dark)
    draw.line(((13, 12), (18, 8), (47, 8), (52, 13)), fill=highlight, width=1)
    draw.rectangle((14, 14, 16, 30), fill=(255, 255, 255, 35))
    draw_medallion_icon(draw, art_id, colors)

    # Small rarity gem and lower rim glint; kept below the event symbol for visibility.
    draw.polygon(((32, 44), (36, 47), (32, 51), (28, 47)), fill=rim + (255,))
    draw.polygon(((32, 45), (34, 47), (32, 49)), fill=highlight)
    image = image.resize((SIZE * SCALE, SIZE * SCALE), Image.Resampling.NEAREST)
    return image


def main() -> None:
    campaigns = json.loads(CATALOG.read_text())
    artworks: dict[str, dict] = {}
    for campaign in campaigns:
        artworks[campaign["artId"]] = campaign
        bonus = campaign.get("bonusReward")
        if bonus:
            artworks[bonus["artId"]] = {**campaign, **bonus}
    rendered = {art_id: render_badge(art_id, campaign) for art_id, campaign in sorted(artworks.items())}
    if len({image.tobytes() for image in rendered.values()}) != len(rendered):
        raise ValueError("Each campaign and bonus reward must have distinct badge artwork.")

    OUTPUT.mkdir(parents=True, exist_ok=True)
    for old_png in OUTPUT.glob("*.png"):
        old_png.unlink()
    for art_id, image in rendered.items():
        image.save(OUTPUT / f"{art_id}.png", format="PNG", optimize=True)
        image.close()
    print(f"Generated {len(rendered)} distinct Minecraft pixel-art event/redeem badges in {OUTPUT}")


if __name__ == "__main__":
    main()
