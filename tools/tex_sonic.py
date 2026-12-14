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
