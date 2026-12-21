#!/usr/bin/env python3
"""Generates ChaosSuper's JSON: blockstates, models, loot tables, recipes, tags, worldgen, advancements and lang.

Run from the repo root:  python3 tools/gen_data.py
Textures are made separately by tools/make_textures.py.
"""
import json
import os
import shutil
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gems as G

NS = "chaossuper"
RES = "src/main/resources"
A = f"{RES}/assets/{NS}"
D = f"{RES}/data/{NS}"
COLORS = ["green", "red", "blue", "yellow", "cyan", "purple", "white"]
DYES = {"green": "green_dye", "red": "red_dye", "blue": "blue_dye", "yellow": "yellow_dye",
        "cyan": "light_blue_dye", "purple": "purple_dye", "white": "white_dye"}


def w(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def bs(name, variants):
    w(f"{A}/blockstates/{name}.json", {"variants": variants})


def model(name, obj):
    w(f"{A}/models/block/{name}.json", obj)


def item_model(name, obj):
    w(f"{A}/models/item/{name}.json", obj)


def item_block(name, model_name=None):
    item_model(name, {"parent": f"{NS}:block/{model_name or name}"})


def item_flat(name, tex=None):
    item_model(name, {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:{tex or 'item/' + name}"}})


def t(name):
    return f"{NS}:block/{name}"


def simple(name, tex=None):
    model(name, {"parent": "minecraft:block/cube_all", "textures": {"all": t(tex or name)}})
    bs(name, {"": {"model": f"{NS}:block/{name}"}})
    item_block(name)


def loot_self(name):
    w(f"{D}/loot_table/blocks/{name}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [
        {"type": "minecraft:item", "name": f"{NS}:{name}"}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


SILK = {"condition": "minecraft:match_tool", "predicate": {"predicates": {"minecraft:enchantments": [
    {"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}


def loot_ore(name, drop):
    w(f"{D}/loot_table/blocks/{name}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{
        "type": "minecraft:alternatives", "children": [
            {"type": "minecraft:item", "name": f"{NS}:{name}", "conditions": [SILK]},
            {"type": "minecraft:item", "name": drop, "functions": [
                {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 2}},
                {"function": "minecraft:apply_bonus", "enchantment": "minecraft:fortune", "formula": "minecraft:ore_drops"},
                {"function": "minecraft:explosion_decay"}]}]}]}]})


def shaped(name, pattern, key, result, count=1, conditions=None):
    r = {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": pattern,
         "key": {k: ({"tag": v[1:]} if v.startswith("#") else {"item": v}) for k, v in key.items()},
         "result": {"id": result, "count": count}}
    if conditions:
        r["fabric:load_conditions"] = conditions
    w(f"{D}/recipe/{name}.json", r)


def shapeless(name, items, result, count=1, conditions=None):
    r = {"type": "minecraft:crafting_shapeless", "category": "misc",
         "ingredients": [({"tag": i[1:]} if i.startswith("#") else {"item": i}) for i in items],
         "result": {"id": result, "count": count}}
    if conditions:
        r["fabric:load_conditions"] = conditions
    w(f"{D}/recipe/{name}.json", r)


def cutting(name, src, result, count=1):
    w(f"{D}/recipe/{name}.json", {"type": "minecraft:stonecutting", "ingredient": {"item": src},
                                  "result": {"id": result, "count": count}})


def smelt(name, src, result, kind="smelting", xp=1.0, time=200):
    w(f"{D}/recipe/{name}.json", {"type": f"minecraft:{kind}", "category": "misc", "ingredient": {"item": src},
                                  "result": {"id": result}, "experience": xp, "cookingtime": time})


def cube(frm, to, tex, faces="nsewud", uv=None, tint=None):
    fs = {}
    names = {"n": "north", "s": "south", "e": "east", "w": "west", "u": "up", "d": "down"}
    for c in faces:
        f = {"texture": tex}
        fs[names[c]] = f
    return {"from": frm, "to": to, "faces": fs}


# ------------------------------------------------------------------ items
for d in (f"{A}/models/item", f"{A}/models/block", f"{D}/recipe", f"{D}/advancement", f"{D}/tags/item"):
    if os.path.isdir(d):
        shutil.rmtree(d)
item_flat("ring")
item_flat("chaos_shard")
item_flat("personality_quiz")

GEMS = {}  # item id -> sprite (frame 0)
SET_NAMES = {k: v[0] for k, v in G.SETS.items()}
for set_id in G.SETS:
    for c in COLORS:
        GEMS[f"{c}_chaos_emerald" if set_id == "chaos" else f"{set_id}_{c}_chaos_emerald"] = G.set_sprite(set_id, c)
    GEMS[f"{set_id}_fractured_emerald"] = G.fractured(set_id)
for c in COLORS:
    GEMS[f"{c}_sol_emerald"] = G.sol_emerald(c)
    GEMS[f"{c}_time_stone"] = G.time_stone(c)
    GEMS[f"true_{c}_chaos_emerald"] = G.true_emerald(c)
GEMS["phantom_ruby"] = G.phantom_ruby()
for name, img in GEMS.items():
    # the item's own model is the 3D one; inventories draw item/flat/<name> (swapped in by the client)
    item_model(name, G.extruded_model(img, f"{NS}:item/{name}"))
    item_model(f"flat/{name}", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/{name}"}})
item_model("master_emerald", {"parent": f"{NS}:block/master_emerald", "gui_light": "front", "display": {
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.8, 0.8, 0.8]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
    "head": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]}}})
item_model("flat/master_emerald", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/master_emerald"}})

# palette table for the brilliant-cut mesh (client/model/GemPalettes.java)
pal = []
for name, img in list(GEMS.items()) + [("master_emerald", G.master_emerald())]:
    pts = G.facet_uvs(img)
    pal.append(f'        UV.put("{name}", new float[] {{{", ".join(f"{u:.4f}f, {v:.4f}f" for u, v in pts)}}});')
java = """package dev.chaossuper.client.model;

import java.util.HashMap;
import java.util.Map;

/** Generated by tools/gen_data.py: for each gem, five UV points (lightest to darkest) of its sprite's own colours. */
public final class GemPalettes {
    private GemPalettes() {}

    public static final Map<String, float[]> UV = new HashMap<>();

    static {
""" + "\n".join(pal) + """
    }
}
"""
with open("src/main/java/dev/chaossuper/client/model/GemPalettes.java", "w") as fh:
    fh.write(java)

# ------------------------------------------------------------------ ores
for ore, base in (("chaos_ore", "minecraft:block/stone"), ("deepslate_chaos_ore", "minecraft:block/deepslate")):
    model(ore, {"parent": "minecraft:block/block", "textures": {"particle": base, "base": base, "overlay": t("chaos_ore_overlay")},
                "elements": [cube([0, 0, 0], [16, 16, 16], "#base"), cube([0, 0, 0], [16, 16, 16], "#overlay")]})
    bs(ore, {"": {"model": f"{NS}:block/{ore}"}})
    item_block(ore)
    loot_ore(ore, f"{NS}:chaos_shard")
# give every face of the ore cubes cullfaces
for ore in ("chaos_ore", "deepslate_chaos_ore"):
    p = f"{A}/models/block/{ore}.json"
    m = json.load(open(p))
    for el in m["elements"]:
        for face, f in el["faces"].items():
            f["cullface"] = face
    w(p, m)

simple("chaos_crystal_block")
loot_self("chaos_crystal_block")

# Master Emerald: a big faceted gem
model("master_emerald", {"parent": "minecraft:block/block", "textures": {"particle": t("master_emerald_block"), "gem": t("master_emerald_block"),
                                                                           "top": t("master_emerald_top")},
                         "elements": [
                             {"from": [3, 0, 3], "to": [13, 4, 13], "faces": {k: {"texture": "#gem"} for k in ("north", "south", "east", "west")} | {"down": {"texture": "#top", "cullface": "down"}}},
                             {"from": [1, 4, 1], "to": [15, 10, 15], "faces": {k: {"texture": "#gem"} for k in ("north", "south", "east", "west", "down")}},
                             {"from": [3, 10, 3], "to": [13, 15, 13], "faces": {k: {"texture": "#gem"} for k in ("north", "south", "east", "west")} | {"up": {"texture": "#top"}}},
                         ]})
bs("master_emerald", {"": {"model": f"{NS}:block/master_emerald"}})
loot_self("master_emerald")

# ------------------------------------------------------------------ shrine
for n in ("shrine_stone", "shrine_bricks", "cracked_shrine_bricks", "chiseled_shrine_bricks", "shrine_tiles"):
    simple(n)
    loot_self(n)

model("shrine_pillar", {"parent": "minecraft:block/cube_column", "textures": {"side": t("shrine_pillar_side"), "end": t("shrine_pillar_top")}})
model("shrine_pillar_horizontal", {"parent": "minecraft:block/cube_column_horizontal", "textures": {"side": t("shrine_pillar_side"), "end": t("shrine_pillar_top")}})
bs("shrine_pillar", {"axis=y": {"model": f"{NS}:block/shrine_pillar"},
                     "axis=z": {"model": f"{NS}:block/shrine_pillar_horizontal", "x": 90},
                     "axis=x": {"model": f"{NS}:block/shrine_pillar_horizontal", "x": 90, "y": 90}})
item_block("shrine_pillar")
loot_self("shrine_pillar")

# stairs
B = t("shrine_bricks")
for suffix, parent in (("", "stairs"), ("_inner", "inner_stairs"), ("_outer", "outer_stairs")):
    model(f"shrine_brick_stairs{suffix}", {"parent": f"minecraft:block/{parent}", "textures": {"bottom": B, "top": B, "side": B}})
variants = {}
for facing, fy in (("east", 0), ("south", 90), ("west", 180), ("north", 270)):
    for half in ("bottom", "top"):
        for shape in ("straight", "inner_left", "inner_right", "outer_left", "outer_right"):
            m = "shrine_brick_stairs" + ("" if shape == "straight" else "_inner" if shape.startswith("inner") else "_outer")
            y = fy
            if shape in ("inner_left", "outer_left"):
                y = (fy + 270) % 360
            x = 0
            if half == "top":
                x = 180
                if shape in ("inner_left", "outer_left"):
                    y = fy
                elif shape in ("inner_right", "outer_right"):
                    y = (fy + 90) % 360
            v = {"model": f"{NS}:block/{m}"}
            if x:
                v["x"] = x
            if y:
                v["y"] = y
            if x or y:
                v["uvlock"] = True
            variants[f"facing={facing},half={half},shape={shape}"] = v
bs("shrine_brick_stairs", variants)
item_block("shrine_brick_stairs")
loot_self("shrine_brick_stairs")

# slab
model("shrine_brick_slab", {"parent": "minecraft:block/slab", "textures": {"bottom": B, "top": B, "side": B}})
model("shrine_brick_slab_top", {"parent": "minecraft:block/slab_top", "textures": {"bottom": B, "top": B, "side": B}})
bs("shrine_brick_slab", {"type=bottom": {"model": f"{NS}:block/shrine_brick_slab"},
                         "type=top": {"model": f"{NS}:block/shrine_brick_slab_top"},
                         "type=double": {"model": f"{NS}:block/shrine_bricks"}})
item_block("shrine_brick_slab")
w(f"{D}/loot_table/blocks/shrine_brick_slab.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{
    "type": "minecraft:item", "name": f"{NS}:shrine_brick_slab", "functions": [
        {"function": "minecraft:set_count", "count": 2, "conditions": [{"condition": "minecraft:block_state_property",
                                                                       "block": f"{NS}:shrine_brick_slab", "properties": {"type": "double"}}]},
        {"function": "minecraft:explosion_decay"}]}]}]})

