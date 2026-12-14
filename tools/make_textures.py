#!/usr/bin/env python3
"""Draws every ChaosSuper texture as 16x16 pixel art (plus the 128x128 mod icon).

Run from the repo root:  python3 tools/make_textures.py
Replace any PNG by hand afterwards if you'd rather use your own art; this script only overwrites when run.
"""
import colorsys
import os
import random

from PIL import Image

A = "src/main/resources/assets/chaossuper"
ITEM = f"{A}/textures/item"
BLOCK = f"{A}/textures/block"
os.makedirs(ITEM, exist_ok=True)
os.makedirs(BLOCK, exist_ok=True)

COLORS = {
    "green": (46, 232, 90), "red": (240, 49, 60), "blue": (47, 107, 255), "yellow": (255, 224, 46),
    "cyan": (56, 242, 242), "purple": (176, 69, 245), "white": (226, 234, 244),
}


def shade(c, f):
    """f > 1 lightens toward white, f < 1 darkens."""
    if f >= 1:
        return tuple(min(255, int(v + (255 - v) * (f - 1))) for v in c[:3]) + ((c[3],) if len(c) > 3 else (255,))
    return tuple(max(0, int(v * f)) for v in c[:3]) + ((c[3],) if len(c) > 3 else (255,))


def rgba(c):
    return tuple(c[:3]) + (255,)


def new(size=16):
    return Image.new("RGBA", (size, size), (0, 0, 0, 0))


def save(img, path):
    img.save(path)


# ------------------------------------------------------------------ Chaos Emerald (classic cut gem)
GEM_ROWS = {2: (5, 10), 3: (4, 11), 4: (3, 12), 5: (2, 13), 6: (2, 13), 7: (3, 12), 8: (4, 11), 9: (5, 10), 10: (6, 9), 11: (7, 8)}


def gem(color, rows=GEM_ROWS, offset=(0, 1)):
    img = new()
    px = img.load()
    base = rgba(color)
    inside = set()
    for y, (a, b) in rows.items():
        for x in range(a, b + 1):
            inside.add((x, y))
    for (x, y) in inside:
        a, b = rows[y]
        mid = (a + b) / 2
        if y <= 4:  # crown
            if 6 <= x <= 9 and y == min(rows):
                c = shade(base, 1.55)  # table
            elif x < mid:
                c = shade(base, 1.25)
            else:
                c = shade(base, 1.05)
        elif y <= 6:  # girdle
            c = shade(base, 0.95) if x < mid else shade(base, 0.8)
        else:  # pavilion
            if abs(x - mid) < 0.6:
                c = shade(base, 1.15)
            elif x < mid:
                c = shade(base, 0.72)
            else:
                c = shade(base, 0.55)
        px[x + offset[0], y + offset[1]] = c
    # outline
    for (x, y) in inside:
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            n = (x + dx, y + dy)
            if n not in inside:
                X, Y = n[0] + offset[0], n[1] + offset[1]
                if 0 <= X < 16 and 0 <= Y < 16 and px[X, Y][3] == 0:
                    px[X, Y] = shade(base, 0.3)
    # sparkles
    top = min(rows)
    px[6 + offset[0], top + offset[1]] = (255, 255, 255, 255)
    px[5 + offset[0], top + 1 + offset[1]] = shade(base, 1.8)
    return img


for name, c in COLORS.items():
    save(gem(c), f"{ITEM}/{name}_chaos_emerald.png")

# Master Emerald: wider, more facets, deep green
MASTER_ROWS = {1: (4, 11), 2: (3, 12), 3: (2, 13), 4: (1, 14), 5: (1, 14), 6: (1, 14), 7: (2, 13), 8: (3, 12), 9: (4, 11), 10: (5, 10), 11: (6, 9), 12: (7, 8)}
m = gem((20, 190, 70), MASTER_ROWS, (0, 1))
mp = m.load()
for y in range(2, 14):  # extra facet lines
    for x in range(16):
        if mp[x, y][3] and (x + y) % 5 == 0:
            mp[x, y] = shade(mp[x, y], 1.2)
save(m, f"{ITEM}/master_emerald.png")

# ------------------------------------------------------------------ Ring
ring = new()
rp = ring.load()
for y in range(16):
    for x in range(16):
        dx, dy = x - 7.5, y - 7.5
        d = (dx * dx + dy * dy) ** 0.5
        if 3.6 <= d <= 6.6:
            light = (-dx - dy) / 10  # top-left lit
            base = (250, 200, 30)
            c = shade(base, 1 + max(0, light) * 0.8) if light > 0 else shade(base, 1 + light * 0.6)
            if 6.0 < d:
                c = shade(base, 0.6)
            if d < 4.2:
                c = shade(base, 0.7)
            rp[x, y] = c
