# Run from make_textures.py (exec'd at the end): textures for the "Sonic world" extras.

# ---- item monitor screens: the ring monitor's blue screen and scanline, with a power-up icon
def monitor_icon(kind):
    ic = Image.new("RGBA", (8, 8))
    p = ic.load()
    if kind == "speed":  # a red sneaker
        rows = ["........", "..RR....", "..RRR...", "..RRRR..", ".RRWWRRR", "RRRRRRRR", "WWWWWWWW", "........"]
        pal = {"R": (230, 40, 40, 255), "W": (245, 245, 245, 255)}
    elif kind == "shield":  # a blue bubble
        rows = ["..BBBB..", ".BLLBBB.", "BLBBBBBB", "BBBBBBBB", "BBBBBBBB", "BBBBBBBB", ".BBBBBB.", "..BBBB.."]
        pal = {"B": (70, 140, 255, 255), "L": (200, 235, 255, 255)}
    elif kind == "invincibility":  # sparkling stars
        rows = ["...Y....", "..YYY...", "YYYYYYY.", ".YYYYY..", ".YY.YY.W", "Y.....WW", "......W.", "..W....."]
        pal = {"Y": (255, 220, 40, 255), "W": (255, 255, 255, 255)}
    else:  # 1-UP
        rows = ["GGG.GGGG", "GG..GGGG", "GGG.GGGG", "GG...GGG", ".G.G...G", ".G.G.G.G", ".G.G...G", "...G.GGG"]
        pal = {"G": (60, 200, 70, 255), ".": (255, 255, 255, 255)}
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in pal:
                p[x, y] = pal[ch]
    return ic


for kind in ("speed", "shield", "invincibility", "life"):
    strip = Image.new("RGBA", (16, 16 * 8))
    icon = monitor_icon(kind)
    for fi in range(8):
        ms = new()
        msp = ms.load()
        for y in range(16):
            for x in range(16):
                if x in (0, 15) or y in (0, 15) or y >= 12:
                    msp[x, y] = (150, 150, 160, 255) if y < 12 else (110, 110, 120, 255)
                else:
                    msp[x, y] = (30, 40, 70, 255) if y != 1 + (fi * 3) % 11 else (45, 60, 100, 255)
        ms.alpha_composite(icon, (4, 2 + (1 if fi in (3, 4) and kind == "invincibility" else 0)))
        for x in range(2, 14):
            msp[x, 1] = (180, 220, 255, 255)
        strip.alpha_composite(ms, (0, fi * 16))
    strip.save(f"{BLOCK}/{kind}_monitor_screen.png")
    with open(f"{BLOCK}/{kind}_monitor_screen.png.mcmeta", "w") as fh:
        json.dump({"animation": {"frametime": 2}}, fh)

# ---- star post: a blue post with a lamp (blue until touched, then red)
sp = new()
spp = sp.load()
for y in range(16):
    for x in range(16):
        spp[x, y] = shade((40, 80, 200, 255), 1.15 if x % 4 == 0 else 1.0 - 0.02 * (y % 3))
save(sp, f"{BLOCK}/star_post.png")
for name, c in (("star_post_lamp_off", (60, 120, 255)), ("star_post_lamp_on", (255, 60, 50))):
    img = new()
    p = img.load()
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 5.5, y - 5.5)
            p[x, y] = shade(rgba(c), max(0.75, 1.45 - d * 0.07))
    save(img, f"{BLOCK}/{name}.png")

# ---- warp ring: polished gold
gold = new()
gp = gold.load()
for y in range(16):
    for x in range(16):
        v = 0.5 + 0.5 * math.sin(y / 15 * math.pi)
        gp[x, y] = shade((235, 180, 40, 255), 0.75 + 0.5 * v + (0.1 if (x + y) % 7 == 0 else 0))
save(gold, f"{BLOCK}/warp_ring_base.png")
os.makedirs(f"{A}/textures/entity", exist_ok=True)
gold.save(f"{A}/textures/entity/warp_ring.png")

# the portal: soft swirling light (tinted in code)
pt = Image.new("RGBA", (64, 64))
ptp = pt.load()
for y in range(64):
    for x in range(64):
        dx, dy = x - 31.5, y - 31.5
        r = math.hypot(dx, dy) / 32
        a = math.atan2(dy, dx)
        v = 0.5 + 0.5 * math.sin(a * 3 + r * 12)
        lum = int(150 + 105 * v)
        ptp[x, y] = (lum, lum, 255, 255)