# wall
model("shrine_brick_wall_post", {"parent": "minecraft:block/template_wall_post", "textures": {"wall": B}})
model("shrine_brick_wall_side", {"parent": "minecraft:block/template_wall_side", "textures": {"wall": B}})
model("shrine_brick_wall_side_tall", {"parent": "minecraft:block/template_wall_side_tall", "textures": {"wall": B}})
item_model("shrine_brick_wall", {"parent": "minecraft:block/wall_inventory", "textures": {"wall": B}})
mp = [{"when": {"up": "true"}, "apply": {"model": f"{NS}:block/shrine_brick_wall_post"}}]
for d, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
    for h, m in (("low", "shrine_brick_wall_side"), ("tall", "shrine_brick_wall_side_tall")):
        a = {"model": f"{NS}:block/{m}", "uvlock": True}
        if y:
            a["y"] = y
        mp.append({"when": {d: h}, "apply": a})
w(f"{A}/blockstates/shrine_brick_wall.json", {"multipart": mp})
loot_self("shrine_brick_wall")

# pedestal (the gem on top is drawn floating by its block entity renderer)
model("emerald_pedestal", {"parent": "minecraft:block/block", "textures": {"side": t("pedestal_side"), "top": t("pedestal_top"), "particle": t("pedestal_side")},
                           "elements": [
    {"from": [2, 0, 2], "to": [14, 3, 14], "faces": {k: {"texture": "#side"} for k in ("north", "south", "east", "west")} | {"up": {"texture": "#top"}, "down": {"texture": "#top", "cullface": "down"}}},
    {"from": [4, 3, 4], "to": [12, 11, 12], "faces": {k: {"texture": "#side"} for k in ("north", "south", "east", "west")}},
    {"from": [2, 11, 2], "to": [14, 13, 14], "faces": {k: {"texture": "#side"} for k in ("north", "south", "east", "west", "down")} | {"up": {"texture": "#top"}}}]})
bs("emerald_pedestal", {"lit=false": {"model": f"{NS}:block/emerald_pedestal"}, "lit=true": {"model": f"{NS}:block/emerald_pedestal"}})
item_block("emerald_pedestal")
loot_self("emerald_pedestal")

# ------------------------------------------------------------------ Green Hill
for n in ("checkered_soil", "light_checkered_soil", "checkered_tiles"):
    simple(n)
    loot_self(n)

for color in ("yellow", "red"):
    n = f"{color}_spring"
    model(n, {"parent": "minecraft:block/block", "textures": {"base": t("spring_base"), "coil": t("spring_coil"), "top": t(f"spring_top_{color}"),
                                                               "particle": t(f"spring_top_{color}")},
              "elements": [
                  {"from": [1, 0, 1], "to": [15, 2, 15], "faces": {k: {"texture": "#base"} for k in ("north", "south", "east", "west", "up")} | {"down": {"texture": "#base", "cullface": "down"}}},
                  {"from": [4, 2, 4], "to": [12, 6, 12], "faces": {k: {"texture": "#coil"} for k in ("north", "south", "east", "west")}},
                  {"from": [1, 6, 1], "to": [15, 9, 15], "faces": {k: {"texture": "#top"} for k in ("north", "south", "east", "west", "up", "down")}},
              ]})
    bs(n, {"": {"model": f"{NS}:block/{n}"}})
    item_block(n)
    loot_self(n)