rp[4, 4] = (255, 255, 230, 255)
rp[5, 3] = (255, 250, 200, 255)
save(ring, f"{ITEM}/ring.png")

# ------------------------------------------------------------------ Chaos Shard
shard = new()
sp = shard.load()
pts = {(8, 2), (7, 3), (8, 3), (9, 3), (7, 4), (8, 4), (9, 4), (6, 5), (7, 5), (8, 5), (9, 5), (6, 6), (7, 6), (8, 6), (9, 6), (10, 6),
       (6, 7), (7, 7), (8, 7), (9, 7), (10, 7), (5, 8), (6, 8), (7, 8), (8, 8), (9, 8), (6, 9), (7, 9), (8, 9), (9, 9), (7, 10), (8, 10),
       (8, 11), (4, 10), (4, 11), (3, 12), (4, 12), (11, 9), (11, 10), (12, 10), (11, 11)}
for (x, y) in pts:
    h = (0.35 + (x - y) * 0.03) % 1
    r, g, b = colorsys.hsv_to_rgb(h, 0.55, 1.0 if x < 8 else 0.8)
    sp[x, y] = (int(r * 255), int(g * 255), int(b * 255), 255)
for (x, y) in pts:
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        n = (x + dx, y + dy)
        if n not in pts and 0 <= n[0] < 16 and 0 <= n[1] < 16 and sp[n][3] == 0:
            sp[n] = (20, 70, 60, 255)
sp[7, 4] = (255, 255, 255, 255)
save(shard, f"{ITEM}/chaos_shard.png")

# ------------------------------------------------------------------ blocks
R = random.Random(7)


def noise_tex(base, var=0.12, seed=0):
    r = random.Random(seed)
    img = new()
    p = img.load()
    for y in range(16):
        for x in range(16):
            p[x, y] = shade(rgba(base), 1 + r.uniform(-var, var))
    return img


def bricks(base, mortar, seed=0, cracked=False):
    img = noise_tex(base, 0.1, seed)
    p = img.load()
    r = random.Random(seed + 5)
    for y in range(16):
        for x in range(16):
            row = y // 4
            off = 0 if row % 2 == 0 else 4
            if y % 4 == 3 or (x + off) % 8 == 7:
                p[x, y] = rgba(mortar)
            elif y % 4 == 0 or (x + off) % 8 == 0:
                p[x, y] = shade(p[x, y], 1.15)
    if cracked:
        x, y = r.randint(2, 6), 0
        while y < 16:
            p[x % 16, y] = shade(rgba(mortar), 0.7)
            x += r.choice((-1, 0, 1))
            y += 1
    return img


# ore overlay: rainbow-ish chaos crystals
ov = new()
op = ov.load()
spots = [(3, 3), (4, 3), (3, 4), (10, 2), (11, 3), (10, 3), (12, 8), (12, 9), (13, 9), (5, 10), (6, 10), (5, 11), (6, 11), (9, 12), (9, 13),
         (2, 13), (7, 6), (8, 7), (14, 13), (13, 14)]
for i, (x, y) in enumerate(spots):
    h = (i * 0.13) % 1
    r, g, b = colorsys.hsv_to_rgb(h, 0.6, 1.0)
    op[x, y] = (int(r * 255), int(g * 255), int(b * 255), 255)
for (x, y) in spots[::3]:
    op[x, y] = (255, 255, 255, 255)
save(ov, f"{BLOCK}/chaos_ore_overlay.png")

# chaos crystal block
cb = new()
cp = cb.load()
for y in range(16):
    for x in range(16):
        h = ((x + y) / 32 + 0.3) % 1
        r, g, b = colorsys.hsv_to_rgb(h, 0.45, 0.95)
        c = (int(r * 255), int(g * 255), int(b * 255), 255)
        if (x - y) % 6 == 0:
            c = shade(c, 1.35)
        if x in (0, 15) or y in (0, 15):
            c = shade(c, 0.6)
        cp[x, y] = c
save(cb, f"{BLOCK}/chaos_crystal_block.png")

