import math
"""Gem art pipeline shared by make_textures.py and gen_data.py.

Every gem sprite comes from one of the hand-made source sprites in tools/sprites/ (each set's own design), recoloured
by swapping hue only: every pixel keeps its exact position, shade (value) and saturation, and pure blacks, whites
and greys (outlines and highlights) are left untouched.
"""
import colorsys
import os

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
SPRITES = os.path.join(HERE, "sprites")

COLORS = ["green", "red", "blue", "yellow", "cyan", "purple", "white"]
# target hue in degrees; white is handled separately
HUES = {"green": 125, "red": 358, "blue": 228, "yellow": 52, "cyan": 184, "purple": 280}

# set id -> (display name, source sprite, the colour the source is already in)
SETS = {
    "chaos": ("Chaos", "mania.png", "green"),
    "dark": ("Dark", "mania.png", "green"),
    "inverted": ("Inverted", "mania.png", "green"),
    "cyber": ("Cyber", "mania.png", "green"),
    "shard": ("Shard", "mania.png", "green"),
    "paradox": ("Paradox", "mania.png", "green"),
    "void": ("Void", "mania.png", "green"),
    "world": ("World", "mania.png", "green"),
    "wisp": ("Wisp", "mania.png", "green"),
    "crystal": ("Crystal", "mania.png", "green"),
}


def _px(img, fn):
    out = img.copy()
    p = out.load()
    for y in range(out.height):
        for x in range(out.width):
            r, g, b, a = p[x, y]
            if a == 0 or max(r, g, b) < 24:
                continue
            p[x, y] = fn(x, y, r, g, b, a, out.width, out.height)
    return out


