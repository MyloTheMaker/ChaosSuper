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
    # a snowboard waiting by the door
    t.entity(4.5, 1.05, 8.4, {"id": String(f"{NS}:snowboard"), "Rotation": List[Float]([Float(0), Float(0)]),
                               "Motion": List[Double]([Double(0), Double(0), Double(0)])})
    t.save("snowy_lodge")


if __name__ == "__main__":
    emerald_shrine()
    green_hill_outpost()
    snowy_lodge()