pt.save(f"{A}/textures/entity/warp_portal.png")

# ---- items
ri = Image.new("RGBA", (16, 16))  # warp ring icon: a big golden hoop on a little stand
rip = ri.load()
for y in range(16):
    for x in range(16):
        d = math.hypot(x - 7.5, y - 6.5)
        if 4.6 <= d <= 6.7:
            f = 1.25 if y < 6.5 and x < 8 else 0.85 if y > 7 else 1.0
            rip[x, y] = shade((240, 190, 40, 255), f)
        elif d < 4.6:
            rip[x, y] = (150, 220, 255, 120)
for x in range(5, 11):
    rip[x, 14] = (190, 140, 30, 255)
    rip[x, 15] = (150, 105, 20, 255)
ri.save(f"{ITEM}/warp_ring.png")

wl = Image.new("RGBA", (16, 16))  # the linker: a gold wand with an ender pearl tip
wlp = wl.load()
for i in range(2, 12):
    wlp[i, 15 - i] = (230, 180, 40, 255)
    wlp[i + 1, 15 - i] = (170, 125, 25, 255)
for (x, y) in [(12, 2), (13, 2), (12, 3), (13, 3), (11, 3), (14, 3), (12, 1), (13, 4), (12, 4), (11, 2), (14, 2), (13, 1)]:
    wlp[x, y] = (30, 120, 100, 255)
wlp[12, 2] = (120, 230, 200, 255)
wl.save(f"{ITEM}/warp_linker.png")

sb = Image.new("RGBA", (16, 16))  # snowboard: a long board, side on
sbp = sb.load()
for x in range(16):
    for y in range(5, 11):
        if (x in (0, 15) and y in (5, 10)) or (x == 0 and y in (6, 9)) or (x == 15 and y in (6, 9)):
            continue
        base = (40, 110, 230, 255) if y in (7, 8) else (230, 235, 245, 255)
        if y in (5, 10):
            base = (25, 30, 45, 255)
        if 3 <= x <= 4 and y in (6, 9) or 11 <= x <= 12 and y in (6, 9):
            base = (30, 30, 30, 255)  # bindings
        sbp[x, y] = base
for x in (6, 7, 8, 9):
    sbp[x, 7] = (255, 210, 40, 255)  # a lightning stripe
sb.save(f"{ITEM}/snowboard.png")

rp = Image.new("RGBA", (16, 16))  # ring pickup: the ring with sparkles
rp.alpha_composite(ring.resize((12, 12), Image.NEAREST), (2, 2))
rpp = rp.load()
for (x, y) in [(1, 1), (14, 2), (13, 14), (2, 13)]:
    rpp[x, y] = (255, 255, 255, 255)
rp.save(f"{ITEM}/ring_pickup.png")

# ---- effect icon
e = Image.new("RGBA", (18, 18))
ep = e.load()
icon = monitor_icon("life").resize((16, 16), Image.NEAREST)
e.alpha_composite(icon, (1, 1))
e.save(f"{A}/textures/mob_effect/extra_life.png")

# ---- emerald radar: a handheld scanner with a green screen and a red antenna light
rd = Image.new("RGBA", (16, 16))
rdp = rd.load()
for y in range(4, 15):
    for x in range(3, 13):
        edge = x in (3, 12) or y in (4, 14)
        rdp[x, y] = (70, 75, 90, 255) if edge else (120, 125, 140, 255)
for y in range(6, 11):
    for x in range(5, 11):
        rdp[x, y] = (20, 70, 30, 255)
for (x, y) in [(7, 8), (8, 8), (8, 7), (9, 9), (6, 9)]:
    rdp[x, y] = (90, 255, 120, 255)
for y in range(1, 4):
    rdp[11, y] = (60, 60, 70, 255)
rdp[11, 0] = (255, 50, 40, 255)
for x in (5, 7, 9):
    rdp[x, 12] = (230, 200, 40, 255)
rd.save(f"{ITEM}/emerald_radar.png")

# ---- chili dog
cd = Image.new("RGBA", (16, 16))
cdp = cd.load()
for x in range(1, 15):
    for y in range(7, 13):
        if (x in (1, 14) and y in (7, 12)):
            continue
        cdp[x, y] = (215, 160, 85, 255) if y in (7, 8, 11, 12) else (190, 130, 60, 255)
