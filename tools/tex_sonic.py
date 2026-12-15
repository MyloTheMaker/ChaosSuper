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