def cyber(img):
    """Digital: its own colour, rendered on a screen - dark scanlines and a bright pixel grid."""
    def f(x, y, r, g, b, a, w, h):
        nr, ng, nb = int(r * 0.8), int(min(255, g * 0.8 + 35)), int(min(255, b * 0.8 + 25))
        if y % max(2, h // 8) == 0:
            nr, ng, nb = nr // 2, ng // 2, nb // 2
        if (x + y) % max(3, w // 5) == 0:
            nr, ng, nb = min(255, nr + 70), min(255, ng + 90), min(255, nb + 70)
        return (nr, ng, nb, a)
    return _px(img, f)


def shard(img):
    """A broken piece: keeps the colour but a corner is snapped off and dark cracks run through it."""
    def f(x, y, r, g, b, a, w, h):
        if x + (h - 1 - y) > (w + h) * 0.62:
            return (0, 0, 0, 0)
        if abs(x - y * 0.6 - w * 0.2) < 0.6 or abs((w - x) - y * 0.9) < 0.6:
            return (r // 3, g // 3, b // 3, a)
        return (min(255, r + 15), min(255, g + 15), min(255, b + 15), a)
    return _px(img, f)


def paradox(img):
    """A prism: its own colour, with the light split into a rainbow running across it."""
    import colorsys
    def f(x, y, r, g, b, a, w, h):
        v = (r + g + b) / (3 * 255)
        hue = ((x + y) / (w + h) * 1.4) % 1.0
        rr, gg, bb = colorsys.hsv_to_rgb(hue, 0.6, min(1.0, 0.35 + v * 0.9))
        k = 0.45
        return (int(r * (1 - k) + rr * 255 * k), int(g * (1 - k) + gg * 255 * k), int(b * (1 - k) + bb * 255 * k), a)
    return _px(img, f)


def void(img):
    """Swallowed by the void: its colour sunk nearly to black, washed purple, with starlight specks."""
    def f(x, y, r, g, b, a, w, h):
        if (x * 7 + y * 13) % 23 == 0:
            return (230, 210, 255, a)
        return (int(r * 0.35 + 25), int(g * 0.25 + 5), int(b * 0.35 + 40), a)
    return _px(img, f)


def invert(img):
    """Inverted Emeralds: every colour in negative (outlines stay black so the gem still reads)."""
    out = img.copy()
    p = out.load()
    for y in range(out.height):
        for x in range(out.width):
            r, g, b, a = p[x, y]
            if a == 0 or max(r, g, b) < 24:
                continue
            p[x, y] = (255 - r, 255 - g, 255 - b, a)
    return out


def world(img):
    """A World Ring: the gem hollowed into a ring, with a gold rim around its colour."""
    def f(x, y, r, g, b, a, w, h):
        cx, cy = (w - 1) / 2, (h - 1) / 2
        d = math.hypot((x - cx) / (w / 2), (y - cy) / (h / 2))
        if d < 0.38:
            return (0, 0, 0, 0)
        if d < 0.5 or d > 0.85:
            return (min(255, 200 + r // 6), min(255, 160 + g // 8), 40, a)
        return (min(255, r + 20), min(255, g + 20), min(255, b + 20), a)
    return _px(img, f)


def wisp(img):
    """A Wisp Core: glowing energy, brighter towards a white-hot middle."""
    def f(x, y, r, g, b, a, w, h):
        cx, cy = (w - 1) / 2, (h - 1) / 2
        d = math.hypot((x - cx) / (w / 2), (y - cy) / (h / 2))
        k = max(0.0, 1 - d * 1.4)
        return (int(min(255, r * 1.2 + 255 * k)), int(min(255, g * 1.2 + 255 * k)), int(min(255, b * 1.2 + 255 * k)), a)
    return _px(img, f)


def crystal(img):
    """A Chaos Crystal: icy and pale, with sharp light streaks."""
    def f(x, y, r, g, b, a, w, h):
        nr, ng, nb = int(r * 0.6 + 90), int(g * 0.6 + 100), int(min(255, b * 0.6 + 120))
        if (x - y) % max(4, w // 3) == 0:
            nr, ng, nb = 255, 255, 255
        return (min(255, nr), min(255, ng), min(255, nb), a)
    return _px(img, f)


def finish(set_id, img):
    fx = {"dark": darken, "inverted": invert, "cyber": cyber, "shard": shard, "paradox": paradox, "void": void, "world": world, "wisp": wisp,
          "crystal": crystal}.get(set_id)
    return fx(img) if fx else img


def darken(img):
    """Dark Chaos Emeralds: the same gem, drained toward a deep violet-black. Shading order is kept, highlights dim."""
    out = img.copy()
    p = out.load()
    for y in range(out.height):
        for x in range(out.width):
            r, g, b, a = p[x, y]
            if a == 0:
                continue
            h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
            if s < 0.12:  # highlights and outlines -> a cold violet glint
                nr, ng, nb = colorsys.hsv_to_rgb(0.76, 0.45, 0.12 + 0.55 * v ** 2)
            else:
                nr, ng, nb = colorsys.hsv_to_rgb(h, min(1, s * 1.05 + 0.1), 0.05 + 0.45 * v ** 1.6)
            p[x, y] = (round(nr * 255), round(ng * 255), round(nb * 255), a)
    return out


def source(name):
    return Image.open(os.path.join(SPRITES, name)).convert("RGBA")


def _neutral(r, g, b):
    h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
    return s < 0.12 or v < 0.06


def recolor_px(px, target, src_hue=None):
    r, g, b, a = px
    if a == 0 or _neutral(r, g, b):
        return px
    h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
    if target == "white":
        s2 = s * 0.10
        v2 = 0.62 + 0.38 * v
        nr, ng, nb = colorsys.hsv_to_rgb(0.58, s2, v2)
    else:
        nh = HUES[target] / 360
        v2 = v
        if target == "blue":
            v2 = min(1, v * 0.95)
        if target == "yellow":
            v2 = min(1, v * 1.08 + 0.04)
        nr, ng, nb = colorsys.hsv_to_rgb(nh, s, v2)
    return (round(nr * 255), round(ng * 255), round(nb * 255), a)


def recolor(img, target, native=None):
    if target == native:
        return img.copy()
    out = img.copy()
    p = out.load()
    for y in range(out.height):
        for x in range(out.width):
            p[x, y] = recolor_px(p[x, y], target)
    return out


def set_sprite(set_id, color):
    name, file, native = SETS[set_id]
    img = recolor(source(file), color, native)
    return finish(set_id, img)


def fractured(set_id):
    """The set's gem split into seven shards, one per emerald colour, with dark cracks between them."""
    name, file, native = SETS[set_id]
    base = source(file)
    w, h = base.size
    cx, cy = (w - 1) / 2, (h - 1) / 2
    import math
    wedge = {}
    for y in range(h):
        for x in range(w):
            ang = (math.atan2(y - cy, x - cx) + math.pi / 2) % (2 * math.pi)
            wedge[(x, y)] = int(ang / (2 * math.pi) * 7) % 7
    out = base.copy()
    p = out.load()
    src = base.load()
    for y in range(h):
        for x in range(w):
            if src[x, y][3] == 0:
                continue
            c = COLORS[wedge[(x, y)]]
            px = recolor_px(src[x, y], c) if c != native else src[x, y]
            # crack: a pixel whose right or lower neighbour is in another shard
            crack = any(0 <= x + dx < w and 0 <= y + dy < h and src[x + dx, y + dy][3] and wedge[(x + dx, y + dy)] != wedge[(x, y)]
                        for dx, dy in ((1, 0), (0, 1)))
            if crack and not _neutral(*src[x, y][:3]):
                px = (max(0, px[0] // 3), max(0, px[1] // 3), max(0, px[2] // 3), 255)
            p[x, y] = px
    return finish(set_id, out)


def outline_recolor(img, rgb):
    """Replaces the black outline (black pixels that touch the transparent edge) with a colour."""
    out = img.copy()
    p = out.load()
    src = img.load()
    w, h = img.size

    def clear(x, y):
        return not (0 <= x < w and 0 <= y < h) or src[x, y][3] == 0

    for y in range(h):
        for x in range(w):
            r, g, b, a = src[x, y]
            if a and r < 20 and g < 20 and b < 20 and any(clear(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                p[x, y] = rgb + (255,)
    return out


def true_emerald(color):
    """True Chaos Emeralds: the Chaos Emerald, ringed by a glowing white-gold outline."""
    g = recolor(source("mania.png"), color, "green")
    w, h = g.size
    out = Image.new("RGBA", (w, h))
    out.alpha_composite(g)
    p = out.load()
    src = g.load()
    for y in range(h):
        for x in range(w):
            if src[x, y][3]:
                continue
            n = sum(1 for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)) if 0 <= x + dx < w and 0 <= y + dy < h and src[x + dx, y + dy][3])
            if n:
                p[x, y] = (255, 236, 150, 255) if (x + y) % 2 else (255, 255, 230, 255)
    return out


def sol_emerald(color):
    """Sol Emeralds: the Classic cut, ringed in sun-gold, with four rays."""
    g = recolor(source("classic.png"), color, "green")
    g = outline_recolor(g, (230, 150, 20))
    out = Image.new("RGBA", (16, 16))
    out.alpha_composite(g, (1, 1))
    p = out.load()
    for (x, y) in ((0, 0), (15, 0), (0, 15), (15, 15), (1, 1), (14, 1), (1, 14), (14, 14)):
        if p[x, y][3] == 0:
            p[x, y] = (255, 200, 40, 255) if x in (0, 15) else (255, 230, 120, 255)
    return out


def time_stone(color):
    """Time Stones (Sonic CD): the Mega cut, set in a silver bezel."""
    g = recolor(source("mega.png"), color, "green")
    return outline_recolor(g, (150, 156, 176))


def phantom_ruby():
    """The Phantom Ruby: the Grand cut in deep crimson, its greys turned to a dark violet core."""
    g = source("grand.png")
    out = g.copy()
    p = out.load()
    for y in range(out.height):
        for x in range(out.width):
            r, gg, b, a = p[x, y]
            if a == 0:
                continue
            h, s, v = colorsys.rgb_to_hsv(r / 255, gg / 255, b / 255)
            if s < 0.12 and v < 0.9:  # the grey facets -> violet shadow
                nr, ng, nb = colorsys.hsv_to_rgb(0.8, 0.55, v * 0.55)
            elif s < 0.12:
                continue
            else:
                nr, ng, nb = colorsys.hsv_to_rgb(0.955, min(1, s * 1.05), v * 0.92)
            p[x, y] = (round(nr * 255), round(ng * 255), round(nb * 255), a)
    return out


def master_emerald():
    """The Master Emerald: the Grand cut in a deep, old green."""
    g = source("grand.png")
    out = g.copy()
    p = out.load()
    for y in range(out.height):
        for x in range(out.width):
            r, gg, b, a = p[x, y]
            if a == 0 or _neutral(r, gg, b):
                continue
            h, s, v = colorsys.rgb_to_hsv(r / 255, gg / 255, b / 255)
            nr, ng, nb = colorsys.hsv_to_rgb(0.385, s, v * 0.9)
            p[x, y] = (round(nr * 255), round(ng * 255), round(nb * 255), a)
    return out


# ------------------------------------------------------------------ animation

def glint(img, hold=70):
    """A shine that sweeps across the gem every few seconds. Frame 0 is the untouched sprite.
    Returns (vertical frame strip, mcmeta dict)."""
    w, h = img.size
    frames = [img]
    src = img.load()
    for k in range(-2, w + h, 2):
        f = img.copy()
        p = f.load()
        for y in range(h):
            for x in range(w):
                if src[x, y][3] == 0:
                    continue
                d = (x + y) - k
                if d in (0, 1):
                    t = 0.75 if d == 0 else 0.45
                    r, g, b, a = src[x, y]
                    p[x, y] = (round(r + (255 - r) * t), round(g + (255 - g) * t), round(b + (255 - b) * t), a)
        frames.append(f)
    strip = Image.new("RGBA", (w, h * len(frames)))
    for i, f in enumerate(frames):
        strip.alpha_composite(f, (0, i * h))
    mcmeta = {"animation": {"frametime": 1, "interpolate": False, "width": w, "height": h,
                            "frames": [{"index": 0, "time": hold}] + list(range(1, len(frames)))}}
    return strip, mcmeta


# ------------------------------------------------------------------ 3D models

def extruded_model(img, texture):
    """A 3D item model in the sprite's exact shape: every pixel is a column, thicker toward the middle of the gem
    (so it bulges like a cut stone). Fronts show the sprite itself; sides take the colour of their edge pixel."""
    from scipy import ndimage
    import numpy as np
    w, h = img.size
    a = np.array(img)[..., 3] > 0
    dist = ndimage.distance_transform_cdt(np.pad(a, 1), metric="chessboard")[1:-1, 1:-1]
    unit = 14.0 / max(w, h)
    ox = (16 - w * unit) / 2
    oy = (16 - h * unit) / 2
    uw, vh = 16.0 / w, 16.0 / h

    def half(d):
        return unit * (0.5 + 0.55 * min(d - 1, 4))

    els = []
    for y in range(h):
        x = 0
        while x < w:
            if not a[y, x]:
                x += 1
                continue
            d = dist[y, x]
            x1 = x
            while x1 + 1 < w and a[y, x1 + 1] and dist[y, x1 + 1] == d:
                x1 += 1
            t = half(d)
            fx0, fx1 = ox + x * unit, ox + (x1 + 1) * unit
            fy0, fy1 = oy + (h - y - 1) * unit, oy + (h - y) * unit
            u0, u1, v0, v1 = x * uw, (x1 + 1) * uw, y * vh, (y + 1) * vh
            r = lambda v: round(v, 4)
            els.append({
                "from": [r(fx0), r(fy0), r(8 - t)], "to": [r(fx1), r(fy1), r(8 + t)],
                "faces": {
                    "south": {"uv": [r(u0), r(v0), r(u1), r(v1)], "texture": "#gem"},
                    "north": {"uv": [r(u1), r(v0), r(u0), r(v1)], "texture": "#gem"},
                    "east": {"uv": [r(u1 - uw), r(v0), r(u1), r(v1)], "texture": "#gem"},
                    "west": {"uv": [r(u0), r(v0), r(u0 + uw), r(v1)], "texture": "#gem"},
                    "up": {"uv": [r(u0), r(v0), r(u1), r(v1)], "texture": "#gem"},
                    "down": {"uv": [r(u0), r(v0), r(u1), r(v1)], "texture": "#gem"},
                }})
            x = x1 + 1
    return {
        "gui_light": "front",
        "textures": {"gem": texture, "particle": texture},
        "elements": els,
        "display": {
            "gui": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
            "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
            "head": {"rotation": [0, 180, 0], "translation": [0, 13, 7], "scale": [1, 1, 1]},
            "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 3, 1], "scale": [0.55, 0.55, 0.55]},
            "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 3, 1], "scale": [0.55, 0.55, 0.55]},
            "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
            "firstperson_lefthand": {"rotation": [0, 90, -25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
        },
    }


def facet_uvs(img):
    """For the brilliant-cut mesh: UV points (0..1) of pixels in this sprite's palette, lightest to darkest, so each
    facet of the mesh can take one of the gem's own colours."""
    w, h = img.size
    p = img.load()
    seen = {}
    for y in range(h):
        for x in range(w):
            r, g, b, a = p[x, y]
            if a == 0 or (r < 20 and g < 20 and b < 20):
                continue
            if (r, g, b) not in seen:
                seen[(r, g, b)] = (x, y)
    cols = sorted(seen, key=lambda c: -(0.3 * c[0] + 0.59 * c[1] + 0.11 * c[2]))
    pts = [((seen[c][0] + 0.5) / w, (seen[c][1] + 0.5) / h) for c in cols]
    while len(pts) < 5:
        pts.append(pts[-1])
    # lightest, light, mid, dark, darkest
    n = len(pts)
    pick = [0, max(1, n // 5), n // 2, max(0, n - 2), n - 1]
    return [pts[i] for i in pick]