for x in range(2, 14):
    cdp[x, 9] = (150, 60, 40, 255)
    cdp[x, 10] = (150, 60, 40, 255)
for x in range(2, 14):
    cdp[x, 8 if x % 3 else 7] = (180, 40, 20, 255)
    if x % 2 == 0:
        cdp[x, 6] = (200, 50, 25, 255)
for x in (4, 8, 11):
    cdp[x, 6] = (90, 170, 60, 255)
cd.save(f"{ITEM}/chili_dog.png")

# ---- Motobug (64 x 32, matching MotobugModel's boxes)
mb = Image.new("RGBA", (64, 32))
mbp = mb.load()
def box(u, v, w, h, d, side, top, bottom, front=None, back=None):
    regions = [((u + d, v), (w, d), top), ((u + d + w, v), (w, d), bottom),
               ((u, v + d), (d, h), side), ((u + d, v + d), (w, h), front or side),
               ((u + d + w, v + d), (d, h), side), ((u + d + w + d, v + d), (w, h), back or side)]
    for (x0, y0), (rw, rh), col in regions:
        for yy in range(rh):
            for xx in range(rw):
                c = col(xx, yy, rw, rh) if callable(col) else col
                mbp[x0 + xx, y0 + yy] = c
def shell(x, y, w, h):
    spot = (x - w // 2) ** 2 + (y - h // 2) ** 2 < 3 and (x + y) % 5 == 0
    base = (205, 30, 30, 255)
    if y == 0 or y == h - 1:
        base = (160, 20, 20, 255)
    return (30, 30, 35, 255) if spot else base
def top(x, y, w, d):
    if x in (w // 2 - 1, w // 2):
        return (40, 40, 45, 255)  # the line between the wing cases
    if (x, y) in ((1, 2), (5, 3), (2, 7), (6, 8), (1, 5)):
        return (255, 255, 255, 255)
    return (215, 35, 35, 255) if y > 0 else (170, 20, 20, 255)
box(0, 0, 8, 7, 11, shell, top, (60, 60, 70, 255), front=(150, 155, 170, 255), back=(150, 155, 170, 255))
def face(x, y, w, h):
    if y in (1, 2) and x in (1, 4):
        return (255, 255, 255, 255)
    if y in (1, 2) and x in (2, 3):
        return (20, 20, 25, 255)
    if y == 4 and 1 <= x <= 4:
        return (60, 60, 70, 255)
    return (40, 80, 200, 255)
box(0, 18, 6, 5, 3, (40, 80, 200, 255), (50, 95, 215, 255), (30, 60, 150, 255), front=face)
def wheel(x, y, w, h):
    return (35, 35, 40, 255) if (x + y) % 2 else (90, 90, 100, 255)
box(18, 18, 2, 5, 5, wheel, (35, 35, 40, 255), (35, 35, 40, 255), front=(35, 35, 40, 255), back=(35, 35, 40, 255))
box(32, 18, 2, 2, 3, (130, 130, 140, 255), (150, 150, 160, 255), (100, 100, 110, 255), back=(30, 30, 30, 255))
for u in (38, 42):
    box(u, 0, 1, 5, 1, (40, 40, 45, 255), (230, 200, 40, 255), (40, 40, 45, 255))
mb.save(f"{A}/textures/entity/motobug.png")

# ---- effect particles
PART = f"{A}/textures/particle"
os.makedirs(PART, exist_ok=True)
# wind: a soft streak, bright at the head (right), fading to the tail (left) and to the top/bottom edges
im = Image.new("RGBA", (32, 8))
pp = im.load()
for y in range(8):
    for x in range(32):
        a = (x / 31) ** 1.5 * max(0, 1 - abs(y - 3.5) / 4) ** 1.2
        pp[x, y] = (255, 255, 255, int(255 * a))
im.save(f"{PART}/wind.png")
# spray: small round droplets with a highlight
for i in range(4):
    im = Image.new("RGBA", (8, 8))
    pp = im.load()
    r = 2.2 + i * 0.5
    for y in range(8):
        for x in range(8):
            d = math.hypot(x - 3.5, y - 3.5)
            if d <= r:
                v = 0.75 + 0.25 * (1 - d / r)
                pp[x, y] = (int(255 * v), int(255 * v), 255, int(255 * min(1, (r - d) * 1.5)))
    pp[3, 2] = (255, 255, 255, 255)
    im.save(f"{PART}/spray_{i}.png")
# mist: soft puffs
for i in range(2):
    im = Image.new("RGBA", (16, 16))
    pp = im.load()
    rnd = random.Random(i)
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5) / 7.5
            a = max(0, 1 - d) ** 1.5 * (0.8 + 0.2 * rnd.random())
            pp[x, y] = (255, 255, 255, int(200 * a))
    im.save(f"{PART}/mist_{i}.png")
# shockwave: a soft ring
im = Image.new("RGBA", (64, 64))
pp = im.load()
for y in range(64):
    for x in range(64):
        d = math.hypot(x - 31.5, y - 31.5) / 31.5
        a = max(0, 1 - abs(d - 0.88) / 0.12) + 0.25 * max(0, 1 - abs(d - 0.7) / 0.2) * (d < 1)
        pp[x, y] = (255, 255, 255, int(255 * min(1, a)))
im.save(f"{PART}/shockwave.png")

# ======================================================================== Sonic gear sprites
def shade_mask(img, cells, base, light=1.3, dark=0.6, outline=0.42):
    """Fill cells with base, highlight up-left edges, shade down-right edges, outline the outside."""
    p = img.load()
    cs = set(cells)
    for (x, y) in cs:
        if not (0 <= x < 16 and 0 <= y < 16):
            continue
        out = any((x + dx, y + dy) not in cs for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        ul = (x - 1, y) not in cs or (x, y - 1) not in cs
        dr = (x + 1, y) not in cs or (x, y + 1) not in cs
        f = 1.0
        if out:
            f = outline if dr and not ul else (light if ul and not dr else 0.85)
        p[x, y] = shade(base, f)

def diag(x0, x1):  # a handle running up-right along x + y = 15
    return [(x, 15 - x) for x in range(x0, x1 + 1)] + [(x + 1, 15 - x) for x in range(x0, x1)]

CRYSTAL = (70, 225, 200, 255)
WOOD = (120, 80, 45, 255)

def tool(name, head):
    img = Image.new("RGBA", (16, 16))
    shade_mask(img, diag(1, 9), WOOD, outline=0.55)
    shade_mask(img, head, CRYSTAL)
    pp = img.load()
    for (x, y) in head[:3]:
        if 0 <= x < 16 and 0 <= y < 16:
            pp[x, y] = (230, 255, 250, 255)
    img.save(f"{ITEM}/{name}.png")

# (the Chaos Shard tools and armor are recoloured netherite, made at build time: see build.gradle)

# armor icons from row spans
def spans(rows):
    cells = []
    for y, segs in rows.items():
        for (a, b) in segs:
            cells += [(x, y) for x in range(a, b + 1)]
    return cells

ARMOR_ICONS = {
    "helmet": {3: [(4, 11)], 4: [(3, 12)], 5: [(2, 13)], 6: [(2, 13)], 7: [(2, 13)], 8: [(2, 5), (10, 13)], 9: [(2, 5), (10, 13)],
               10: [(2, 4), (11, 13)]},
    "chestplate": {2: [(1, 4), (11, 14)], 3: [(1, 5), (10, 14)], 4: [(1, 14)], 5: [(1, 14)], 6: [(1, 2), (4, 11), (13, 14)],
                   7: [(1, 2), (4, 11), (13, 14)], 8: [(4, 11)], 9: [(4, 11)], 10: [(4, 11)], 11: [(4, 11)], 12: [(4, 11)], 13: [(4, 11)]},
    "leggings": {2: [(3, 12)], 3: [(3, 12)], 4: [(3, 12)], 5: [(3, 6), (9, 12)], 6: [(3, 6), (9, 12)], 7: [(3, 6), (9, 12)],
                 8: [(3, 6), (9, 12)], 9: [(3, 6), (9, 12)], 10: [(3, 6), (9, 12)], 11: [(3, 6), (9, 12)], 12: [(3, 6), (9, 12)],
                 13: [(3, 6), (9, 12)]},
    "boots": {7: [(2, 5), (10, 13)], 8: [(2, 5), (10, 13)], 9: [(2, 5), (10, 13)], 10: [(1, 5), (10, 14)], 11: [(1, 5), (10, 14)],
              12: [(1, 5), (10, 14)]},
}
for piece, rows in {}.items():
    img = Image.new("RGBA", (16, 16))
    shade_mask(img, spans(rows), CRYSTAL)
    pp = img.load()
    # a darker facet line across the middle, like a cut gem
    cells = set(spans(rows))
    for (x, y) in cells:
        if (x + y) % 5 == 0 and pp[x, y][3] and pp[x, y][:3] == shade(CRYSTAL, 1.0)[:3]:
            pp[x, y] = shade(CRYSTAL, 0.8)
    img.save(f"{ITEM}/chaos_shard_{piece}.png")

# Air Shoes icon: white boots, red band, black soles, a jet glow at the heel
img = Image.new("RGBA", (16, 16))
boots = spans(ARMOR_ICONS["boots"])
shade_mask(img, boots, (240, 240, 245, 255))
pp = img.load()
for (x, y) in boots:
    if y == 9:
        pp[x, y] = (220, 30, 30, 255)
    if y == 12:
        pp[x, y] = (30, 30, 35, 255)
for (x, y) in [(1, 13), (14, 13), (2, 13), (13, 13)]:
    pp[x, y] = (255, 190, 60, 255)
img.save(f"{ITEM}/air_shoes.png")

# Piko Piko Hammer: red head with yellow ends, on a stick
img = Image.new("RGBA", (16, 16))
shade_mask(img, diag(1, 7), (200, 160, 110, 255), outline=0.55)
head, ends = [], []
for x in range(16):
    for y in range(16):
        u, v = (x - 11) + (y - 4), (x - 11) - (y - 4)
        if abs(u) <= 5 and abs(v) <= 3:
            (ends if abs(u) >= 4 else head).append((x, y))
shade_mask(img, head + ends, (225, 45, 70, 255))
pp = img.load()
for (x, y) in ends:
    if 0 <= x < 16 and 0 <= y < 16 and pp[x, y][3]:
        r, g, b, a = pp[x, y]
        pp[x, y] = (min(255, r + 30), min(255, int(g * 4)), 40, 255)
img.save(f"{ITEM}/piko_piko_hammer.png")

# Shovel Claws: a big white glove with two spikes
img = Image.new("RGBA", (16, 16))
glove = [(x, y) for x in range(16) for y in range(16) if (x - 7) ** 2 + (y - 9.5) ** 2 <= 22]
shade_mask(img, glove, (240, 240, 240, 255))
spikes = [(9, 4), (10, 3), (11, 2), (10, 4), (11, 3), (12, 2), (12, 1), (11, 6), (12, 5), (13, 4), (12, 6), (13, 5), (14, 4), (14, 3)]
shade_mask(img, spikes, (200, 205, 215, 255))
pp = img.load()
for x in range(4, 10):
    pp[x, 12] = (200, 200, 205, 255)  # cuff line
img.save(f"{ITEM}/shovel_claws.png")

def annulus(r0, r1, c=(7.5, 7.5)):
    return [(x, y) for x in range(16) for y in range(16) if r0 <= math.hypot(x - c[0], y - c[1]) <= r1]

# Inhibitor Ring: gold with a red band
img = Image.new("RGBA", (16, 16))
ring_cells = annulus(3.6, 6.6)
shade_mask(img, ring_cells, (240, 190, 50, 255))
pp = img.load()
for (x, y) in ring_cells:
    if abs(x - 7.5) < 1.6:
        pp[x, y] = (210, 30, 30, 255) if pp[x, y][3] else pp[x, y]
img.save(f"{ITEM}/inhibitor_ring.png")

# Dummy Ring Bomb: a ring... with a fuse and a red core
img = Image.new("RGBA", (16, 16))
shade_mask(img, annulus(3.2, 5.8, (7.5, 8.5)), (240, 195, 50, 255))
shade_mask(img, [(x, y) for x in range(16) for y in range(16) if math.hypot(x - 7.5, y - 8.5) < 2.2], (200, 30, 30, 255))
pp = img.load()
for (x, y) in [(12, 3), (13, 2), (13, 1)]:
    pp[x, y] = (60, 60, 60, 255)
pp[14, 0] = (255, 220, 80, 255)
img.save(f"{ITEM}/dummy_ring_bomb.png")

# Emerald Pouch: a leather sack with a green gem badge
img = Image.new("RGBA", (16, 16))
sack = [(x, y) for x in range(16) for y in range(16) if (x - 7.5) ** 2 / 36 + (y - 9.5) ** 2 / 30 <= 1 and y >= 4]
sack += [(x, y) for x in range(5, 11) for y in range(2, 5)]
shade_mask(img, sack, (140, 95, 55, 255))
pp = img.load()
for x in range(5, 11):
    pp[x, 5] = (90, 60, 35, 255)  # drawstring
shade_mask(img, [(7, 9), (8, 9), (6, 10), (7, 10), (8, 10), (9, 10), (7, 11), (8, 11)], (60, 230, 90, 255), outline=0.6)
img.save(f"{ITEM}/emerald_pouch.png")

# the guide: a blue book with a gold ring
img = Image.new("RGBA", (16, 16))
shade_mask(img, [(x, y) for x in range(3, 13) for y in range(1, 15)], (40, 80, 200, 255))
pp = img.load()
for y in range(1, 15):
    pp[3, y] = (25, 45, 120, 255)
    pp[12, y] = (235, 230, 215, 255)
for (x, y) in annulus(1.6, 2.8, (8, 7)):
    if 4 <= x <= 11:
        pp[x, y] = (245, 200, 50, 255)
img.save(f"{ITEM}/chaossuper_guide.png")

# ---- armor layers (64 x 32)
ARM = f"{A}/textures/models/armor"
os.makedirs(ARM, exist_ok=True)
def armor_layer(regions, colour, name, extra=None):
    im = Image.new("RGBA", (64, 32))
    pp = im.load()
    for (x0, y0, x1, y1) in regions:
        for y in range(y0, y1):
            for x in range(x0, x1):
                facet = ((x // 2 + y // 2) % 4)
                f = (1.15, 1.0, 0.9, 1.05)[facet]
                if x in (x0, x1 - 1) or y in (y0, y1 - 1):
                    f = 0.6
                pp[x, y] = shade(colour, f)
    if extra:
        extra(pp)
    im.save(f"{ARM}/{name}.png")
HEAD, BODY, ARMS, LEGS = (0, 0, 32, 16), (16, 16, 40, 32), (40, 16, 56, 32), (0, 16, 16, 32)
# Air Shoes: only the bottom of the legs is drawn (the shoe), the rest stays clear
im = Image.new("RGBA", (64, 32))
pp = im.load()
for x in range(0, 16):
    for y in range(27, 32):
        pp[x, y] = {27: (240, 240, 245, 255), 28: (215, 30, 30, 255), 29: (215, 30, 30, 255), 30: (240, 240, 245, 255),
                    31: (25, 25, 30, 255)}[y]
for x in range(8, 12):
    for y in range(16, 20):
        pp[x, y] = (25, 25, 30, 255)  # soles
im.save(f"{ARM}/air_shoes_layer_1.png")
im.save(f"{ARM}/air_shoes_layer_2.png")

# ================================================================== the movies
# Ring Bag: a brown drawstring sack with a gold ring peeking out
img = Image.new("RGBA", (16, 16))
sack = [(x, y) for x in range(16) for y in range(16) if ((x - 7.5) / 5.6) ** 2 + ((y - 10) / 5.2) ** 2 <= 1 and y >= 6]
sack += [(x, y) for x in range(6, 10) for y in range(4, 7)]
shade_mask(img, sack, (140, 95, 55, 255))
pp = img.load()
for x in range(5, 11):
    pp[x, 6] = (90, 55, 30, 255)  # the drawstring
for (x, y) in annulus(1.4, 2.6, (11.5, 3.5)):
    if 0 <= x < 16 and 0 <= y < 16:
        pp[x, y] = (250, 205, 60, 255) if (x + y) % 3 else (255, 240, 150, 255)
for (x, y) in [(6, 11), (9, 12), (7, 14)]:
    pp[x, y] = (175, 125, 75, 255)
img.save(f"{ITEM}/ring_bag.png")

# Sonic's Quill: a long blue spike crackling with light
img = Image.new("RGBA", (16, 16))
quill = []
for i in range(13):
    x, y = 2 + i, 13 - i
    quill += [(x, y), (x, y + 1), (x + 1, y + 1)] + ([(x - 1, y + 1), (x, y + 2)] if i < 8 else [])
shade_mask(img, quill, (40, 110, 235, 255))
pp = img.load()
for i in range(3, 12, 2):
    pp[2 + i, 13 - i] = (160, 215, 255, 255)
for (x, y) in [(13, 2), (14, 0), (12, 5), (4, 8), (9, 1), (15, 4)]:
    pp[x, y] = (210, 245, 255, 255)
img.save(f"{ITEM}/sonic_quill.png")

# Donut: pink icing and sprinkles
img = Image.new("RGBA", (16, 16))
shade_mask(img, annulus(2.0, 6.8), (205, 150, 85, 255))
pp = img.load()
for (x, y) in annulus(2.6, 6.0):
    if y <= 9 or (x + y) % 4:
        pp[x, y] = (245, 120, 175, 255) if (x * 3 + y) % 5 else (255, 170, 210, 255)
for (x, y), c in zip([(5, 4), (10, 4), (12, 8), (4, 9), (8, 11), (11, 11), (7, 3)],
                     [(255, 255, 255, 255), (90, 170, 255, 255), (255, 230, 60, 255), (120, 220, 120, 255),
                      (255, 255, 255, 255), (90, 170, 255, 255), (255, 230, 60, 255)]):
    pp[x, y] = c
img.save(f"{ITEM}/donut.png")

# Eggman drone (64 x 32, matching DroneModel): white pod, a dark band round the middle, red eye
dr = Image.new("RGBA", (64, 32))
mbp = dr.load()
def pod(x, y, w, h):
    if h > 2 and y in (h // 2, h // 2 - 1):
        return (45, 45, 55, 255)
    if (x + y) % 7 == 0:
        return (205, 205, 215, 255)
    return (235, 235, 242, 255)
def podface(x, y, w, h):
    return (45, 45, 55, 255) if y in (h // 2, h // 2 - 1) else (235, 235, 242, 255)
box(0, 0, 8, 8, 8, pod, (245, 245, 250, 255), (160, 160, 170, 255), front=podface)
def eye(x, y, w, h):
    return (255, 240, 220, 255) if (x, y) in ((1, 1), (2, 1)) else (225, 25, 20, 255)
box(32, 0, 4, 3, 1, (150, 15, 15, 255), (190, 20, 20, 255), (120, 10, 10, 255), front=eye)
box(32, 4, 1, 3, 1, (90, 90, 100, 255), (230, 30, 30, 255), (90, 90, 100, 255))
for u in (0, 14):
    box(u, 16, 3, 4, 4, (110, 110, 122, 255), (140, 140, 150, 255), (60, 60, 70, 255), front=(70, 70, 80, 255))
dr.save(f"{A}/textures/entity/eggman_drone.png")

# ================================================================== Metal Sonic (128 x 64, matching MetalSonicModel)
import hashlib as _h
def _n(x, y, salt):
    return int(_h.md5(f"{x},{y},{salt}".encode()).hexdigest()[:4], 16) / 65535
MS = Image.new("RGBA", (128, 64))
mbp = MS.load()
BL, BLD, BLL = (35, 95, 235, 255), (22, 66, 196, 255), (75, 145, 255, 255)
GR, GRD, GRL = (200, 202, 210, 255), (140, 142, 152, 255), (232, 232, 238, 255)
YE, YED = (252, 200, 30, 255), (226, 150, 18, 255)
RE, RED_, WH, BK = (232, 26, 30, 255), (170, 14, 22, 255), (242, 242, 246, 255), (24, 10, 16, 255)
def blue(salt):
    def f(x, y, w, h):
        r = _n(x // 2, y // 2, salt)
        return BLD if r < 0.28 else BLL if r > 0.9 else BL
    return f
def grey(salt):
    def f(x, y, w, h):
        r = _n(x, y, salt)
        return GRD if r < 0.18 else GRL if r > 0.88 else GR
    return f
# head 12x11x11 @ (0,0): face is blue up top, black where the visor sits, silver at the jaw
def head_front(x, y, w, h):
    if y <= 3:
        return blue("hf")(x, y, w, h)
    if y <= 7:
        return BK if 1 <= x <= w - 2 else BLD
    return GR if 2 <= x <= w - 3 else BLD
box(0, 0, 12, 11, 11, blue("hs"), blue("ht"), GRD, front=head_front, back=blue("hb"))
# visor 10x4x1 @ (48,0): a red band with two glowing eyes
def visor(x, y, w, h):
    if y in (1, 2):
        if x in (1, 2, 3, 6, 7, 8):
            return (255, 50, 45, 255) if y == 1 else (215, 20, 25, 255)
        return (120, 8, 14, 255)
    return BK
box(48, 0, 10, 4, 1, BK, BK, BK, front=visor)
# muzzle 6x3x2 @ (48,6)
def jaw(x, y, w, h):
    return GRD if y == h - 1 else GRL if y == 0 else GR
box(48, 6, 6, 3, 2, grey("mz"), GRL, GRD, front=jaw)
# ear 3x4x2 @ (72,0): yellow inside
def ear_front(x, y, w, h):
    return YE if 0 < x < w - 1 and y > 0 else BLD
box(72, 0, 3, 4, 2, blue("ea"), BL, BLD, front=ear_front)
# quills: top 6x2x8 @ (84,0); back A 8x4x6 @ (48,12); B 6x3x6 @ (76,12); C 4x2x6 @ (100,12)
box(84, 0, 6, 2, 8, blue("q1s"), blue("q1t"), BLD, front=BL, back=BLD)
box(48, 12, 8, 4, 6, blue("qas"), blue("qat"), BLD, front=BL, back=BLD)
box(76, 12, 6, 3, 6, blue("qbs"), blue("qbt"), BLD, front=BL, back=BLD)
box(100, 12, 4, 2, 6, blue("qcs"), blue("qct"), BLD, front=BL, back=BLD)
# body 7x6x5 @ (0,24)
box(0, 24, 7, 6, 5, blue("bs"), BLL, BLD, front=blue("bf"), back=blue("bb"))
# chest engine 4x4x1 @ (26,24): a yellow ring round a black intake
def engine(x, y, w, h):
    return BK if 1 <= x <= 2 and 1 <= y <= 2 else (YED if (x + y) % 3 == 0 else YE)
box(26, 24, 4, 4, 1, YED, YE, YED, front=engine)
# neck 2x2x2 @ (38,24), hips 4x2x3 @ (38,30): silver joints
box(38, 24, 2, 2, 2, GR, GRL, GRD)
box(38, 30, 4, 2, 3, grey("hp"), GRL, GRD)
# arm: upper 2x4x2 @ (0,36) silver, forearm 3x4x3 @ (10,36) blue, fist 5x4x5 @ (24,36) silver with a gold plate on top
box(0, 36, 2, 4, 2, grey("ua"), GRL, GRD)
box(10, 36, 3, 4, 3, blue("fa"), BLL, BLD)
def knuckles(x, y, w, h):
    return GRD if x in (1, 3) and y >= 1 else GR
def fist_side(x, y, w, h):
    return YE if y == 0 else GR if y < h - 1 else GRD
box(24, 36, 5, 4, 5, fist_side, YE, GRD, front=knuckles, back=fist_side)
# leg: upper 2x4x2 @ (46,36) silver, shin 4x4x4 @ (56,36) blue, shoe 5x3x7 @ (74,36) red with a white strap
box(46, 36, 2, 4, 2, grey("ul"), GRL, GRD)
box(56, 36, 4, 4, 4, blue("sh"), BLL, BLD)
def shoe(x, y, w, h):
    if y == h - 1:
        return GRD
    return WH if y == 1 else (RED_ if _n(x, y, "sh") < 0.2 else RE)
box(74, 36, 5, 3, 7, shoe, RE, (110, 110, 118, 255), front=shoe, back=shoe)
MS.save(f"{A}/textures/entity/metal_sonic.png")
# the glow layer: just the eyes
MSE = Image.new("RGBA", (128, 64))
src = MS.load(); dst = MSE.load()
for y in range(1, 5):
    for x in range(49, 59):
        c = src[x, y]
        if c[0] > 200 and c[1] < 80:
            dst[x, y] = c
MSE.save(f"{A}/textures/entity/metal_sonic_eyes.png")

# Metal Sonic Beacon: an Eggman remote with a red light
img = Image.new("RGBA", (16, 16))
shade_mask(img, [(x, y) for x in range(4, 12) for y in range(4, 15)], (70, 75, 90, 255))
pp = img.load()
for y in range(0, 5):
    pp[10, y] = (150, 150, 160, 255)
pp[10, 0] = (255, 40, 40, 255)
for (x, y) in [(6, 6), (7, 6), (6, 7), (7, 7)]:
    pp[x, y] = (40, 110, 240, 255)
for (x, y) in [(6, 10), (9, 10), (6, 12), (9, 12)]:
    pp[x, y] = (230, 200, 40, 255)
pp[8, 8] = (255, 60, 60, 255)
img.save(f"{ITEM}/metal_sonic_beacon.png")