model("dash_panel", {"parent": "minecraft:block/block", "textures": {"top": t("dash_panel"), "side": t("spring_base"), "particle": t("dash_panel")},
                     "elements": [{"from": [0, 0, 0], "to": [16, 1, 16], "faces": {
                         "up": {"texture": "#top"}, "down": {"texture": "#side", "cullface": "down"},
                         "north": {"texture": "#side", "uv": [0, 15, 16, 16]}, "south": {"texture": "#side", "uv": [0, 15, 16, 16]},
                         "east": {"texture": "#side", "uv": [0, 15, 16, 16]}, "west": {"texture": "#side", "uv": [0, 15, 16, 16]}}}]})
bs("dash_panel", {f"facing={f}": ({"model": f"{NS}:block/dash_panel", "y": y} if y else {"model": f"{NS}:block/dash_panel"})
                  for f, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))})
item_block("dash_panel")
loot_self("dash_panel")

model("ring_monitor", {"parent": "minecraft:block/block", "textures": {"screen": t("monitor_screen"), "side": t("monitor_side"), "top": t("monitor_top"),
                                                                        "particle": t("monitor_side")},
                       "elements": [{"from": [2, 0, 2], "to": [14, 15, 14], "faces": {
                           "north": {"texture": "#screen"}, "south": {"texture": "#screen"}, "east": {"texture": "#screen"}, "west": {"texture": "#screen"},
                           "up": {"texture": "#top"}, "down": {"texture": "#top", "cullface": "down"}}}]})
bs("ring_monitor", {"": {"model": f"{NS}:block/ring_monitor"}})
item_block("ring_monitor")
w(f"{D}/loot_table/blocks/ring_monitor.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{
    "type": "minecraft:item", "name": f"{NS}:ring", "functions": [
        {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 8, "max": 12}}]}]}]})

for face in range(3):
    model(f"goal_sign_{face}", {"parent": "minecraft:block/block", "textures": {"post": t("goal_post"), "face": t(f"goal_face_{face}"),
                                                                              "particle": t(f"goal_face_{face}")},
                                "elements": [
                                    {"from": [7, 0, 7], "to": [9, 9, 9], "faces": {k: {"texture": "#post"} for k in ("north", "south", "east", "west", "up", "down")}},
                                    {"from": [1, 9, 7.5], "to": [15, 16, 8.5], "faces": {
                                        "north": {"texture": "#face", "uv": [1, 1, 15, 8]}, "south": {"texture": "#face", "uv": [1, 1, 15, 8]},
                                        "east": {"texture": "#post"}, "west": {"texture": "#post"}, "up": {"texture": "#post"}, "down": {"texture": "#post"}}},
                                ]})
gv = {}
for f, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
    for face in range(3):
        v = {"model": f"{NS}:block/goal_sign_{face}"}
        if y:
            v["y"] = y
        gv[f"face={face},facing={f}"] = v
bs("goal_sign", gv)
item_block("goal_sign", "goal_sign_0")
loot_self("goal_sign")

# ------------------------------------------------------------------ tags
PICK = ["chaos_ore", "deepslate_chaos_ore", "chaos_crystal_block", "master_emerald", "shrine_stone", "shrine_bricks",
        "cracked_shrine_bricks", "chiseled_shrine_bricks", "shrine_tiles", "shrine_pillar", "shrine_brick_stairs",
        "shrine_brick_slab", "shrine_brick_wall", "emerald_pedestal", "checkered_tiles", "yellow_spring", "red_spring",
        "dash_panel", "goal_sign"]
MC = f"{RES}/data/minecraft/tags/block"
w(f"{MC}/mineable/pickaxe.json", {"replace": False, "values": [f"{NS}:{n}" for n in PICK]})
w(f"{MC}/mineable/shovel.json", {"replace": False, "values": [f"{NS}:checkered_soil", f"{NS}:light_checkered_soil"]})
w(f"{MC}/needs_iron_tool.json", {"replace": False, "values": [f"{NS}:chaos_ore", f"{NS}:deepslate_chaos_ore"]})
w(f"{MC}/needs_diamond_tool.json", {"replace": False, "values": [f"{NS}:master_emerald"]})
w(f"{MC}/walls.json", {"replace": False, "values": [f"{NS}:shrine_brick_wall"]})
w(f"{MC}/stairs.json", {"replace": False, "values": [f"{NS}:shrine_brick_stairs"]})
w(f"{MC}/slabs.json", {"replace": False, "values": [f"{NS}:shrine_brick_slab"]})
w(f"{RES}/data/minecraft/tags/item/walls.json", {"replace": False, "values": [f"{NS}:shrine_brick_wall"]})
w(f"{RES}/data/minecraft/tags/item/stairs.json", {"replace": False, "values": [f"{NS}:shrine_brick_stairs"]})
w(f"{RES}/data/minecraft/tags/item/slabs.json", {"replace": False, "values": [f"{NS}:shrine_brick_slab"]})
w(f"{D}/tags/item/chaos_emeralds.json", {"replace": False, "values": [f"#{NS}:{c}_chaos_emeralds" for c in COLORS]})
w(f"{RES}/data/c/tags/item/gems.json", {"replace": False, "values": [f"#{NS}:chaos_emeralds", f"{NS}:chaos_shard", f"{NS}:phantom_ruby"]
    + [f"{NS}:{c}_sol_emerald" for c in COLORS] + [f"{NS}:{c}_time_stone" for c in COLORS]})
w(f"{RES}/data/c/tags/block/ores.json", {"replace": False, "values": [f"{NS}:chaos_ore", f"{NS}:deepslate_chaos_ore"]})

# Chaos ore in modded dimensions: vanilla stone plus (when they're installed) DeltaItems' Dark World stones
DELTA = ["abyss_slate", "board_tiles", "card_tiles", "castle_bricks", "cliffrock", "cobbled_cliffrock", "cyber_panels", "dark_marble",
         "hopes_bricks", "hymn_bricks", "mansion_tiles", "puzzle_bricks", "rose_tiles", "sanctuary_stone", "scarlet_cobblestone",
         "scarlet_marble", "shadow_bricks", "starlight_stone", "static_stone", "studio_bricks", "tenebralith", "umbrastone"]
w(f"{D}/tags/block/modded_ore_replaceables.json", {"replace": False, "values":
    ["#minecraft:stone_ore_replaceables", "#minecraft:deepslate_ore_replaceables"]
    + [{"id": f"deltaitems:{n}", "required": False} for n in DELTA]})

# ------------------------------------------------------------------ worldgen
WG = f"{D}/worldgen"
w(f"{WG}/configured_feature/ore_chaos.json", {"type": "minecraft:ore", "config": {"size": 5, "discard_chance_on_air_exposure": 0.4, "targets": [
    {"target": {"predicate_type": "minecraft:tag_match", "tag": "minecraft:stone_ore_replaceables"}, "state": {"Name": f"{NS}:chaos_ore"}},
    {"target": {"predicate_type": "minecraft:tag_match", "tag": "minecraft:deepslate_ore_replaceables"}, "state": {"Name": f"{NS}:deepslate_chaos_ore"}}]}})
w(f"{WG}/placed_feature/ore_chaos.json", {"feature": f"{NS}:ore_chaos", "placement": [
    {"type": "minecraft:count", "count": 3}, {"type": "minecraft:in_square"},
    {"type": "minecraft:height_range", "height": {"type": "minecraft:trapezoid", "min_inclusive": {"absolute": -64}, "max_inclusive": {"absolute": 48}}},
    {"type": "minecraft:biome"}]})
