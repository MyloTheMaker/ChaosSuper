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


# ------------------------------------------------------------------ gems (from tools/sprites, see gems.py)
import json
import math
import sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gems as G

for f in os.listdir(ITEM):
    if f.endswith(".png") or f.endswith(".mcmeta"):
        os.remove(os.path.join(ITEM, f))


def save_gem(img, name, hold=70):
    """Saves the flat sprite (frame 0 of a shine animation) as item/<name>.png + .mcmeta."""
    strip, meta = G.glint(img, hold)
    strip.save(f"{ITEM}/{name}.png")
    with open(f"{ITEM}/{name}.png.mcmeta", "w") as fh:
        json.dump(meta, fh)


GEM_SPRITES = {}
for set_id in G.SETS:
    for c in G.COLORS:
        name = (f"{c}_chaos_emerald" if set_id == "chaos" else f"{set_id}_{c}_chaos_emerald")
        GEM_SPRITES[name] = G.set_sprite(set_id, c)
    GEM_SPRITES[f"{set_id}_fractured_emerald"] = G.fractured(set_id)
for c in G.COLORS:
    GEM_SPRITES[f"{c}_sol_emerald"] = G.sol_emerald(c)
    GEM_SPRITES[f"{c}_time_stone"] = G.time_stone(c)
    GEM_SPRITES[f"true_{c}_chaos_emerald"] = G.true_emerald(c)
GEM_SPRITES["phantom_ruby"] = G.phantom_ruby()
GEM_SPRITES["master_emerald"] = G.master_emerald()
for i, (name, img) in enumerate(GEM_SPRITES.items()):
    save_gem(img, name, 60 + (i * 7) % 40)  # stagger the shines so a full inventory doesn't flash in sync
m = GEM_SPRITES["master_emerald"]


def gem(color, *_):
    return G.set_sprite("chaos", color if isinstance(color, str) else "green")


# ------------------------------------------------------------------ Ring: spins like the classic games (8 frames)
def ring_frame(width):
    img = new()
    p = img.load()
    for y in range(16):
        for x in range(16):
            dx, dy = (x - 7.5) / max(0.12, width), y - 7.5
            d = (dx * dx + dy * dy) ** 0.5
            if 3.6 <= d <= 6.6 or (width < 0.3 and abs(x - 7.5) <= 1 and abs(dy) <= 6.6):
                light = (-(x - 7.5) - dy) / 10
                base = (250, 200, 30)
                c = shade(base, 1 + max(0, light) * 0.8) if light > 0 else shade(base, 1 + light * 0.6)
                if 6.0 < d:
                    c = shade(base, 0.6)
                if d < 4.2:
                    c = shade(base, 0.7)
                p[x, y] = c
    if width > 0.6:
        p[4, 4] = (255, 255, 230, 255)
        p[5, 3] = (255, 250, 200, 255)
    return img


ring_frames = [ring_frame(abs(math.cos(i * math.pi / 8))) for i in range(8)]
ring = ring_frames[0]
strip = Image.new("RGBA", (16, 16 * 8))
for i, f in enumerate(ring_frames):
    strip.alpha_composite(f, (0, i * 16))
strip.save(f"{ITEM}/ring.png")
with open(f"{ITEM}/ring.png.mcmeta", "w") as fh:
    json.dump({"animation": {"frametime": 2}}, fh)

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
me_frames = Image.new("RGBA", (16, 16 * 4))
for fi, f in enumerate((0.85, 1.0, 1.15, 1.0)):
    fr = me.copy()
    fp = fr.load()
    for y in range(16):
        for x in range(16):
            fp[x, y] = shade(fp[x, y], f)
    me_frames.alpha_composite(fr, (0, fi * 16))
me_frames.save(f"{BLOCK}/master_emerald_block.png")
with open(f"{BLOCK}/master_emerald_block.png.mcmeta", "w") as fh:
    json.dump({"animation": {"frametime": 10, "interpolate": True}}, fh)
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

# dash panel: yellow chevrons on dark metal, scrolling toward the arrow (= north in the model), 8 frames
def dash_frame(shift):
    dp = new()
    dpp = dp.load()
    for y in range(16):
        for x in range(16):
            dpp[x, y] = (60, 60, 70, 255) if (x in (0, 15) or y in (0, 15)) else (90, 92, 104, 255)
    for y in range(1, 15):
        k = (y + shift) % 8  # chevron row within its period
        for x in range(1, 15):
            dx = abs(x - 7.5)
            if k < 3 and abs(dx - k * 1.6 - 0.5) < 1.2:
                dpp[x, y] = (255, 210, 30, 255) if k == 0 else (255, 175, 20, 255)
    return dp


dash = Image.new("RGBA", (16, 16 * 8))
for i in range(8):
    dash.alpha_composite(dash_frame(i), (0, i * 16))
