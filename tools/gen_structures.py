#!/usr/bin/env python3
"""Builds ChaosSuper's structure templates (.nbt) with nbtlib:  pip install nbtlib;  python3 tools/gen_structures.py

Emerald Shrine (ruined altar, the chest can hold a Chaos Emerald... or a fake), Green Hill Outpost (checkered
platform with springs, rings, monitors, a star post and a goal sign) and Snowy Lodge (a little cabin with a snowboard).
"""
import os
import random

from nbtlib import File, Compound, List, Int, String, Double, Float, Byte

NS = "chaossuper"
OUT = f"src/main/resources/data/{NS}/structure"
DATA_VERSION = 3955  # 1.21.1


class Template:
    def __init__(self, sx, sy, sz):
        self.size = (sx, sy, sz)
        self.blocks = {}
        self.nbt = {}
        self.entities = []

    def set(self, x, y, z, name, props=None, nbt=None):
        if not (0 <= x < self.size[0] and 0 <= y < self.size[1] and 0 <= z < self.size[2]):
            return
        if ":" not in name:
            name = "minecraft:" + name
        self.blocks[(x, y, z)] = (name, tuple(sorted((props or {}).items())))
        if nbt is not None:
            self.nbt[(x, y, z)] = nbt
        else:
            self.nbt.pop((x, y, z), None)

    def fill(self, x0, y0, z0, x1, y1, z1, name, props=None):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                for z in range(z0, z1 + 1):
                    self.set(x, y, z, name, props)

    def entity(self, x, y, z, nbt):
        self.entities.append((x, y, z, nbt))

    def save(self, name):
        palette, index, blocks = [], {}, []
        for pos in sorted(self.blocks):
            key = self.blocks[pos]
            if key not in index:
                index[key] = len(palette)
                c = Compound({"Name": String(key[0])})
                if key[1]:
                    c["Properties"] = Compound({k: String(v) for k, v in key[1]})
                palette.append(c)
            b = Compound({"pos": List[Int]([Int(pos[0]), Int(pos[1]), Int(pos[2])]), "state": Int(index[key])})
            if pos in self.nbt:
                b["nbt"] = self.nbt[pos]
            blocks.append(b)
        ents = []
        for x, y, z, n in self.entities:
            n = Compound(n)
            n["Pos"] = List[Double]([Double(x), Double(y), Double(z)])
            ents.append(Compound({"pos": List[Double]([Double(x), Double(y), Double(z)]),
                                  "blockPos": List[Int]([Int(int(x)), Int(int(y)), Int(int(z))]), "nbt": n}))
        root = Compound({
            "DataVersion": Int(DATA_VERSION),
            "size": List[Int]([Int(s) for s in self.size]),
            "palette": List[Compound](palette),
            "blocks": List[Compound](blocks),
            "entities": List[Compound](ents),
        })
        os.makedirs(OUT, exist_ok=True)
        File(root, gzipped=True).save(f"{OUT}/{name}.nbt")
        print(f"{name}: {len(blocks)} blocks, {len(palette)} states")


def chest(table, facing):
    return ("chest", {"facing": facing, "type": "single", "waterlogged": "false"},
            Compound({"id": String("minecraft:chest"), "LootTable": String(f"{NS}:chests/{table}")}))


def place(t, x, y, z, spec):
    name, props, nbt = spec
    t.set(x, y, z, name, props, nbt)


# ------------------------------------------------------------------ Emerald Shrine (11 x 8 x 11)
def emerald_shrine():
    r = random.Random(7)
    t = Template(11, 8, 11)
    t.fill(0, 1, 0, 10, 7, 10, "air")
    for x in range(11):
        for z in range(11):
            edge = x in (0, 10) or z in (0, 10)
            if edge:
                t.set(x, 0, z, f"{NS}:" + r.choice(["shrine_bricks", "shrine_bricks", "cracked_shrine_bricks"]))
            else:
                t.set(x, 0, z, f"{NS}:shrine_tiles")
    # the dais and its four stairways
    t.fill(4, 1, 4, 6, 1, 6, f"{NS}:chiseled_shrine_bricks")
    for (x, z, f) in ((5, 3, "south"), (5, 7, "north"), (3, 5, "east"), (7, 5, "west")):
        t.set(x, 1, z, f"{NS}:shrine_brick_stairs", {"facing": f, "half": "bottom", "shape": "straight", "waterlogged": "false"})
    t.set(5, 2, 5, f"{NS}:emerald_pedestal", {"lit": "false"})
    # pillars at the corners: two of them broken
    for (x, z, h) in ((1, 1, 6), (9, 1, 4), (1, 9, 3), (9, 9, 6)):
        t.fill(x, 1, z, x, h, z, f"{NS}:shrine_pillar", {"axis": "y"})
        if h == 6:
            t.set(x, 7, z, f"{NS}:chiseled_shrine_bricks")
        else:
            t.set(x, h + 1, z, f"{NS}:shrine_brick_slab", {"type": "bottom", "waterlogged": "false"})
    # low ruined walls on two sides
    for x in range(2, 9):
        if r.random() < 0.75:
            t.set(x, 1, 1, f"{NS}:shrine_brick_wall", {"up": "true", "east": "low", "west": "low", "north": "none", "south": "none",
                                                      "waterlogged": "false"})
    for z in range(2, 9):
        if r.random() < 0.6:
            t.set(9, 1, z, f"{NS}:shrine_brick_wall", {"up": "true", "north": "low", "south": "low", "east": "none", "west": "none",
                                                      "waterlogged": "false"})
    place(t, 8, 1, 7, chest("emerald_shrine", "west"))
    # a few loose rings
    for (x, y, z) in ((3, 2, 2), (5, 2, 2), (7, 2, 2), (2, 2, 7), (2, 2, 5)):
        t.set(x, y, z, f"{NS}:ring_pickup")
    t.save("emerald_shrine")