w(f"{WG}/configured_feature/ore_chaos_modded.json", {"type": "minecraft:ore", "config": {"size": 5, "discard_chance_on_air_exposure": 0.2, "targets": [
    {"target": {"predicate_type": "minecraft:tag_match", "tag": "minecraft:deepslate_ore_replaceables"}, "state": {"Name": f"{NS}:deepslate_chaos_ore"}},
    {"target": {"predicate_type": "minecraft:tag_match", "tag": f"{NS}:modded_ore_replaceables"}, "state": {"Name": f"{NS}:chaos_ore"}}]}})
w(f"{WG}/placed_feature/ore_chaos_modded.json", {"feature": f"{NS}:ore_chaos_modded", "placement": [
    {"type": "minecraft:count", "count": 4}, {"type": "minecraft:in_square"},
    {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform", "min_inclusive": {"above_bottom": 0}, "max_inclusive": {"below_top": 0}}},
    {"type": "minecraft:biome"}]})

# ------------------------------------------------------------------ recipes
shapeless("ring", ["minecraft:gold_nugget"], f"{NS}:ring", 20)
for c in COLORS:
    shaped(f"{c}_chaos_emerald", ["SDS", "DGD", "SDS"], {"S": f"{NS}:chaos_shard", "D": f"minecraft:{DYES[c]}", "G": "minecraft:emerald"},
           f"{NS}:{c}_chaos_emerald")
for c in COLORS:
    w(f"{D}/tags/item/{c}_chaos_emeralds.json", {"replace": False, "values": [f"{NS}:{c}_chaos_emerald", f"{NS}:dark_{c}_chaos_emerald",
                                                                          f"{NS}:true_{c}_chaos_emerald"]})
    # Dark Chaos Emerald: a Chaos Emerald sealed in crying obsidian and ink
    shaped(f"dark_{c}_chaos_emerald", ["IOI", "OEO", "IOI"], {"I": "minecraft:ink_sac", "O": "minecraft:crying_obsidian",
                                                              "E": f"{NS}:{c}_chaos_emerald"}, f"{NS}:dark_{c}_chaos_emerald")
for c in COLORS:
    # Inverted Emerald: a Chaos Emerald turned inside out with amethyst and chorus
    shaped(f"inverted_{c}_chaos_emerald", ["ACA", "CEC", "ACA"], {"A": "minecraft:amethyst_shard", "C": "minecraft:popped_chorus_fruit",
                                                                  "E": f"{NS}:{c}_chaos_emerald"}, f"{NS}:inverted_{c}_chaos_emerald")
    w(f"{D}/tags/item/{c}_chaos_emeralds.json", {"replace": False, "values": [f"{NS}:{c}_chaos_emerald", f"{NS}:dark_{c}_chaos_emerald",
        f"{NS}:true_{c}_chaos_emerald"] + [f"{NS}:{s}_{c}_chaos_emerald" for s in ("inverted", "cyber", "shard", "paradox", "void", "world", "wisp", "crystal")]})
    # the newer sets: a Chaos Emerald worked with their own materials
    for _s, _pat, _keys in (("cyber", ["RCR", "CEC", "RCR"], {"R": "minecraft:redstone", "C": "minecraft:copper_ingot"}),
                            ("shard", ["SAS", "AEA", "SAS"], {"S": f"{NS}:chaos_shard", "A": "minecraft:amethyst_shard"}),
                            ("void", ["OYO", "YEY", "OYO"], {"O": "minecraft:crying_obsidian", "Y": "minecraft:ender_eye"}),
                            ("world", ["GRG", "RER", "GRG"], {"G": "minecraft:gold_ingot", "R": f"{NS}:ring"}),
                            ("wisp", ["GLG", "LEL", "GLG"], {"G": "minecraft:glowstone_dust", "L": "minecraft:glow_ink_sac"}),
                            ("crystal", ["QAQ", "AEA", "QAQ"], {"Q": "minecraft:quartz", "A": "minecraft:amethyst_block"})):
        shaped(f"{_s}_{c}_chaos_emerald", _pat, dict(_keys, E=f"{NS}:{c}_chaos_emerald"), f"{NS}:{_s}_{c}_chaos_emerald")
# a set's seven emeralds fuse into its Fractured Emerald
for set_id in G.SETS:
    if set_id == "paradox":
        continue  # Paradox Prisms are creative-only
    shapeless(f"{set_id}_fractured_emerald",
              [f"{NS}:{c}_chaos_emerald" if set_id == "chaos" else f"{NS}:{set_id}_{c}_chaos_emerald" for c in COLORS],
              f"{NS}:{set_id}_fractured_emerald")
# Sol Emeralds: a Chaos Emerald of the colour, steeped in fire
for c in COLORS:
    shaped(f"{c}_sol_emerald", ["BMB", "MEM", "BMB"], {"B": "minecraft:blaze_powder", "M": "minecraft:magma_cream", "E": f"#{NS}:{c}_chaos_emeralds"},
           f"{NS}:{c}_sol_emerald")
    shaped(f"{c}_time_stone", ["ACA", "CEC", "ACA"], {"A": "minecraft:amethyst_shard", "C": "minecraft:clock", "E": f"#{NS}:{c}_chaos_emeralds"},
           f"{NS}:{c}_time_stone")
shapeless("personality_quiz", ["minecraft:book", f"{NS}:chaos_shard", "minecraft:feather"], f"{NS}:personality_quiz")
shaped("phantom_ruby", ["XSX", "SRS", "XSX"], {"X": "minecraft:echo_shard", "S": f"{NS}:chaos_shard", "R": f"#{NS}:red_chaos_emeralds"},
       f"{NS}:phantom_ruby")
shaped("chaos_crystal_block", ["SSS", "SSS", "SSS"], {"S": f"{NS}:chaos_shard"}, f"{NS}:chaos_crystal_block")
shapeless("chaos_shard_from_block", [f"{NS}:chaos_crystal_block"], f"{NS}:chaos_shard", 9)
shaped("master_emerald", ["CCC", "CEC", "CCC"], {"C": f"{NS}:chaos_crystal_block", "E": "minecraft:emerald_block"}, f"{NS}:master_emerald")
for ore in ("chaos_ore", "deepslate_chaos_ore"):
    smelt(f"chaos_shard_from_smelting_{ore}", f"{NS}:{ore}", f"{NS}:chaos_shard", "smelting", 1.0, 200)
    smelt(f"chaos_shard_from_blasting_{ore}", f"{NS}:{ore}", f"{NS}:chaos_shard", "blasting", 1.0, 100)
shaped("shrine_stone", ["SSS", "SDS", "SSS"], {"S": "minecraft:stone", "D": "minecraft:green_dye"}, f"{NS}:shrine_stone", 8)
shaped("shrine_bricks", ["SS", "SS"], {"S": f"{NS}:shrine_stone"}, f"{NS}:shrine_bricks", 4)
shaped("shrine_tiles", ["SS", "SS"], {"S": f"{NS}:shrine_bricks"}, f"{NS}:shrine_tiles", 4)
shaped("shrine_pillar", ["S", "S"], {"S": f"{NS}:shrine_bricks"}, f"{NS}:shrine_pillar", 2)
shaped("chiseled_shrine_bricks", ["S", "C", "S"], {"S": f"{NS}:shrine_brick_slab", "C": f"{NS}:chaos_shard"}, f"{NS}:chiseled_shrine_bricks", 2)
shaped("shrine_brick_stairs", ["S  ", "SS ", "SSS"], {"S": f"{NS}:shrine_bricks"}, f"{NS}:shrine_brick_stairs", 4)
shaped("shrine_brick_slab", ["SSS"], {"S": f"{NS}:shrine_bricks"}, f"{NS}:shrine_brick_slab", 6)
shaped("shrine_brick_wall", ["SSS", "SSS"], {"S": f"{NS}:shrine_bricks"}, f"{NS}:shrine_brick_wall", 6)
smelt("cracked_shrine_bricks", f"{NS}:shrine_bricks", f"{NS}:cracked_shrine_bricks", "smelting", 0.1, 200)
for res, n in (("shrine_bricks", 1), ("shrine_tiles", 1), ("shrine_pillar", 1), ("chiseled_shrine_bricks", 1),
               ("shrine_brick_stairs", 1), ("shrine_brick_slab", 2), ("shrine_brick_wall", 1)):
    cutting(f"{res}_from_shrine_stone_stonecutting", f"{NS}:shrine_stone", f"{NS}:{res}", n)
shaped("emerald_pedestal", ["SGS", " B ", "SBS"], {"S": f"{NS}:shrine_brick_slab", "B": f"{NS}:shrine_bricks", "G": "minecraft:gold_ingot"},
       f"{NS}:emerald_pedestal")
shaped("checkered_soil", ["DT", "TD"], {"D": "minecraft:dirt", "T": "minecraft:brown_terracotta"}, f"{NS}:checkered_soil", 4)
shaped("light_checkered_soil", ["DT", "TD"], {"D": "minecraft:dirt", "T": "minecraft:orange_terracotta"}, f"{NS}:light_checkered_soil", 4)
shaped("checkered_tiles", ["DT", "TD"], {"D": "minecraft:smooth_stone", "T": "minecraft:brown_terracotta"}, f"{NS}:checkered_tiles", 4)
shaped("yellow_spring", ["YYY", " S ", "III"], {"Y": "minecraft:yellow_dye", "S": "minecraft:slime_ball", "I": "minecraft:iron_ingot"}, f"{NS}:yellow_spring", 2)
shaped("red_spring", ["RRR", "SSS", "III"], {"R": "minecraft:red_dye", "S": "minecraft:slime_ball", "I": "minecraft:iron_ingot"}, f"{NS}:red_spring", 2)
shaped("dash_panel", ["GRG", "III"], {"G": "minecraft:gold_ingot", "R": "minecraft:redstone", "I": "minecraft:iron_ingot"}, f"{NS}:dash_panel", 3)
shaped("ring_monitor", ["GGG", "GRG", "III"], {"G": "minecraft:glass_pane", "R": f"{NS}:ring", "I": "minecraft:iron_ingot"}, f"{NS}:ring_monitor")
shaped("goal_sign", ["PPP", "PRP", " S "], {"P": "minecraft:iron_ingot", "R": f"{NS}:ring", "S": "minecraft:stick"}, f"{NS}:goal_sign")
# compat: DeltaItems' Dark Dollars trade for rings
shapeless("rings_from_dark_dollar", ["deltaitems:dark_dollar"], f"{NS}:ring", 10,
          [{"condition": "fabric:all_mods_loaded", "values": ["deltaitems"]}])

# ------------------------------------------------------------------ advancements
def adv(name, parent, icon, title, desc, criteria, frame="task", background=None, hidden=False):
    d = {"icon": {"id": icon}, "title": title, "description": desc, "frame": frame, "show_toast": True,
         "announce_to_chat": True, "hidden": hidden}
    if background:
        d["background"] = background
    a = {"display": d, "criteria": criteria}
    if parent:
        a["parent"] = parent
    w(f"{D}/advancement/{name}.json", a)


def has(*items):
    return {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": i} for i in items]}}


adv("root", None, f"{NS}:green_chaos_emerald", "ChaosSuper", "The servers are the seven Chaos.",
    {"ring": has(f"{NS}:ring"), "shard": has(f"{NS}:chaos_shard")}, background="minecraft:textures/block/emerald_block.png")
w(f"{D}/advancement/root.json", {**json.load(open(f"{D}/advancement/root.json")), "requirements": [["ring", "shard"]]})
adv("first_emerald", f"{NS}:root", f"{NS}:red_chaos_emerald", "Chaos is Power", "Craft a Chaos Emerald.",
    {c: has(f"{NS}:{c}_chaos_emerald") for c in COLORS})
w(f"{D}/advancement/first_emerald.json", {**json.load(open(f"{D}/advancement/first_emerald.json")), "requirements": [COLORS]})
adv("all_seven", f"{NS}:first_emerald", f"{NS}:white_chaos_emerald", "The Seven Chaos", "Carry all seven Chaos Emeralds at once.",
    {"all": has(*[f"{NS}:{c}_chaos_emerald" for c in COLORS])}, frame="challenge")
adv("master_emerald", f"{NS}:root", f"{NS}:master_emerald", "Guardian", "Make the Master Emerald.",
    {"get": has(f"{NS}:master_emerald")}, frame="goal")
adv("super", f"{NS}:all_seven", f"{NS}:yellow_chaos_emerald", "Super!", "Go Super.",
    {"go": {"trigger": "minecraft:impossible"}}, frame="challenge")
adv("hyper", f"{NS}:first_emerald", f"{NS}:cyan_chaos_emerald", "Half the Power, All the Style", "Go Hyper with fewer than seven emeralds.",
    {"go": {"trigger": "minecraft:impossible"}}, frame="goal")
adv("master", f"{NS}:master_emerald", f"{NS}:master_emerald", "Guardian's Might", "Go Master Super with the Master Emerald.",
    {"go": {"trigger": "minecraft:impossible"}}, frame="challenge")
adv("fractured", f"{NS}:all_seven", f"{NS}:chaos_fractured_emerald", "Shattered", "Fuse a set's seven emeralds into a Fractured Emerald.",
    {s: has(f"{NS}:{s}_fractured_emerald") for s in G.SETS})
w(f"{D}/advancement/fractured.json", {**json.load(open(f"{D}/advancement/fractured.json")), "requirements": [list(G.SETS)]})
adv("omega", f"{NS}:fractured", f"{NS}:dark_fractured_emerald", "OMEGA", "Carry Fractured Emeralds and go Omega (full power with all ten sets').",
    {"go": {"trigger": "minecraft:impossible"}}, frame="challenge")
adv("burning", f"{NS}:first_emerald", f"{NS}:red_sol_emerald", "Burning Bright", "Go Burning Super with the seven Sol Emeralds.",
    {"go": {"trigger": "minecraft:impossible"}}, frame="challenge")
adv("phantom_ruby", f"{NS}:first_emerald", f"{NS}:phantom_ruby", "Illusion", "Use the Phantom Ruby.",
    {"go": {"trigger": "minecraft:impossible"}}, frame="goal")
adv("personality", f"{NS}:root", f"{NS}:personality_quiz", "Know Thyself", "Find your personality with the Personality Quiz.",
    {"go": {"trigger": "minecraft:impossible"}})
adv("copycat", f"{NS}:personality", f"{NS}:personality_quiz", "Biodata Acquired", "As a Copycat, copy someone's personality.",
    {"go": {"trigger": "minecraft:impossible"}}, frame="goal")
adv("dark", f"{NS}:first_emerald", f"{NS}:dark_purple_chaos_emerald", "Darkness Within", "Go Dark Super with the seven Dark Chaos Emeralds.",
    {"go": {"trigger": "minecraft:impossible"}}, frame="challenge")
adv("mimic", f"{NS}:personality", f"{NS}:personality_quiz", "Who Are You?", "As a Mimic, become another player.",
    {"go": {"trigger": "minecraft:impossible"}})
adv("mirror_double", f"{NS}:first_emerald", f"{NS}:inverted_green_chaos_emerald", "Face Yourself",
    "Defeat your Mirror Double to unlock Mirror Super.", {"go": {"trigger": "minecraft:impossible"}}, frame="challenge")
for _f, _icon, _t, _d in (("cyber", "cyber_green", "Upload Complete", "Go Cyber Super with the seven Cyber Emeralds."),
                         ("shard", "shard_red", "Sharp Edges", "Go Shard Super with the seven Chaos Shards."),
                         ("paradox", "paradox_cyan", "Time Paradox", "Go Paradox Super with the seven Paradox Prisms (creative only)."),
                         ("void", "void_purple", "Into the Void", "Go Void Super with the seven Void Emeralds."),
                         ("darkspine", "world_purple", "Rings of Emotion", "Become Darkspine with the seven World Rings."),
                         ("wisp", "wisp_yellow", "Color Power", "Go Wisp Super with the seven Wisp Cores."),
                         ("crystal", "crystal_cyan", "Crystal Clear", "Go Crystal Super with the seven Chaos Crystals.")):
    adv(_f, f"{NS}:first_emerald", f"{NS}:{_icon}_chaos_emerald", _t, _d, {"go": {"trigger": "minecraft:impossible"}}, frame="challenge")
adv("fleetway", f"{NS}:first_emerald", f"{NS}:dark_red_chaos_emerald", "Out of Control",
    "Go Fleetway with all seven Chaos and all seven Dark Chaos Emeralds.", {"go": {"trigger": "minecraft:impossible"}}, frame="challenge")
adv("mimic_fake", f"{NS}:personality", f"{NS}:personality_quiz", "Nobody You Know", "As a Mimic, become someone who doesn't exist.",
    {"go": {"trigger": "minecraft:impossible"}})
adv("mirror", f"{NS}:first_emerald", f"{NS}:inverted_white_chaos_emerald", "Through the Looking Glass",
    "Go Mirror Super with the seven Inverted Emeralds.", {"go": {"trigger": "minecraft:impossible"}}, frame="challenge")
adv("team", f"{NS}:first_emerald", f"{NS}:white_chaos_emerald", "Team Blast", "Go Team Super with your friends.",
    {"go": {"trigger": "minecraft:impossible"}}, frame="challenge")
adv("neo_unlocked", f"{NS}:copycat", f"{NS}:cyan_chaos_emerald", "Imitation of Power", "As a Copycat, biocopy someone in a Super form.",
    {"go": {"trigger": "minecraft:impossible"}}, frame="goal")
adv("neo", f"{NS}:neo_unlocked", f"{NS}:cyan_chaos_emerald", "NEO", "Go Neo: Super, with no emeralds at all.",
    {"go": {"trigger": "minecraft:impossible"}}, frame="challenge")
adv("true", f"{NS}:omega", f"{NS}:dark_fractured_emerald", "TRUE Power", "With Super, Burning and a full Omega (every set's Fractured Emerald) within reach, become all of them at once: TRUE Super.",
    {"go": {"trigger": "minecraft:impossible"}}, frame="challenge", hidden=True)
adv("chaos_control", f"{NS}:first_emerald", f"{NS}:purple_chaos_emerald", "Chaos Control!", "Stop time.",
    {"go": {"trigger": "minecraft:impossible"}})

# ------------------------------------------------------------------ lang
L = {
    "itemGroup.chaossuper.main": "ChaosSuper",
    "item.chaossuper.ring": "Ring",
    "item.chaossuper.chaos_shard": "Chaos Shard",
    "item.chaossuper.master_emerald": "Master Emerald",
    "block.chaossuper.master_emerald": "Master Emerald",
    "block.chaossuper.chaos_ore": "Chaos Ore",
    "block.chaossuper.deepslate_chaos_ore": "Deepslate Chaos Ore",
    "block.chaossuper.chaos_crystal_block": "Block of Chaos Crystal",
    "block.chaossuper.shrine_stone": "Shrine Stone",
    "block.chaossuper.shrine_bricks": "Shrine Bricks",
    "block.chaossuper.cracked_shrine_bricks": "Cracked Shrine Bricks",
    "block.chaossuper.chiseled_shrine_bricks": "Chiseled Shrine Bricks",
    "block.chaossuper.shrine_tiles": "Shrine Tiles",
    "block.chaossuper.shrine_pillar": "Shrine Pillar",
    "block.chaossuper.shrine_brick_stairs": "Shrine Brick Stairs",
    "block.chaossuper.shrine_brick_slab": "Shrine Brick Slab",
    "block.chaossuper.shrine_brick_wall": "Shrine Brick Wall",
    "block.chaossuper.emerald_pedestal": "Emerald Pedestal",
    "block.chaossuper.checkered_soil": "Checkered Soil",
    "block.chaossuper.light_checkered_soil": "Light Checkered Soil",
    "block.chaossuper.checkered_tiles": "Checkered Tiles",
    "block.chaossuper.yellow_spring": "Yellow Spring",
    "block.chaossuper.red_spring": "Red Spring",
    "block.chaossuper.dash_panel": "Dash Panel",
    "block.chaossuper.ring_monitor": "Ring Monitor",
    "block.chaossuper.goal_sign": "Goal Sign",
    "tooltip.chaossuper.chaos_emerald": "One of seven. Carry them all to go Super, or fewer to go Hyper.",
    "tooltip.chaossuper.chaos_emerald.control": "Hold one and press Chaos Control (Z).",
    "tooltip.chaossuper.master_emerald": "The emerald that controls the Chaos. Carry it to go Super.",
    "key.categories.chaossuper": "ChaosSuper",
    "key.chaossuper.transform": "Go Super / Hyper (toggle)",
    "key.chaossuper.chaos_control": "Chaos Control (sneak: Chaos Blast)",
    "key.chaossuper.homing": "Homing Attack",
    "key.chaossuper.menu": "ChaosSuper Menu",
    "message.chaossuper.super": "SUPER!",
    "message.chaossuper.hyper": "HYPER! (%s%% power)",
    "message.chaossuper.revert": "You return to normal.",
    "message.chaossuper.out_of_rings": "Out of rings!",
    "message.chaossuper.lost_emeralds": "The emeralds' power fades...",
    "message.chaossuper.battle": "The Chaos Emeralds won't work in a battle.",
    "message.chaossuper.disabled": "Transforming is switched off on this server.",
    "message.chaossuper.ops_only": "Only operators can transform here.",
    "message.chaossuper.cooldown": "Not yet... the emeralds are recharging.",
    "message.chaossuper.no_emeralds": "You need the Chaos Emeralds (or the Master Emerald).",
    "message.chaossuper.not_enough_emeralds": "You need more Chaos Emeralds.",
    "message.chaossuper.need_rings": "You need at least %s rings.",
    "message.chaossuper.ability_cooldown": "Recharging (%ss)",
    "message.chaossuper.blast_needs_super": "Chaos Blast needs Super or Hyper.",
    "message.chaossuper.ring_cost": "That costs %s rings.",
    "message.chaossuper.cc_needs_emerald": "Hold a Chaos Emerald (or go Super) to use Chaos Control.",
    "message.chaossuper.cc_off": "That Chaos Control is switched off on this server.",
    "message.chaossuper.chaos_control": "Chaos... Control!",
    "message.chaossuper.chaos_blast": "Chaos... BLAST!",
    "message.chaossuper.warp_blocked": "No room to warp there.",
}
for c in COLORS:
    L[f"item.chaossuper.{c}_chaos_emerald"] = f"{c.capitalize()} Chaos Emerald"
    L[f"item.chaossuper.{c}_sol_emerald"] = f"{c.capitalize()} Sol Emerald"
    L[f"item.chaossuper.{c}_time_stone"] = f"{c.capitalize()} Time Stone"
    L[f"item.chaossuper.dark_{c}_chaos_emerald"] = f"Dark {c.capitalize()} Chaos Emerald"
    L[f"item.chaossuper.true_{c}_chaos_emerald"] = f"True {c.capitalize()} Chaos Emerald"
L["item.chaossuper.chaos_fractured_emerald"] = "Fractured Chaos Emerald"
L["item.chaossuper.dark_fractured_emerald"] = "Fractured Dark Chaos Emerald"
for c in COLORS:
    L[f"item.chaossuper.inverted_{c}_chaos_emerald"] = f"Inverted {c.capitalize()} Emerald"
L["item.chaossuper.inverted_fractured_emerald"] = "Fractured Inverted Emerald"
L["set.chaossuper.inverted"] = "Inverted Emeralds"
for _s, _name, _set in (("cyber", "Cyber {} Emerald", "Cyber Emeralds"), ("shard", "{} Chaos Shard", "Chaos Shards"),
                        ("paradox", "{} Paradox Prism", "Paradox Prisms"), ("void", "Void {} Emerald", "Void Emeralds"),
                        ("world", "{} World Ring", "World Rings"), ("wisp", "{} Wisp Core", "Wisp Cores"),
                        ("crystal", "{} Chaos Crystal", "Chaos Crystals")):
    for c in COLORS:
        L[f"item.chaossuper.{_s}_{c}_chaos_emerald"] = _name.format(c.capitalize())
    L[f"item.chaossuper.{_s}_fractured_emerald"] = "Fractured " + _set[:-1]
    L[f"set.chaossuper.{_s}"] = _set
L["set.chaossuper.chaos"] = "Chaos Emeralds"
L["set.chaossuper.dark"] = "Dark Chaos Emeralds"
L.update({
    "item.chaossuper.phantom_ruby": "Phantom Ruby",
    "tooltip.chaossuper.set": "%s",
    "tooltip.chaossuper.chaos_emerald.use": "Hold one and press Chaos Control (Z).",
    "tooltip.chaossuper.fractured_emerald": "A whole set's seven emeralds, fused and cracked. Carry both Fractured Emeralds to go Omega.",
    "tooltip.chaossuper.fractured_emerald.use": "Omega: ten times the power of Super.",
    "tooltip.chaossuper.sol_emerald": "An emerald from another world, burning with its sun. Carry all seven for Burning Super.",
    "tooltip.chaossuper.sol_emerald.use": "Burning Super sets everything you hit on fire.",
    "tooltip.chaossuper.time_stone": "One of the seven Time Stones.",
    "tooltip.chaossuper.time_stone.use": "All seven: longer time stops, faster recharge, and Time Warp.",
    "tooltip.chaossuper.phantom_ruby": "It shows the world what it wants to see.",
    "tooltip.chaossuper.phantom_ruby.use": "Chaos Control (Phantom mode): monsters turn on each other and you vanish.",
    "message.chaossuper.master": "MASTER SUPER!",
    "message.chaossuper.burning": "BURNING SUPER!",
    "message.chaossuper.omega": "O M E G A",
    "message.chaossuper.phantom": "Phantom... Illusion!",
    "message.chaossuper.needs_ruby": "You need the Phantom Ruby.",
    "message.chaossuper.needs_time_stones": "Time Warp needs all seven Time Stones (or Omega).",
    "effect.chaossuper.super_form": "Super Form",
    "tooltip.chaossuper.true_emerald": "A True Chaos Emerald. The whole server hears when it changes hands.",
    "tooltip.chaossuper.true_emerald.use": "Counts as a Chaos Emerald. Creative only.",
    "message.chaossuper.dark": "DARK SUPER!",
    "message.chaossuper.neo": "NEO!",
    "message.chaossuper.true": "T R U E   S U P E R",
    "message.chaossuper.mirror": "MIRROR SUPER!",
    "message.chaossuper.cyber": "CYBER SUPER!",
    "message.chaossuper.shard": "SHARD SUPER!",
    "message.chaossuper.paradox": "PARADOX SUPER!",
    "message.chaossuper.void": "VOID SUPER!",
    "message.chaossuper.darkspine": "D A R K S P I N E",
    "message.chaossuper.wisp": "WISP SUPER!",
    "message.chaossuper.crystal": "CRYSTAL SUPER!",
    "message.chaossuper.fleetway": "F L E E T W A Y",
    "message.chaossuper.fleetway.rage": "YOU'VE LOST CONTROL",
    "message.chaossuper.fleetway.calm": "You come back to yourself...",
    "message.chaossuper.team_super": "TEAM SUPER!",
    "message.chaossuper.team.join_button": "Join",
    "message.chaossuper.team.join_hover": "Join the Team Super (or press your Super key)",
    "message.chaossuper.team.invite": "%s is calling for a Team %s! Press your Super key or click within %s s.",
    "message.chaossuper.merged": "%s + %s",
    "message.chaossuper.team_merged": "TEAM %s",
    "message.chaossuper.form_unavailable": "You can't take that form right now.",
    "screen.chaossuper.form_wheel": "Choose your form",
    "screen.chaossuper.team": "TEAM",
    "screen.chaossuper.merge": "MERGE",
    "screen.chaossuper.wheel_hint": "Click a form (or press its number). Esc to cancel.",
    "screen.chaossuper.wheel_hint_merge": "Click a form to become it. Right-click two, then click the centre to merge them. Esc to cancel.",
    "effect.chaossuper.merged_form": "Merged Form",
    "message.chaossuper.team.waiting": "Calling a Team Super... (%s nearby)",
    "message.chaossuper.team.joined": "You're in!",
    "message.chaossuper.team.none": "There's no Team Super to join.",
    "message.chaossuper.team.failed": "The Team Super fell apart: not enough emeralds between you.",
    "message.chaossuper.team.strayed": "You strayed too far from your team.",
    "message.chaossuper.team.split": "Your team no longer holds all seven emeralds.",
    "message.chaossuper.true.claimed": "%s has claimed the %s!",
    "message.chaossuper.true.changed": "The %2$s is now in the hands of %1$s!",
    "message.chaossuper.true.placed": "%s placed the %s on a pedestal.",
    "message.chaossuper.true.placed_at": "%s placed the %s on a pedestal at %s, %s, %s.",
    "message.chaossuper.true.taken": "%s took the %s from its pedestal!",
    "message.chaossuper.true.taken_at": "%s took the %s from its pedestal at %s, %s, %s!",
    "message.chaossuper.neo.unlocked": "You copied %s's Super biodata. NEO unlocked: you can go Super with no emeralds (at a heavy ring cost).",
    "message.chaossuper.copycat.alert_super": "You sense %s in %s form, %s m away.",
    "message.chaossuper.copycat.alert_emeralds": "You sense %s carrying %s Chaos Emerald(s), %s m away.",
    "form.chaossuper.super": "Super",
    "form.chaossuper.hyper": "Hyper",
    "form.chaossuper.master": "Master Super",
    "form.chaossuper.burning": "Burning Super",
    "form.chaossuper.omega": "Omega",
    "form.chaossuper.dark": "Dark Super",
    "form.chaossuper.neo": "Neo",
    "form.chaossuper.true": "TRUE Super",
    "form.chaossuper.none": "normal",
    "effect.chaossuper.personality": "Personality",
    "item.chaossuper.personality_quiz": "Personality Quiz",
    "tooltip.chaossuper.personality_quiz": "Who are you, really? Use it to find out.",
    "hud.chaossuper.copying": "%s (copy %s)",
    "message.chaossuper.personality.chosen": "Your personality: %s",
    "message.chaossuper.personality.ops_pick": "Only operators can pick a personality without taking the quiz.",
    "message.chaossuper.personality.locked": "You've already found your personality (retakes are off on this server).",
    "message.chaossuper.scan.nothing": "Nothing to scan.",
    "message.chaossuper.scan.copycat": "A copy of a copy... the biodata is just static.",
    "message.chaossuper.scan.no_biodata": "No usable biodata from %s.",
    "message.chaossuper.scan.copied": "Biodata copied: %s from %s (%ss)",
    "message.chaossuper.scan.expired": "Your copied personality fades.",
    "quiz.chaossuper.back": "Back to the quiz",
    "quiz.chaossuper.accept": "That's me!",
    "quiz.chaossuper.retake": "Retake",
    "quiz.chaossuper.pick": "Pick directly (op)",
    "quiz.chaossuper.pick_hint": "Pick a personality outright (hover for its perk).",
    "quiz.chaossuper.current": "Current personality: %s",
    "quiz.chaossuper.you_are": "You are...",
    "quiz.chaossuper.progress": "Question %s of %s",
    "quiz.chaossuper.q1": "A race is about to start. You...",
    "quiz.chaossuper.a1a": "...already crossed the finish line.",
    "quiz.chaossuper.a1b": "...built a faster car the night before.",
    "quiz.chaossuper.a1c": "...guard the track so nobody cheats.",
    "quiz.chaossuper.a1d": "...watch the winner closely and copy their technique.",
    "quiz.chaossuper.q2": "A friend is in trouble.",
    "quiz.chaossuper.a2a": "Run straight in. Think later.",
    "quiz.chaossuper.a2b": "Help them, then a big hug.",
    "quiz.chaossuper.a2c": "Handle it quietly. Alone.",
    "quiz.chaossuper.a2d": "Make a plan first.",
    "quiz.chaossuper.q3": "Pick a place to relax.",
    "quiz.chaossuper.a3a": "A sunny beach with a fishing rod.",
    "quiz.chaossuper.a3b": "The edge of a volcano.",
    "quiz.chaossuper.a3c": "Someone else's treasure vault.",
    "quiz.chaossuper.a3d": "A workshop full of spare parts.",
    "quiz.chaossuper.q4": "What's your weakness?",
    "quiz.chaossuper.a4a": "Water.",
    "quiz.chaossuper.a4b": "Trusting people too easily.",
    "quiz.chaossuper.a4c": "Nothing. I was built perfect.",
    "quiz.chaossuper.a4d": "Shiny things.",
    "quiz.chaossuper.q5": "Pick a power.",
    "quiz.chaossuper.a5a": "Moving things with my mind.",
    "quiz.chaossuper.a5b": "Controlling fire.",
    "quiz.chaossuper.a5c": "Bending time and space.",
    "quiz.chaossuper.a5d": "Becoming anyone.",
    "quiz.chaossuper.q6": "Someone insults you.",
    "quiz.chaossuper.a6a": "Laugh it off.",
    "quiz.chaossuper.a6b": "Punch first.",
    "quiz.chaossuper.a6c": "Lift their wallet on the way past.",
    "quiz.chaossuper.a6d": "Calmly explain why they're wrong.",
    "quiz.chaossuper.q7": "Favourite food?",
    "quiz.chaossuper.a7a": "Chili dogs.",
    "quiz.chaossuper.a7b": "Whatever I catch fishing.",
    "quiz.chaossuper.a7c": "Oil. Premium grade.",
    "quiz.chaossuper.a7d": "Whatever you're eating.",
    "quiz.chaossuper.q8": "The world is ending. You...",
    "quiz.chaossuper.a8a": "...save it. Obviously.",
    "quiz.chaossuper.a8b": "...saw this coming ages ago.",
    "quiz.chaossuper.a8c": "...burn the bad guys to cinders.",
    "quiz.chaossuper.a8d": "...study exactly how the hero does it.",
    "personality.chaossuper.none": "No personality",
    "personality.chaossuper.none.perk": "Take the Personality Quiz to find yours.",
    "personality.chaossuper.speedy": "Speedy",
    "personality.chaossuper.speedy.perk": "Gotta go fast: +10% speed, and Sonic-style running that builds momentum (a weaker taste of Super).",
    "personality.chaossuper.clever": "Clever",
    "personality.chaossuper.clever.perk": "Jump again in midair and hold to fly for a few seconds, Tails-style. Half fall damage.",
    "personality.chaossuper.tough": "Tough",
    "personality.chaossuper.tough.perk": "+2 attack damage, +40% mining speed, and jump again in midair to glide like Knuckles.",
    "personality.chaossuper.edgy": "Edgy",
    "personality.chaossuper.edgy.perk": "Chaos Warp (short range) with no emerald at all, and Chaos Control recharges 25% faster.",
    "personality.chaossuper.kind": "Kind",
    "personality.chaossuper.kind.perk": "Slowly heals every player near you. Your hits knock enemies back harder.",
    "personality.chaossuper.fiery": "Fiery",
    "personality.chaossuper.fiery.perk": "Fire and lava can't hurt you, and your hits set things alight.",
    "personality.chaossuper.psychic": "Psychic",
    "personality.chaossuper.psychic.perk": "Items float to you from 7 blocks away. Sneak in midair to drift down slowly.",
    "personality.chaossuper.sly": "Sly",
    "personality.chaossuper.sly.perk": "Stay still while sneaking for 2 seconds to turn invisible. +1 luck.",
    "personality.chaossuper.easygoing": "Easygoing",
    "personality.chaossuper.easygoing.perk": "Hunger drains slower, you hold your breath twice as long, +1 luck.",
    "personality.chaossuper.mechanical": "Mechanical",
    "personality.chaossuper.mechanical.perk": "+2 armor, you never drown, and poison and wither don't take.",
    "personality.chaossuper.mimic": "Mimic",
    "personality.chaossuper.mimic.perk": "No Chaos Control. Instead your Chaos Control key turns you into the player you look at: their skin, name, personality, Super form skins and themes, until you press it again. Now and then you glitch...",
    "personality.chaossuper.copycat": "Copycat",
    "personality.chaossuper.copycat.perk": "No Chaos Control. Instead your Chaos Control key scans whoever (or whatever) you look at and copies their personality for a few minutes.",
    "effect.chaossuper.transforming": "Transforming",
})
exec(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "gen_sonic.py")).read())
w(f"{A}/lang/en_us.json", L)
print("data generated")

# gem meshes from tools/gem_models/*.bbmodel
import runpy as _rp
_rp.run_path("tools/make_gem_models.py", run_name="__main__")
_rp.run_path("tools/gen_gem_shapes.py", run_name="__main__")