dash.save(f"{BLOCK}/dash_panel.png")
with open(f"{BLOCK}/dash_panel.png.mcmeta", "w") as fh:
    json.dump({"animation": {"frametime": 2}}, fh)

# ring monitor: a spinning ring on a blue screen, with a scanline sweeping down
mon = Image.new("RGBA", (16, 16 * 8))
for fi in range(8):
    ms = new()
    msp = ms.load()
    for y in range(16):
        for x in range(16):
            if x in (0, 15) or y in (0, 15) or y >= 12:
                msp[x, y] = (150, 150, 160, 255) if y < 12 else (110, 110, 120, 255)
            else:
                msp[x, y] = (30, 40, 70, 255) if y != 1 + (fi * 3) % 11 else (45, 60, 100, 255)
    ms.alpha_composite(ring_frames[fi].resize((8, 8), Image.NEAREST), (4, 2))
    for x in range(2, 14):
        msp[x, 1] = (180, 220, 255, 255)
    mon.alpha_composite(ms, (0, fi * 16))
mon.save(f"{BLOCK}/monitor_screen.png")
with open(f"{BLOCK}/monitor_screen.png.mcmeta", "w") as fh:
    json.dump({"animation": {"frametime": 2}}, fh)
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
    g = G.set_sprite("chaos", name).resize((30, 30), Image.NEAREST)
    icon.alpha_composite(g, (int(64 + math.cos(ang) * 46 - 15), int(64 + math.sin(ang) * 46 - 15)))
save(icon, f"{A}/icon.png")

# ------------------------------------------------------------------ Super aura: white crackling streaks (tinted per form in code)
import random as _r
aura = Image.new("RGBA", (64, 64))
ap = aura.load()
rr = _r.Random(11)
for k in range(46):
    x, y = rr.randrange(64), rr.randrange(64)
    length = rr.randint(3, 9)
    for i in range(length):
        a = int(255 * (1 - i / length))
        ap[(x + i) % 64, (y + i // 2) % 64] = (255, 255, 255, max(ap[(x + i) % 64, (y + i // 2) % 64][3], a))
for y in range(64):
    for x in range(64):
        if ap[x, y][3] == 0 and rr.random() < 0.05:
            ap[x, y] = (255, 255, 255, 90)
os.makedirs(f"{A}/textures/entity", exist_ok=True)
aura.save(f"{A}/textures/entity/super_aura.png")

# ------------------------------------------------------------------ Personality Quiz: a blue book with a gold question mark
qb = new()
qp = qb.load()
for y in range(2, 15):
    for x in range(3, 13):
        qp[x, y] = (40, 70, 170, 255)
    qp[2, y] = (25, 40, 110, 255)
    qp[13, y] = (235, 230, 215, 255)  # page edges
for x in range(3, 13):
    qp[x, 2] = (70, 110, 220, 255)
    qp[x, 14] = (25, 40, 110, 255)
for (x, y) in [(7, 4), (8, 4), (9, 5), (9, 6), (8, 7), (7, 8), (7, 9), (7, 11)]:
    qp[x, y] = (255, 210, 50, 255)
qp[6, 5] = (255, 210, 50, 255)
qb.save(f"{ITEM}/personality_quiz.png")

# ------------------------------------------------------------------ Dark Super shell: white smoky wisps (tinted near-black in code)
dk = Image.new("RGBA", (64, 64))
dkp = dk.load()
rr2 = _r.Random(23)
for y in range(64):
    for x in range(64):
        v = (math.sin(x * 0.35 + rr2.random() * 0.6) + math.sin(y * 0.22 + x * 0.1) + math.sin((x + y) * 0.17)) / 3
        if v > 0.05:
            dkp[x, y] = (255, 255, 255, int(min(255, 80 + 400 * (v - 0.05))))
for k in range(30):  # jagged wisps
    x, y = rr2.randrange(64), rr2.randrange(64)
    for i in range(rr2.randint(4, 10)):
        x = (x + rr2.choice((-1, 0, 1))) % 64
        y = (y - 1) % 64
        dkp[x, y] = (255, 255, 255, 255)
dk.save(f"{A}/textures/entity/dark_aura.png")

# ------------------------------------------------------------------ status effect icons (18x18)
EFF = f"{A}/textures/mob_effect"
os.makedirs(EFF, exist_ok=True)
for name, src in (("super_form", G.set_sprite("chaos", "yellow")), ("transforming", G.set_sprite("chaos", "white")),
                  ("personality", G.set_sprite("chaos", "blue"))):
    e = Image.new("RGBA", (18, 18))
    e.alpha_composite(src, (1, 1))
    e.save(f"{EFF}/{name}.png")
exec(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "tex_sonic.py")).read())
print("textures made")