# master emerald block faces
me = new()
mp2 = me.load()
for y in range(16):
    for x in range(16):
        f = 0.75 + 0.5 * (((x // 4) + (y // 4)) % 2) * 0.5 + (0.3 if (x + y) % 7 == 0 else 0)
        mp2[x, y] = shade((25, 200, 80, 255), f)
mp2[3, 3] = mp2[4, 2] = (220, 255, 230, 255)
save(me, f"{BLOCK}/master_emerald_block.png")
mt = new()
mtp = mt.load()
for y in range(16):
    for x in range(16):
        d = max(abs(x - 7.5), abs(y - 7.5))
        mtp[x, y] = shade((25, 200, 80, 255), 1.4 - d / 12)
save(mt, f"{BLOCK}/master_emerald_top.png")

# shrine set: mossy jade-green stone
SH = (92, 130, 104)
MORTAR = (58, 82, 66)
save(noise_tex(SH, 0.13, 1), f"{BLOCK}/shrine_stone.png")
save(bricks(SH, MORTAR, 2), f"{BLOCK}/shrine_bricks.png")
save(bricks(SH, MORTAR, 3, cracked=True), f"{BLOCK}/cracked_shrine_bricks.png")
tiles = noise_tex(SH, 0.08, 4)
tp = tiles.load()
for y in range(16):
    for x in range(16):
        if x % 8 == 7 or y % 8 == 7:
            tp[x, y] = rgba(MORTAR)
        elif x % 8 == 0 or y % 8 == 0:
            tp[x, y] = shade(tp[x, y], 1.2)
save(tiles, f"{BLOCK}/shrine_tiles.png")
ch = noise_tex(SH, 0.08, 5)
chp = ch.load()
for y in range(16):
    for x in range(16):
        if x in (0, 15) or y in (0, 15):
            chp[x, y] = rgba(MORTAR)
        elif x in (1, 14) or y in (1, 14):
            chp[x, y] = shade(rgba(SH), 1.2)
for (x, y) in [(7, 4), (8, 4), (6, 5), (9, 5), (5, 6), (10, 6), (5, 7), (10, 7), (6, 8), (9, 8), (7, 9), (8, 9), (7, 10), (8, 10), (7, 11), (8, 11)]:
    chp[x, y] = (60, 240, 110, 255)
chp[7, 6] = chp[8, 6] = chp[7, 7] = chp[8, 7] = (170, 255, 200, 255)
save(ch, f"{BLOCK}/chiseled_shrine_bricks.png")
ps = noise_tex(SH, 0.08, 6)
psp = ps.load()
for y in range(16):
    for x in range(16):
        if x in (0, 15):
            psp[x, y] = rgba(MORTAR)
        elif x in (1, 14):
            psp[x, y] = shade(rgba(SH), 1.2)
        elif x in (4, 11):
            psp[x, y] = shade(rgba(SH), 0.8)
save(ps, f"{BLOCK}/shrine_pillar_side.png")
pt = noise_tex(SH, 0.08, 7)
ptp = pt.load()
for y in range(16):
    for x in range(16):
        d = max(abs(x - 7.5), abs(y - 7.5))
        if d > 6.5 or 3.5 < d < 4.5:
            ptp[x, y] = rgba(MORTAR)
save(pt, f"{BLOCK}/shrine_pillar_top.png")

# pedestal: polished stone with a gold rim
pd = noise_tex((180, 178, 170), 0.06, 8)
pdp = pd.load()
for y in range(16):
    for x in range(16):
        if y in (0, 1):
            pdp[x, y] = (230, 190, 60, 255) if y == 0 else (190, 150, 40, 255)
        if y == 15:
            pdp[x, y] = (120, 118, 110, 255)
save(pd, f"{BLOCK}/pedestal_side.png")
pdt = noise_tex((190, 188, 180), 0.05, 9)
pdtp = pdt.load()
for y in range(16):
    for x in range(16):
        if x in (0, 15) or y in (0, 15):
            pdtp[x, y] = (230, 190, 60, 255)
save(pdt, f"{BLOCK}/pedestal_top.png")
for name, c in COLORS.items():
    g = new()
    gp = g.load()
    for y in range(16):
        for x in range(16):
            f = 1.3 - (x + y) / 40 + (0.25 if (x - y) % 5 == 0 else 0)
            gp[x, y] = shade(rgba(c), f)
    save(g, f"{BLOCK}/gem_{name}.png")

# Green Hill checkers
for name, a, b in (("checkered_soil", (150, 90, 40), (100, 55, 25)), ("light_checkered_soil", (215, 140, 55), (160, 95, 35)),
                   ("checkered_tiles", (205, 160, 90), (120, 75, 35))):
    img = new()
    p = img.load()
    r = random.Random(hash(name) & 0xffff)
    for y in range(16):
        for x in range(16):
            base = a if ((x // 4) + (y // 4)) % 2 == 0 else b
            c = shade(rgba(base), 1 + r.uniform(-0.07, 0.07))
            if name == "checkered_tiles" and (x % 4 == 0 or y % 4 == 0):
                c = shade(c, 1.1)
            p[x, y] = c
    save(img, f"{BLOCK}/{name}.png")

# springs
base = noise_tex((140, 140, 150), 0.05, 10)
bp = base.load()
for y in range(16):
    for x in range(16):
        if x in (0, 15) or y in (0, 15):
            bp[x, y] = (90, 90, 100, 255)
save(base, f"{BLOCK}/spring_base.png")
coil = new()
cp2 = coil.load()
for y in range(16):
    for x in range(16):
        cp2[x, y] = (200, 200, 210, 255) if y % 3 == 0 else (110, 110, 125, 255) if y % 3 == 1 else (160, 160, 170, 255)
save(coil, f"{BLOCK}/spring_coil.png")
for name, c in (("yellow", (255, 215, 30)), ("red", (230, 40, 40))):
    img = new()
    p = img.load()
    for y in range(16):
        for x in range(16):
            f = 1.0
            if x in (0, 15) or y in (0, 15):
                f = 0.6
            elif x in (1, 14) or y in (1, 14):
                f = 1.25
            p[x, y] = shade(rgba(c), f)
    save(img, f"{BLOCK}/spring_top_{name}.png")

# dash panel: yellow arrows on dark metal, pointing up (= north in the model)
dp = new()
dpp = dp.load()
for y in range(16):
    for x in range(16):
        dpp[x, y] = (60, 60, 70, 255) if (x in (0, 15) or y in (0, 15)) else (90, 92, 104, 255)
for start in (1, 8):
    for i in range(6):
        y = start + i
        half = 5 - i if i < 5 else 0
        for x in range(8 - 1 - half, 8 + 1 + half):
            if 1 <= x <= 14 and (i < 3 or abs(x - 7.5) > half - 1.5):
                dpp[x, y] = (255, 210, 30, 255) if i < 3 else (255, 160, 20, 255)
save(dp, f"{BLOCK}/dash_panel.png")

# ring monitor
ms = new()
msp = ms.load()
for y in range(16):
    for x in range(16):
        if x in (0, 15) or y in (0, 15) or y >= 12:
            msp[x, y] = (150, 150, 160, 255) if y < 12 else (110, 110, 120, 255)
        else:
            msp[x, y] = (30, 40, 70, 255)
ri = ring.resize((8, 8), Image.NEAREST)
ms.alpha_composite(ri, (4, 2))
for x in range(2, 14):
    msp[x, 1] = (180, 220, 255, 255)
save(ms, f"{BLOCK}/monitor_screen.png")
save(noise_tex((150, 150, 160), 0.04, 11), f"{BLOCK}/monitor_side.png")
save(noise_tex((170, 170, 180), 0.04, 12), f"{BLOCK}/monitor_top.png")

# goal sign
post = noise_tex((180, 180, 190), 0.04, 13)
save(post, f"{BLOCK}/goal_post.png")
faces = [ring, gem(COLORS["green"]), None]
for i in range(3):
    img = new()
    p = img.load()
    for y in range(16):
        for x in range(16):
            p[x, y] = (230, 60, 60, 255) if (x in (0, 15) or y in (0, 15)) else (245, 245, 250, 255)
    if i == 2:  # a star
        for (x, y) in [(7, 3), (8, 3), (7, 4), (8, 4), (3, 6), (4, 6), (5, 6), (6, 6), (7, 6), (8, 6), (9, 6), (10, 6), (11, 6), (12, 6),
                       (5, 7), (6, 7), (7, 7), (8, 7), (9, 7), (10, 7), (6, 8), (7, 8), (8, 8), (9, 8), (5, 9), (6, 9), (9, 9), (10, 9),
                       (4, 10), (5, 10), (10, 10), (11, 10)]:
            p[x, y] = (40, 90, 230, 255)
    else:
        small = faces[i].resize((10, 10), Image.NEAREST)
        img.alpha_composite(small, (3, 0))
    save(img, f"{BLOCK}/goal_face_{i}.png")

# ------------------------------------------------------------------ icon (128x128): seven emeralds in a ring around the master
icon = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
big = m.resize((56, 56), Image.NEAREST)
icon.alpha_composite(big, (36, 34))
import math
for i, (name, c) in enumerate(COLORS.items()):
    ang = -math.pi / 2 + i * 2 * math.pi / 7
    g = gem(c).resize((30, 30), Image.NEAREST)
    icon.alpha_composite(g, (int(64 + math.cos(ang) * 46 - 15), int(64 + math.sin(ang) * 46 - 15)))
save(icon, f"{A}/icon.png")
print("textures made")