# ------------------------------------------------------------------ Green Hill Outpost (15 x 9 x 9)
def green_hill_outpost():
    t = Template(15, 9, 9)
    t.fill(0, 1, 0, 14, 8, 8, "air")
    for x in range(15):
        for z in range(9):
            light = ((x // 2) + (z // 2)) % 2 == 0
            t.set(x, 0, z, f"{NS}:light_checkered_soil" if light else f"{NS}:checkered_soil")
    # grass trim on the long edges
    for x in range(15):
        t.set(x, 1, 0, "short_grass")
        t.set(x, 1, 8, "short_grass")
    for x in (0, 4, 7, 11, 14):
        t.set(x, 1, 0, "sunflower", {"half": "lower"})
        t.set(x, 2, 0, "sunflower", {"half": "upper"})
    # start: a star post, then dash panels into a spring and an arc of rings
    t.set(1, 1, 4, f"{NS}:star_post", {"active": "false"})
    for x in (3, 4):
        t.set(x, 1, 4, f"{NS}:dash_panel", {"facing": "east"})
    t.set(6, 1, 4, f"{NS}:yellow_spring")
    for i, (x, y) in enumerate(((5, 3), (6, 5), (7, 6), (8, 6), (9, 5), (10, 3))):
        t.set(x, y, 4, f"{NS}:ring_pickup")
    for x in (2, 3, 4, 5):
        t.set(x, 2, 2, f"{NS}:ring_pickup")
        t.set(x, 2, 6, f"{NS}:ring_pickup")
    t.set(9, 1, 2, f"{NS}:red_spring")
    # monitors by the goal
    t.set(11, 1, 6, f"{NS}:ring_monitor")
    t.set(12, 1, 6, f"{NS}:speed_monitor")
    t.set(11, 1, 2, f"{NS}:shield_monitor")
    t.set(13, 1, 4, f"{NS}:goal_sign", {"facing": "west", "face": "0"})
    place(t, 13, 1, 7, chest("green_hill_outpost", "west"))
    t.save("green_hill_outpost")


# ------------------------------------------------------------------ Snowy Lodge (9 x 7 x 9)
def snowy_lodge():
    t = Template(9, 7, 9)
    t.fill(0, 1, 0, 8, 6, 8, "air")
    t.fill(0, 0, 0, 8, 0, 8, "snow_block")
    t.fill(1, 0, 1, 7, 0, 7, "spruce_planks")
    for (x, z) in ((1, 1), (7, 1), (1, 7), (7, 7)):
        t.fill(x, 1, z, x, 4, z, "stripped_spruce_log", {"axis": "y"})
    for y in range(1, 5):
        for i in range(2, 7):
            for (x, z) in ((i, 1), (i, 7), (1, i), (7, i)):
                window = y in (2, 3) and i in (3, 5)
                door = (x, z) == (4, 7) and y in (1, 2)
                if door:
                    continue
                t.set(x, y, z, "glass_pane" if window else "spruce_planks",
                      {"north": "false", "south": "false", "east": "true", "west": "true", "waterlogged": "false"} if window and z in (1, 7)
                      else {"north": "true", "south": "true", "east": "false", "west": "false", "waterlogged": "false"} if window else None)
    # roof: spruce stairs on two sides, slabs on the ridge
    for x in range(0, 9):
        t.set(x, 5, 0, "spruce_stairs", {"facing": "south", "half": "bottom", "shape": "straight", "waterlogged": "false"})
        t.set(x, 5, 8, "spruce_stairs", {"facing": "north", "half": "bottom", "shape": "straight", "waterlogged": "false"})
        t.fill(x, 5, 1, x, 5, 7, "spruce_planks")
        t.fill(x, 6, 2, x, 6, 6, "spruce_slab", {"type": "bottom", "waterlogged": "false"})
        t.fill(x, 6, 2, x, 6, 6, "snow", {"layers": "1"}) if False else None
    t.set(4, 4, 4, "lantern", {"hanging": "true", "waterlogged": "false"})
    place(t, 2, 1, 2, chest("snowy_lodge", "south"))
    t.set(6, 1, 2, "campfire", {"facing": "south", "lit": "false", "signal_fire": "false", "waterlogged": "false"})
    t.set(2, 1, 6, "white_wool")
    t.set(3, 1, 6, "white_wool")
    t.save("snowy_lodge")


COLORS = ["green", "red", "blue", "yellow", "cyan", "purple", "white"]
import math


def pedestal(t, x, y, z, gem=None):
    if gem:
        t.set(x, y, z, f"{NS}:emerald_pedestal", {"lit": "true"},
              Compound({"id": String(f"{NS}:emerald_pedestal"), "Gem": Compound({"id": String(gem), "count": Int(1)})}))
    else:
        t.set(x, y, z, f"{NS}:emerald_pedestal", {"lit": "false"})


def disc(t, cx, cz, r, y, block, props=None):
    for x in range(t.size[0]):
        for z in range(t.size[2]):
            if (x - cx) ** 2 + (z - cz) ** 2 <= r * r + 0.5:
                t.set(x, y, z, block, props)


# ------------------------------------------------------------------ Hidden Palace Altar (15 x 9 x 15), one per emerald colour
def emerald_altar(color):
    r = random.Random(11)
    t = Template(15, 9, 15)
    c = 7
    for x in range(15):
        for z in range(15):
            if (x - c) ** 2 + (z - c) ** 2 <= 49.5:
                t.fill(x, 1, z, x, 8, z, "air")
    disc(t, c, c, 7, 0, f"{NS}:shrine_bricks")
    disc(t, c, c, 6, 0, f"{NS}:shrine_tiles")
    disc(t, c, c, 2, 0, f"{NS}:chiseled_shrine_bricks")
    disc(t, c, c, 2, 1, f"{NS}:shrine_brick_slab", {"type": "bottom", "waterlogged": "false"})
    t.set(c, 1, c, f"{NS}:chaos_crystal_block")
    t.set(c, 2, c, f"{NS}:emerald_pedestal", {"lit": "false"})
    # seven pedestals in a ring, the emeralds' places; one still holds its emerald
    for i, col in enumerate(COLORS):
        a = -math.pi / 2 + i * 2 * math.pi / 7
        x, z = round(c + math.cos(a) * 5), round(c + math.sin(a) * 5)
        t.set(x, 0, z, f"{NS}:chiseled_shrine_bricks")
        pedestal(t, x, 1, z, f"{NS}:{col}_chaos_emerald" if col == color else None)
    # four broken pillars
    for (x, z, h) in ((2, 2, 5), (12, 2, 3), (2, 12, 6), (12, 12, 4)):
        t.fill(x, 1, z, x, h, z, f"{NS}:shrine_pillar", {"axis": "y"})
        t.set(x, h + 1, z, f"{NS}:chiseled_shrine_bricks" if h >= 5 else f"{NS}:shrine_brick_slab",
              None if h >= 5 else {"type": "bottom", "waterlogged": "false"})
    # cracks and moss
    for _ in range(18):
        x, z = r.randrange(15), r.randrange(15)
        if (x - c) ** 2 + (z - c) ** 2 <= 49 and t.blocks.get((x, 0, z), ("",))[0] == f"{NS}:shrine_tiles":
            t.set(x, 0, z, f"{NS}:cracked_shrine_bricks" if r.random() < 0.6 else "moss_block")
    place(t, c, 1, 13, chest("emerald_shrine", "north"))
    t.save(f"emerald_altar_{color}")


# ------------------------------------------------------------------ Chaos Crystal Geode (15 x 15 x 15), underground
def emerald_geode():
    r = random.Random(5)
    t = Template(15, 15, 15)
    c = 7
    for x in range(15):
        for y in range(15):
            for z in range(15):
                d = math.sqrt((x - c) ** 2 + ((y - c) * 1.15) ** 2 + (z - c) ** 2)
                if d > 7.2:
                    continue
                if d > 6.2:
                    t.set(x, y, z, "smooth_basalt")
                elif d > 5.2:
                    t.set(x, y, z, "calcite")
                elif d > 4.3:
                    t.set(x, y, z, f"{NS}:deepslate_chaos_ore" if r.random() < 0.18 else f"{NS}:chaos_crystal_block")
                else:
                    t.set(x, y, z, "air")
    # a flat floor with a pedestal at the heart, and crystals growing in from the walls
    for x in range(15):
        for z in range(15):
            if (x - c) ** 2 + (z - c) ** 2 <= 12:
                t.set(x, 4, z, f"{NS}:chaos_crystal_block")
    t.set(c, 5, c, f"{NS}:emerald_pedestal", {"lit": "false"})
    for _ in range(26):
        x, y, z = r.randrange(3, 12), r.randrange(5, 12), r.randrange(3, 12)
        if t.blocks.get((x, y, z), ("",))[0] != "minecraft:air":
            continue
        for (dx, dy, dz, f) in ((0, -1, 0, "up"), (0, 1, 0, "down"), (1, 0, 0, "west"), (-1, 0, 0, "east"), (0, 0, 1, "north"), (0, 0, -1, "south")):
            if t.blocks.get((x + dx, y + dy, z + dz), ("",))[0] == f"{NS}:chaos_crystal_block":
                t.set(x, y, z, "amethyst_cluster", {"facing": f, "waterlogged": "false"})
                break
    place(t, c + 2, 5, c, chest("emerald_geode", "west"))
    t.save("emerald_geode")


# ------------------------------------------------------------------ Ruined Emerald Tower (9 x 17 x 9): real or fake?
def emerald_tower(real):
    r = random.Random(3)
    t = Template(9, 17, 9)
    t.fill(0, 1, 0, 8, 16, 8, "air")
    t.fill(0, 0, 0, 8, 0, 8, f"{NS}:shrine_stone")
    t.fill(1, 0, 1, 7, 0, 7, f"{NS}:shrine_tiles")
    top = [13, 14, 12, 15, 13, 11, 14]
    for y in range(1, 16):
        for i in range(1, 8):
            for (x, z) in ((i, 1), (i, 7), (1, i), (7, i)):
                if y > top[(x + z) % 7]:
                    continue
                door = (x, z) == (4, 7) and y <= 2
                window = y % 4 == 3 and i == 4
                if door or window:
                    continue
                t.set(x, y, z, f"{NS}:" + ("cracked_shrine_bricks" if r.random() < 0.25 else "shrine_bricks"))
    for y in range(1, 11):
        t.set(4, y, 2, "ladder", {"facing": "south", "waterlogged": "false"})
    t.fill(2, 11, 2, 6, 11, 6, f"{NS}:shrine_brick_slab", {"type": "top", "waterlogged": "false"})
    t.set(4, 11, 2, "air")
    t.set(4, 11, 4, f"{NS}:chiseled_shrine_bricks")
    pedestal(t, 4, 12, 4, f"{NS}:green_chaos_emerald" if real else f"{NS}:fake_green_chaos_emerald")
    place(t, 2, 1, 2, chest("emerald_shrine", "east"))
    for _ in range(10):
        x, z = r.randrange(0, 9), r.randrange(0, 9)
        if t.blocks.get((x, 1, z), ("",))[0] == "minecraft:air":
            t.set(x, 1, z, f"{NS}:cracked_shrine_bricks")
    t.save("emerald_tower_real" if real else "emerald_tower_fake")


# ------------------------------------------------------------------ Angel Island Altar (21 x 14 x 21): the Master Emerald
def master_emerald_altar():
    t = Template(21, 14, 21)
    t.fill(0, 1, 0, 20, 13, 20, "air")
    tiers = [(0, 20, f"{NS}:shrine_stone"), (2, 18, f"{NS}:shrine_bricks"), (4, 16, f"{NS}:shrine_bricks"), (6, 14, f"{NS}:shrine_tiles"),
             (8, 12, f"{NS}:chiseled_shrine_bricks")]
    for y, (a, b, block) in enumerate(tiers):
        t.fill(a, y, a, b, y, b, block)
    # a staircase up the south face
    for y in range(1, 5):
        z = 20 - 2 * y + 1
        for x in range(9, 12):
            t.set(x, y, z, f"{NS}:shrine_brick_stairs", {"facing": "north", "half": "bottom", "shape": "straight", "waterlogged": "false"})
    # the Master Emerald on top, the seven emeralds' empty pedestals around the third tier
    t.set(10, 5, 10, f"{NS}:master_emerald")
    for i in range(7):
        a = -math.pi / 2 + i * 2 * math.pi / 7
        x, z = round(10 + math.cos(a) * 4.5), round(10 + math.sin(a) * 4.5)
        if not (8 <= x <= 12 and 8 <= z <= 12):
            pedestal(t, x, 4, z)
    for (x, z) in ((0, 0), (20, 0), (0, 20), (20, 20)):
        t.fill(x, 1, z, x, 6, z, f"{NS}:shrine_pillar", {"axis": "y"})
        t.set(x, 7, z, f"{NS}:chiseled_shrine_bricks")
        t.set(x, 8, z, "lantern", {"hanging": "false", "waterlogged": "false"})
    place(t, 10, 5, 12, chest("emerald_shrine", "north"))
    t.save("master_emerald_altar")


# ------------------------------------------------------------------ Sky Sanctuary (45 x 40 x 45): a floating temple
def sky_sanctuary(color):
    r = random.Random(21)
    W, H = 45, 40
    t = Template(W, H, W)
    c = 22
    top = 14  # the island's grass layer
    # the island: an upside-down cone of stone, dirt under the grass, with stalactites hanging below
    for y in range(top + 1):
        rad = 5 + (y / top) ** 0.7 * 15
        for x in range(W):
            for z in range(W):
                d = math.hypot(x - c, z - c) + r.random() * 1.2
                if d > rad:
                    continue
                if y == top:
                    t.set(x, y, z, "grass_block", {"snowy": "false"})
                elif y >= top - 2:
                    t.set(x, y, z, "dirt")
                else:
                    t.set(x, y, z, r.choice(["stone", "stone", "andesite", "cobblestone", "diorite"]))
    for _ in range(14):
        x, z = c + r.randint(-9, 9), c + r.randint(-9, 9)
        for dy in range(r.randint(2, 5)):
            t.set(x, 0 + 3 - dy if 3 - dy >= 0 else 0, z, "stone")
    # clear the air above
    t.fill(0, top + 1, 0, W - 1, H - 1, W - 1, "air")
    # the courtyard: a disc of white quartz with green shrine inlays
    for x in range(W):
        for z in range(W):
            d = math.hypot(x - c, z - c)
            if d <= 17:
                t.set(x, top, z, "smooth_quartz" if int(d) % 4 else f"{NS}:shrine_tiles")
    # a ring of tall pillars with gold caps (a few have fallen)
    for i in range(14):
        a = i * 2 * math.pi / 14
        x, z = round(c + math.cos(a) * 16), round(c + math.sin(a) * 16)
        h = 9 if i % 5 else 4
        t.fill(x, top + 1, z, x, top + h, z, "quartz_pillar", {"axis": "y"})
        t.set(x, top + h + 1, z, "gold_block" if h == 9 else "chiseled_quartz_block")
    # the temple: two steps up, quartz walls with tall doorways on all four sides
    for step, half in ((1, 9), (2, 8)):
        t.fill(c - half, top + step, c - half, c + half, top + step, c + half, "quartz_bricks")
    base = top + 2
    for y in range(base + 1, base + 9):
        for i in range(-7, 8):
            for (x, z) in ((c + i, c - 7), (c + i, c + 7), (c - 7, c + i), (c + 7, c + i)):
                door = abs(i) <= 1 and y <= base + 5
                window = abs(i) in (4, 5) and y in (base + 3, base + 4, base + 5)
                if door:
                    continue
                if window:
                    t.set(x, y, z, "white_stained_glass_pane" if False else "glass")
                elif abs(i) == 7:
                    t.set(x, y, z, "quartz_pillar", {"axis": "y"})
                else:
                    t.set(x, y, z, "quartz_bricks" if (y + i) % 7 else f"{NS}:chiseled_shrine_bricks")
    # a stepped roof rising to a golden spire
    for k, y in enumerate(range(base + 9, base + 14)):
        half = 8 - k * 2 + (1 if k == 0 else 0)
        if half < 1:
            break
        t.fill(c - half, y, c - half, c + half, y, c + half, "smooth_quartz" if k % 2 else "quartz_bricks")
    spire = base + 14
    t.fill(c, spire, c, c, spire + 6, c, "gold_block")
    t.set(c, spire + 7, c, f"{NS}:chaos_crystal_block")
    t.set(c, spire + 8, c, "end_rod", {"facing": "up"})
    # inside: the altar of the seven Sol Emeralds; one still rests on it
    floor = base
    t.fill(c - 6, floor, c - 6, c + 6, floor, c + 6, "smooth_quartz")
    for i, col in enumerate(COLORS):
        a = -math.pi / 2 + i * 2 * math.pi / 7
        x, z = round(c + math.cos(a) * 4), round(c + math.sin(a) * 4)
        t.set(x, floor, z, "gold_block")
        pedestal(t, x, floor + 1, z, f"{NS}:{col}_sol_emerald" if col == color else None)
    t.set(c, floor + 1, c, f"{NS}:chaos_crystal_block")
    place(t, c, floor + 2, c, chest("sky_sanctuary", "south"))
    for (x, z) in ((c - 5, c - 5), (c + 5, c - 5), (c - 5, c + 5), (c + 5, c + 5)):
        t.set(x, floor + 1, z, "lantern", {"hanging": "false", "waterlogged": "false"})
    # four bridges of gold-trimmed quartz out to the edge, with rings to collect
    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        for k in range(10, 21):
            x, z = c + dx * k, c + dz * k
            for w in (-1, 0, 1):
                bx, bz = x + (w if dz else 0), z + (w if dx else 0)
                t.set(bx, top + 1, bz, "gold_block" if w else "smooth_quartz_slab" if False else "smooth_quartz")
            if k % 2 == 0 and k > 10:
                t.set(x, top + 3, z, f"{NS}:ring_pickup")
    # cloud puffs clinging to the island
    for _ in range(10):
        cx, cz, cy = c + r.randint(-16, 16), c + r.randint(-16, 16), r.randint(4, 11)
        for x in range(cx - 2, cx + 3):
            for z in range(cz - 1, cz + 2):
                if math.hypot(x - c, z - c) > 5 + (cy / top) ** 0.7 * 15 and r.random() < 0.8:
                    t.set(x, cy, z, "white_wool")
    t.save(f"sky_sanctuary_{color}")


# ------------------------------------------------------------------ Eggman Badnik Base (17 x 10 x 13)
def eggman_base():
    r = random.Random(9)
    t = Template(17, 10, 13)
    t.fill(0, 1, 0, 16, 9, 12, "air")
    t.fill(0, 0, 0, 16, 0, 12, "iron_block")
    for x in range(17):
        for z in range(13):
            if x in (0, 16) or z in (0, 12):
                t.set(x, 0, z, "yellow_concrete" if (x + z) % 2 else "black_concrete")
    for y in range(1, 6):
        for x in range(1, 16):
            for z in range(1, 12):
                if not (x in (1, 15) or z in (1, 11)):
                    continue
                door = z == 11 and 7 <= x <= 9 and y <= 3
                window = y == 3 and (x in (4, 12) or z in (4, 8))
                if door:
                    continue
                if window:
                    t.set(x, y, z, "gray_stained_glass")
                elif y == 1:
                    t.set(x, y, z, "black_concrete")
                else:
                    t.set(x, y, z, "iron_block" if (x + y) % 3 else "light_gray_concrete")
    t.fill(1, 6, 1, 15, 6, 11, "iron_block")
    t.fill(2, 6, 2, 14, 6, 10, "light_gray_concrete")
    # a satellite dish on the roof
    t.fill(13, 7, 3, 13, 8, 3, "iron_bars", {"north": "false", "south": "false", "east": "false", "west": "false", "waterlogged": "false"})
    t.set(13, 9, 3, "lightning_rod", {"facing": "up", "powered": "false", "waterlogged": "false"})
    t.fill(12, 8, 2, 14, 8, 4, "light_gray_concrete")
    # inside: lights, two Badnik spawners on the factory floor, the loot
    for (x, z) in ((4, 4), (12, 4), (4, 8), (12, 8)):
        t.set(x, 5, z, "sea_lantern")
    spawner = Compound({"id": String("minecraft:mob_spawner"), "Delay": Int(20),
                        "SpawnData": Compound({"entity": Compound({"id": String(f"{NS}:motobug")})}),
                        "SpawnCount": Int(2), "MaxNearbyEntities": Int(4), "RequiredPlayerRange": Int(16),
                        "MinSpawnDelay": Int(200), "MaxSpawnDelay": Int(600)})
    t.set(5, 1, 6, "spawner", None, spawner)
    drone = Compound(dict(spawner))
    drone["SpawnData"] = Compound({"entity": Compound({"id": String(f"{NS}:eggman_drone")})})
    t.set(11, 1, 6, "spawner", None, drone)
    t.set(8, 1, 6, f"{NS}:ring_monitor")
    place(t, 8, 1, 2, chest("eggman_base", "south"))
    t.set(3, 1, 2, "redstone_block")
    t.set(13, 1, 2, "redstone_block")
    t.save("eggman_base")


# ------------------------------------------------------------------ Giant Ring (17 x 18 x 7): the way to a Special Stage
def giant_ring():
    t = Template(17, 18, 7)
    t.fill(0, 1, 0, 16, 17, 6, "air")
    for x in range(17):
        for z in range(7):
            t.set(x, 0, z, f"{NS}:checkered_tiles" if (x + z) % 2 else f"{NS}:light_checkered_soil")
    cx, cy = 8, 9
    for x in range(17):
        for y in range(1, 18):
            d = math.hypot(x - cx, y - cy)
            if 6.3 <= d <= 7.7:
                t.set(x, y, 3, "gold_block")
            elif 5.6 <= d < 6.3 and (x + y) % 3 == 0:
                t.set(x, y, 3, "glowstone")
    for x in (1, 15):
        t.set(x, 1, 1, f"{NS}:star_post", {"active": "false"})
    for k in range(-3, 4):
        t.set(cx + k, 2, 0, f"{NS}:ring_pickup")
        t.set(cx + k, 2, 6, f"{NS}:ring_pickup")
    place(t, cx, 1, 5, chest("giant_ring", "north"))
    t.save("giant_ring")


# ------------------------------------------------------------------ Mirror Shrine (13 x 9 x 13): a temple in negative
def mirror_shrine():
    t = Template(13, 9, 13)
    t.fill(0, 1, 0, 12, 8, 12, "air")
    for x in range(13):
        for z in range(13):
            d = math.hypot(x - 6, z - 6)
            if d <= 6.4:
                t.set(x, 0, z, "black_concrete" if (x + z) % 2 else "white_concrete")
            if 5.4 <= d <= 6.4:
                t.set(x, 0, z, "polished_blackstone")
    # pillars: white quartz below, black above (and the reverse across the circle)
    for i in range(8):
        a = i * math.pi / 4
        x, z = round(6 + 5 * math.cos(a)), round(6 + 5 * math.sin(a))
        for y in range(1, 6):
            top = y >= 3
            t.set(x, y, z, ("quartz_pillar" if not top else "polished_blackstone") if i % 2 else ("polished_blackstone" if not top else "quartz_pillar"),
                  {"axis": "y"} if (i % 2 and not top) or (i % 2 == 0 and top) else None)
        t.set(x, 6, z, "end_rod", {"facing": "up"})
    # the mirror pool: tinted glass over a light, with the chest on an amethyst dais in the middle
    for x in range(4, 9):
        for z in range(4, 9):
            if math.hypot(x - 6, z - 6) <= 2.3:
                t.set(x, 0, z, "tinted_glass")
    t.set(6, 0, 6, "amethyst_block")
    t.set(5, 0, 6, "sea_lantern")
    t.set(7, 0, 6, "sea_lantern")
    place(t, 6, 1, 6, chest("mirror_shrine", "north"))
    for (x, z) in ((6, 3), (6, 9), (3, 6), (9, 6)):
        t.set(x, 1, z, "amethyst_cluster", {"facing": "up", "waterlogged": "false"})
    t.save("mirror_shrine")


# ------------------------------------------------------------------ Badnik Scrapyard (15 x 6 x 15): a wrecked robot dump
def badnik_scrapyard():
    r = random.Random(21)
    t = Template(15, 6, 15)
    t.fill(0, 1, 0, 14, 5, 14, "air")
    for x in range(15):
        for z in range(15):
            t.set(x, 0, z, r.choice(["coarse_dirt", "gravel", "coarse_dirt", "packed_mud"]))
    # chain-link fence (iron bars) around the yard with a gap for a gate
    for i in range(15):
        for (x, z) in ((i, 0), (i, 14), (0, i), (14, i)):
            if not (z == 14 and 6 <= x <= 8):
                t.set(x, 1, z, "iron_bars", {"north": "false", "south": "false", "east": "false", "west": "false", "waterlogged": "false"})
    # scrap heaps
    for (cx, cz, h) in ((4, 4, 3), (10, 5, 2), (4, 10, 2), (11, 10, 3)):
        for y in range(1, h + 1):
            rad = h - y + 1
            for x in range(cx - rad, cx + rad + 1):
                for z in range(cz - rad, cz + rad + 1):
                    if r.random() < 0.7:
                        t.set(x, y, z, r.choice(["iron_block", "anvil", "chain", "lightning_rod", "copper_block", "exposed_copper",
                                                 "weathered_copper", "iron_trapdoor", "cauldron", "hopper"]))
    t.set(7, 1, 7, "smithing_table")
    place(t, 8, 1, 7, chest("badnik_scrapyard", "west"))
    spawner = Compound({"id": String("minecraft:mob_spawner"), "Delay": Int(40),
                        "SpawnData": Compound({"entity": Compound({"id": String(f"{NS}:motobug")})}),
                        "SpawnCount": Int(1), "MaxNearbyEntities": Int(3), "RequiredPlayerRange": Int(12),
                        "MinSpawnDelay": Int(300), "MaxSpawnDelay": Int(800)})
    t.set(7, 0, 11, "spawner", None, spawner)
    t.save("badnik_scrapyard")


# ------------------------------------------------------------------ Clockwork Ruin (9 x 14 x 9): a broken clock tower
def clockwork_ruin():
    r = random.Random(5)
    t = Template(9, 14, 9)
    t.fill(0, 1, 0, 8, 13, 8, "air")
    t.fill(0, 0, 0, 8, 0, 8, "stone_bricks")
    for y in range(1, 13):
        for x in range(1, 8):
            for z in range(1, 8):
                if not (x in (1, 7) or z in (1, 7)):
                    continue
                if y > 8 and r.random() < (y - 8) * 0.22:
                    continue  # the top has crumbled away
                if z == 7 and x == 4 and y <= 2:
                    continue  # doorway
                t.set(x, y, z, r.choice(["stone_bricks", "cracked_stone_bricks", "mossy_stone_bricks"]))
    # the clock face on the front, and gears (copper) inside
    for (x, y) in ((3, 7), (4, 8), (5, 7), (4, 6), (4, 7)):
        t.set(x, y, 7, "gold_block" if (x, y) == (4, 7) else "copper_grate")
    for y in range(1, 9, 2):
        t.set(2, y, 2, "waxed_copper_bulb", {"lit": "true", "powered": "false"})
    t.set(6, 5, 6, "oxidized_cut_copper")
    t.set(5, 5, 6, "oxidized_cut_copper")
    t.fill(2, 4, 2, 6, 4, 6, "spruce_planks")
    t.set(4, 4, 4, "air")
    t.set(4, 4, 4, "ladder", {"facing": "north", "waterlogged": "false"})
    place(t, 4, 1, 3, chest("clockwork_ruin", "south"))
    place(t, 4, 5, 5, chest("clockwork_ruin", "north"))
    t.save("clockwork_ruin")


# ------------------------------------------------------------------ Speed Track (40 x 8 x 7): a raised checkered run
def speed_track():
    t = Template(40, 8, 7)
    t.fill(0, 1, 0, 39, 7, 6, "air")
    for x in range(40):
        # supports every 6 blocks, the deck at y=3
        for z in range(1, 6):
            t.set(x, 3, z, f"{NS}:checkered_tiles" if (x // 2 + z) % 2 else f"{NS}:light_checkered_soil")
        for z in (0, 6):
            t.set(x, 4, z, "white_concrete" if (x // 2) % 2 else "blue_concrete")
        if x % 6 == 0:
            for (z) in (1, 5):
                t.fill(x, 0, z, x, 2, z, "quartz_pillar", {"axis": "y"})
    t.fill(0, 0, 2, 0, 2, 4, "quartz_block")  # a ramp up at the start
    for i, x in enumerate(range(0, 3)):
        t.fill(x, 0, 2, x, i, 4, "quartz_block")
    t.set(2, 4, 3, f"{NS}:star_post", {"active": "false"})
    for x in (6, 7, 18, 19, 30):
        t.set(x, 4, 3, f"{NS}:dash_panel", {"facing": "east"})
    for x in range(9, 17):
        t.set(x, 5, 3, f"{NS}:ring_pickup")
    t.set(24, 4, 3, f"{NS}:yellow_spring")
    for x in range(25, 29):
        t.set(x, 6 if x in (26, 27) else 5, 3, f"{NS}:ring_pickup")
    t.set(34, 4, 3, f"{NS}:rainbow_ring", {"facing": "east"})
    t.set(37, 4, 3, f"{NS}:goal_sign")
    place(t, 38, 4, 1, chest("speed_track", "west"))
    t.save("speed_track")


# ------------------------------------------------------------------ Loop Arch (21 x 21 x 5): a giant checkered loop
def loop_arch():
    t = Template(21, 21, 5)
    t.fill(0, 1, 0, 20, 20, 4, "air")
    for x in range(21):
        for z in range(5):
            t.set(x, 0, z, "grass_block", {"snowy": "false"})
    cx, cy = 10, 10
    for x in range(21):
        for y in range(1, 21):
            d = math.hypot(x - cx, y - cy)
            if 8.6 <= d <= 10.3:
                for z in (1, 2, 3):
                    t.set(x, y, z, f"{NS}:checkered_tiles" if (x + y) % 3 else f"{NS}:light_checkered_soil")
            elif 7.6 <= d < 8.6 and y > 2:
                t.set(x, y, 2, f"{NS}:ring_pickup") if (x + y) % 2 == 0 else None
    for x in (2, 3, 17, 18):
        t.set(x, 1, 2, f"{NS}:dash_panel", {"facing": "east" if x < 10 else "west"})
    t.set(10, 2, 2, f"{NS}:dash_ring", {"facing": "east"})
    t.save("loop_arch")


# ------------------------------------------------------------------ Coastal Ruins (13 x 9 x 13): seaside pillars
def coastal_ruins():
    r = random.Random(13)
    t = Template(13, 9, 13)
    t.fill(0, 1, 0, 12, 8, 12, "air")
    for x in range(13):
        for z in range(13):
            t.set(x, 0, z, r.choice(["smooth_sandstone", "sandstone", "cut_sandstone", "sand"]))
    for (x, z) in ((1, 1), (1, 11), (11, 1), (11, 11), (6, 1), (1, 6), (11, 6), (6, 11)):
        h = r.randint(3, 7)
        for y in range(1, h + 1):
            t.set(x, y, z, "chiseled_sandstone" if y == h else "cut_sandstone")
    # broken arch over the middle
    t.fill(1, 7, 1, 11, 7, 1, "smooth_sandstone")
    t.fill(5, 1, 5, 7, 1, 7, "prismarine_bricks")
    t.set(6, 1, 6, "sea_lantern")
    place(t, 6, 2, 6, chest("coastal_ruins", "south"))
    for a in range(12):
        ang = a * math.pi / 6
        t.set(round(6 + 4 * math.cos(ang)), 2, round(6 + 4 * math.sin(ang)), f"{NS}:ring_pickup")
    t.set(3, 1, 9, f"{NS}:red_spring")
    t.set(9, 1, 3, f"{NS}:rainbow_ring", {"facing": "north"})
    t.save("coastal_ruins")


# ------------------------------------------------------------------ Rail Course (52 x 16 x 22): two curving spline rails
BARS = {"north": "false", "south": "false", "east": "false", "west": "false", "waterlogged": "false"}


def rail_post(chain, index, tilt=0):
    return Compound({"id": String(f"{NS}:rail_post"), "Chain": String(chain), "Index": Int(index), "Tilt": Int(tilt)})


def rail_course():
    t = Template(52, 16, 22)
    t.fill(0, 1, 0, 51, 15, 21, "air")
    # start tower with a ladder, a star post on top
    t.fill(0, 0, 7, 3, 6, 13, "smooth_stone")
    t.fill(0, 7, 7, 3, 7, 13, f"{NS}:checkered_tiles")
    t.fill(4, 1, 10, 4, 7, 10, "ladder", {"facing": "east", "waterlogged": "false"})
    t.set(1, 8, 10, f"{NS}:star_post", {"active": "false"})
    t.set(3, 8, 10, f"{NS}:dash_panel", {"facing": "east"})
    # two parallel rails that weave and dip together (hop between them with left/right)
    for chain, off in (("a", -1.5), ("b", 1.5)):
        for k in range(12):
            x = 5 + k * 4
            z = round(10 + off + 5 * math.sin(k * 0.6))
            y = round(7 + 3 * math.sin(k * 0.8) - (2 if 4 <= k <= 6 else 0))
            tilt = 30 if chain == "a" and 7 <= k <= 9 else (-30 if chain == "b" and 7 <= k <= 9 else 0)
            t.set(x, y, z, f"{NS}:rail_post", None, rail_post(chain, k, tilt))
            t.fill(x, 0, z, x, y - 1, z, "iron_bars", BARS)
            if k % 2 == 1 and k < 11:
                t.set(x + 2, y + 2, z, f"{NS}:ring_pickup")
    # landing platform
    t.fill(48, 0, 6, 51, 5, 15, "smooth_stone")
    t.fill(48, 6, 6, 51, 6, 15, f"{NS}:checkered_tiles")
    t.set(50, 7, 10, f"{NS}:goal_sign")
    place(t, 51, 7, 12, chest("rail_course", "west"))
    t.save("rail_course")


# ------------------------------------------------------------------ Fan Tower (9 x 24 x 9): ride the updrafts up
def fan_tower():
    t = Template(9, 24, 9)
    t.fill(0, 1, 0, 8, 23, 8, "air")
    t.fill(0, 0, 0, 8, 0, 8, "smooth_stone")
    for y in range(1, 22):
        for (x, z) in ((0, 0), (8, 0), (0, 8), (8, 8)):
            t.set(x, y, z, "quartz_pillar", {"axis": "y"})
    # three stages: a fan lifts you to each ledge
    prev = None
    for i, y in enumerate((0, 7, 14)):
        fx, fz = (4, 4) if i % 2 == 0 else (2, 6)
        if y:
            t.fill(1, y, 1, 7, y, 7, f"{NS}:checkered_tiles")
            t.set(prev[0], y, prev[1], "air")  # the hole the last fan blows you through
        t.set(fx, y, fz, f"{NS}:updraft_fan", {"powered": "false"})
        for k in range(2, 6, 2):
            t.set(fx, y + k, fz, f"{NS}:ring_pickup")
        prev = (fx, fz)
    # top platform
    t.fill(0, 21, 0, 8, 21, 8, f"{NS}:checkered_tiles")
    t.set(prev[0], 21, prev[1], "air")
    t.set(4, 22, 2, f"{NS}:goal_sign")
    place(t, 4, 22, 6, chest("fan_tower", "north"))
    for x in range(9):
        for z in (0, 8):
            t.set(x, 22, z, "white_stained_glass_pane", BARS)
    t.save("fan_tower")


# ------------------------------------------------------------------ Spike Labyrinth (17 x 6 x 17): a little trap maze
def spike_labyrinth():
    r = random.Random(77)
    t = Template(17, 6, 17)
    t.fill(0, 1, 0, 16, 5, 16, "air")
    t.fill(0, 0, 0, 16, 0, 16, "stone_bricks")
    # maze: walls on even cells, carved with a randomized DFS
    for x in range(17):
        for z in range(17):
            if x % 2 == 0 or z % 2 == 0:
                t.fill(x, 1, z, x, 3, z, r.choice(["stone_bricks", "mossy_stone_bricks", "cracked_stone_bricks"]))
    seen, stack = {(1, 1)}, [(1, 1)]
    while stack:
        cx, cz = stack[-1]
        nbrs = [(cx + dx, cz + dz, dx, dz) for dx, dz in ((2, 0), (-2, 0), (0, 2), (0, -2)) if 0 < cx + dx < 16 and 0 < cz + dz < 16 and (cx + dx, cz + dz) not in seen]
        if not nbrs:
            stack.pop()
            continue
        nx, nz, dx, dz = r.choice(nbrs)
        t.fill(cx + dx // 2, 1, cz + dz // 2, cx + dx // 2, 3, cz + dz // 2, "air")
        seen.add((nx, nz))
        stack.append((nx, nz))
    t.fill(0, 1, 1, 0, 3, 1, "air")  # entrance
    t.fill(16, 1, 15, 16, 3, 15, "air")  # exit
    for x in range(1, 16, 2):
        for z in range(1, 16, 2):
            if (x, z) in ((1, 1), (15, 15)):
                continue
            roll = r.random()
            if roll < 0.18:
                t.set(x, 1, z, f"{NS}:spikes")
            elif roll < 0.45:
                t.set(x, 2, z, f"{NS}:ring_pickup")
    t.set(1, 1, 1, f"{NS}:star_post", {"active": "false"})
    t.set(15, 1, 15, f"{NS}:goal_sign")
    place(t, 13, 1, 15, chest("spike_labyrinth", "east"))
    for x in range(0, 17, 4):
        t.set(x, 4, 0, "lantern", {"hanging": "false", "waterlogged": "false"})
    t.save("spike_labyrinth")


# ------------------------------------------------------------------ Sky Islands (38 x 24 x 15): fan up, grind across
def island(t, cx, cz, top, r, rnd):
    for x in range(cx - r, cx + r + 1):
        for z in range(cz - r, cz + r + 1):
            d = math.hypot(x - cx, z - cz)
            if d > r + 0.3:
                continue
            depth = int((r - d) * 1.3) + 1
            for y in range(top - depth, top + 1):
                t.set(x, y, z, "grass_block" if y == top else ("dirt" if y > top - 2 else rnd.choice(["stone", "stone", "andesite", "cobblestone"])),
                      {"snowy": "false"} if y == top else None)


def sky_islands():
    rnd = random.Random(8)
    t = Template(38, 24, 15)
    t.fill(0, 0, 0, 37, 23, 14, "air")
    t.fill(1, 0, 5, 9, 0, 9, f"{NS}:checkered_tiles")
    t.set(2, 1, 7, f"{NS}:star_post", {"active": "false"})
    island(t, 6, 7, 9, 4, rnd)
    t.set(6, 0, 7, f"{NS}:updraft_fan", {"powered": "false"})
    t.fill(6, 1, 7, 6, 9, 7, "air")  # the shaft the fan blows you up through
    for y in (3, 5, 7):
        t.set(6, y, 7, f"{NS}:ring_pickup")
    island(t, 31, 7, 13, 5, rnd)
    # a spline rail from island one, rising across the gap to island two
    pts = [(10, 10, 7), (15, 12, 5), (20, 14, 8), (25, 14, 9), (28, 14, 7)]
    for k, (x, y, z) in enumerate(pts):
        t.set(x, y, z, f"{NS}:rail_post", None, rail_post("sky", k, 20 if k == 2 else 0))
        if 0 < k < len(pts) - 1:
            t.set(x + 2, y + 2, z, f"{NS}:ring_pickup")
    t.set(9, 10, 7, "air")
    t.set(33, 14, 7, f"{NS}:prison_capsule", {"open": "false"})
    t.set(31, 14, 4, f"{NS}:goal_sign")
    place(t, 31, 14, 10, chest("sky_islands", "north"))
    for (x, z) in ((28, 4), (34, 10), (29, 11)):
        t.set(x, 14, z, "poppy" if rnd.random() < 0.5 else "dandelion")
    t.save("sky_islands")


# ------------------------------------------------------------------ Badnik Factory (21 x 12 x 15): a working robot plant
def badnik_factory():
    r = random.Random(4)
    t = Template(21, 12, 15)
    t.fill(0, 1, 0, 20, 11, 14, "air")
    t.fill(0, 0, 0, 20, 0, 14, "polished_andesite")
    for x in range(21):
        for z in range(15):
            wall = x in (0, 20) or z in (0, 14)
            if wall:
                for y in range(1, 7):
                    t.set(x, y, z, "red_concrete" if y == 6 else r.choice(["iron_block", "gray_concrete", "gray_concrete"]))
    t.fill(1, 7, 0, 19, 7, 14, "smooth_stone_slab", {"type": "bottom", "waterlogged": "false"})
    t.fill(9, 1, 0, 11, 4, 0, "air")  # the loading door
    t.fill(9, 1, 0, 11, 1, 0, "yellow_concrete")
    # smokestacks
    for (x, z) in ((3, 3), (17, 11)):
        t.fill(x, 8, z, x, 11, z, "bricks")
        t.set(x, 11, z, "campfire", {"lit": "true", "signal_fire": "true", "facing": "north", "waterlogged": "false"})
    # the assembly line: dash panels carrying scrap along, with spawners building Motobugs
    for x in range(3, 18):
        t.set(x, 1, 7, f"{NS}:dash_panel", {"facing": "east"})
    for x in (6, 14):
        t.set(x, 0, 10, "spawner", None, Compound({"id": String("minecraft:mob_spawner"), "Delay": Int(40),
            "SpawnData": Compound({"entity": Compound({"id": String(f"{NS}:motobug")})}),
            "SpawnCount": Int(1), "MaxNearbyEntities": Int(4), "RequiredPlayerRange": Int(14), "MinSpawnDelay": Int(240), "MaxSpawnDelay": Int(600)}))
    for x in (4, 8, 12, 16):
        t.set(x, 1, 4, r.choice(["anvil", "smithing_table", "blast_furnace", "crafter"]), {"facing": "south"} if False else None)
    t.set(2, 1, 12, f"{NS}:base_alarm", {"powered": "false"})
    t.set(18, 1, 12, f"{NS}:spikes")
    t.set(17, 1, 12, f"{NS}:spikes")
    t.set(18, 1, 2, f"{NS}:prison_capsule", {"open": "false"})
    place(t, 2, 1, 2, chest("badnik_factory", "south"))
    for x in range(2, 19, 4):
        t.set(x, 6, 7, "lantern", {"hanging": "true", "waterlogged": "false"})
    t.save("badnik_factory")


# ------------------------------------------------------------------ Ring Cave (15 x 9 x 15): a mound hiding a ring hoard
def ring_cave():
    r = random.Random(3)
    t = Template(15, 9, 15)
    t.fill(0, 1, 0, 14, 8, 14, "air")
    for x in range(15):
        for z in range(15):
            for y in range(0, 9):
                d = math.hypot(x - 7, (y - 0) * 1.2, z - 7)
                if d <= 7.2:
                    t.set(x, y, z, "grass_block" if d > 6.4 and y > 0 and r.random() < 0.5 else r.choice(["stone", "stone", "andesite", "tuff"]),
                          {"snowy": "false"} if False else None)
                if d <= 5.6 and y >= 1:
                    t.set(x, y, z, "air")
    t.fill(7, 1, 0, 7, 2, 3, "air")  # the way in
    for y in range(0, 1):
        t.fill(1, y, 1, 13, y, 13, "smooth_stone")
    for a in range(18):
        ang = a * math.pi / 9
        x, z = round(7 + 3.5 * math.cos(ang)), round(7 + 3.5 * math.sin(ang))
        t.set(x, 1 + (a % 2), z, f"{NS}:ring_pickup")
    t.set(7, 1, 7, f"{NS}:ring_monitor") if False else None
    t.set(4, 1, 10, "glowstone")
    t.set(10, 1, 4, "glowstone")
    t.set(7, 4, 7, "glowstone")
    place(t, 7, 1, 10, chest("ring_cave", "north"))
    t.save("ring_cave")


if __name__ == "__main__":
    sky_islands()
    badnik_factory()
    ring_cave()
    rail_course()
    fan_tower()
    spike_labyrinth()
    speed_track()
    loop_arch()
    coastal_ruins()
    mirror_shrine()
    badnik_scrapyard()
    clockwork_ruin()
    emerald_shrine()
    green_hill_outpost()
    snowy_lodge()
    for col in COLORS:
        emerald_altar(col)
    emerald_geode()
    emerald_tower(True)
    emerald_tower(False)
    master_emerald_altar()
    for col in COLORS:
        sky_sanctuary(col)
    eggman_base()
    giant_ring()
