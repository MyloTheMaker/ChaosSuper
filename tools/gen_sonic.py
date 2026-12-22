# Run from gen_data.py (exec'd just before the lang file is written): the "Sonic world" extras.
# Uses gen_data's helpers (w, bs, model, item_model, item_block, item_flat, t, shaped, shapeless, adv, has, L, ...).

# ------------------------------------------------------------------ item monitors
MONITORS = {"speed_monitor": ("Speed Shoes Monitor", "minecraft:sugar"), "shield_monitor": ("Shield Monitor", "minecraft:shield"),
            "invincibility_monitor": ("Invincibility Monitor", None), "life_monitor": ("1-Up Monitor", None),
            "flame_shield_monitor": ("Flame Shield Monitor", None), "bubble_shield_monitor": ("Bubble Shield Monitor", None),
            "lightning_shield_monitor": ("Lightning Shield Monitor", None)}
for n, (title, extra) in MONITORS.items():
    model(n, {"parent": "minecraft:block/block", "textures": {"screen": t(f"{n}_screen"), "top": t("monitor_top"), "particle": t("monitor_side")},
              "elements": [{"from": [2, 0, 2], "to": [14, 15, 14], "faces": {
                  "north": {"texture": "#screen"}, "south": {"texture": "#screen"}, "east": {"texture": "#screen"}, "west": {"texture": "#screen"},
                  "up": {"texture": "#top"}, "down": {"texture": "#top", "cullface": "down"}}}]})
    bs(n, {"": {"model": f"{NS}:block/{n}"}})
    item_block(n)
    # breaking one gives its power-up; only silk touch keeps the monitor
    w(f"{D}/loot_table/blocks/{n}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [
        {"type": "minecraft:item", "name": f"{NS}:{n}", "conditions": [SILK]}]}]})
    L[f"block.chaossuper.{n}"] = title
shapeless("speed_monitor", [f"{NS}:ring_monitor", "minecraft:sugar", "minecraft:feather"], f"{NS}:speed_monitor")
shapeless("shield_monitor", [f"{NS}:ring_monitor", "minecraft:shield"], f"{NS}:shield_monitor")
shapeless("invincibility_monitor", [f"{NS}:ring_monitor", "minecraft:golden_apple", "minecraft:glowstone_dust", "minecraft:blaze_powder"],
          f"{NS}:invincibility_monitor")
shapeless("flame_shield_monitor", [f"{NS}:shield_monitor", "minecraft:blaze_powder"], f"{NS}:flame_shield_monitor")
shapeless("bubble_shield_monitor", [f"{NS}:shield_monitor", "minecraft:prismarine_crystals"], f"{NS}:bubble_shield_monitor")
shapeless("lightning_shield_monitor", [f"{NS}:shield_monitor", "minecraft:copper_ingot", "minecraft:glowstone_dust"], f"{NS}:lightning_shield_monitor")
simple("bumper")
loot_self("bumper")
shaped("bumper", ["WRW", "RSR", "WRW"], {"W": "minecraft:white_concrete", "R": "minecraft:red_concrete", "S": "minecraft:slime_ball"}, f"{NS}:bumper", 4)
shapeless("life_monitor", [f"{NS}:ring_monitor", "minecraft:golden_apple"] + [f"{NS}:ring"] * 7, f"{NS}:life_monitor")

# ------------------------------------------------------------------ star post
for state in ("off", "on"):
    lamp = "star_post_lamp_on" if state == "on" else "star_post_lamp_off"
    model(f"star_post_{state}", {"parent": "minecraft:block/block", "textures": {"post": t("star_post"), "lamp": t(lamp), "particle": t("star_post")},
                                 "elements": [
                                     {"from": [7, 0, 7], "to": [9, 12, 9], "faces": {k: {"texture": "#post"} for k in ("north", "south", "east", "west", "up", "down")}},
                                     {"from": [5.5, 0, 5.5], "to": [10.5, 1, 10.5], "faces": {k: {"texture": "#post"} for k in ("north", "south", "east", "west", "up", "down")}},
                                     {"from": [6, 12, 6], "to": [10, 16, 10], "faces": {k: {"texture": "#lamp"} for k in ("north", "south", "east", "west", "up", "down")}},
                                 ]})
bs("star_post", {"active=false": {"model": f"{NS}:block/star_post_off"}, "active=true": {"model": f"{NS}:block/star_post_on"}})
item_block("star_post", "star_post_off")
loot_self("star_post")
shaped("star_post", ["L", "I", "I"], {"L": "minecraft:light_blue_stained_glass", "I": "minecraft:iron_ingot"}, f"{NS}:star_post", 2)
L["block.chaossuper.star_post"] = "Star Post"

# ------------------------------------------------------------------ ring pickups
model("ring_pickup", {"textures": {"particle": f"{NS}:item/ring"}})
bs("ring_pickup", {"": {"model": f"{NS}:block/ring_pickup"}})
item_flat("ring_pickup", "item/ring_pickup")
loot_self("ring_pickup")
shapeless("ring_pickup", [f"{NS}:ring", "minecraft:glass_pane"], f"{NS}:ring_pickup")
L["block.chaossuper.ring_pickup"] = "Ring Pickup"

# ------------------------------------------------------------------ warp rings
model("warp_ring", {"parent": "minecraft:block/block", "textures": {"base": t("warp_ring_base"), "particle": t("warp_ring_base")},
                    "elements": [
                        {"from": [4, 0, 4], "to": [12, 1, 12], "faces": {k: {"texture": "#base"} for k in ("north", "south", "east", "west", "up")}
                         | {"down": {"texture": "#base", "cullface": "down"}}},
                        {"from": [5, 1, 5], "to": [11, 3, 11], "faces": {k: {"texture": "#base"} for k in ("north", "south", "east", "west", "up")}},
                    ]})
bs("warp_ring", {f"facing={f}": ({"model": f"{NS}:block/warp_ring", "y": y} if y else {"model": f"{NS}:block/warp_ring"})
                 for f, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))})
item_flat("warp_ring", "item/warp_ring")
loot_self("warp_ring")
shaped("warp_ring", ["GGG", "GEG", "GCG"], {"G": "minecraft:gold_ingot", "E": "minecraft:ender_eye", "C": f"{NS}:chaos_shard"}, f"{NS}:warp_ring")
item_flat("warp_linker")
shaped("warp_linker", ["  P", " G ", "G  "], {"P": "minecraft:ender_pearl", "G": "minecraft:gold_ingot"}, f"{NS}:warp_linker")
L.update({
    "block.chaossuper.warp_ring": "Warp Ring",
    "item.chaossuper.warp_linker": "Warp Linker",
    "tooltip.chaossuper.warp_linker": "Use on a Warp Ring, then on another, to link them. Sneak-use to unlink.",
    "tooltip.chaossuper.warp_linker.pending": "Linking from %s, %s, %s",
    "message.chaossuper.warp.first": "Ring marked. Now use the linker on another Warp Ring.",
    "message.chaossuper.warp.linked": "Warp Rings linked!",
    "message.chaossuper.warp.unlinked": "Warp Ring unlinked.",
    "message.chaossuper.warp.same": "That's the same ring.",
    "message.chaossuper.warp.gone": "The first ring isn't there any more.",
    "message.chaossuper.warp.no_cross": "Warp Rings can't be linked across dimensions on this server.",
})

# ------------------------------------------------------------------ snowboard
HIDE = {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0, 0, 0]}
item_model("snowboard", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/snowboard"},
                         # held, it's under your feet (drawn by the game), not in your hand
                         "display": {"fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
                                     "thirdperson_righthand": HIDE, "thirdperson_lefthand": HIDE,
                                     "firstperson_righthand": HIDE, "firstperson_lefthand": HIDE}})
shaped("snowboard", ["  S", "PPP", "S  "], {"P": "#minecraft:planks", "S": "minecraft:slime_ball"}, f"{NS}:snowboard")
L.update({"item.chaossuper.snowboard": "Snowboard", "entity.chaossuper.snowboard": "Snowboard"})

# ------------------------------------------------------------------ fake chaos emeralds
for c in COLORS:
    item_model(f"fake_{c}_chaos_emerald", {"parent": f"{NS}:item/{c}_chaos_emerald"})
    shapeless(f"fake_{c}_chaos_emerald", ["minecraft:emerald", f"minecraft:{DYES[c]}", "minecraft:redstone"], f"{NS}:fake_{c}_chaos_emerald")
    L[f"item.chaossuper.fake_{c}_chaos_emerald"] = f"Fake {c.capitalize()} Chaos Emerald"
L.update({
    "tooltip.chaossuper.fake_emerald": "A decoy. Eggman's handiwork, by the look of it.",
    "message.chaossuper.fake_emerald": "It's a FAKE! One of your Chaos Emeralds was a decoy!",
    "message.chaossuper.fake_scan": "Biodata scan: %s is carrying %s fake Chaos Emerald(s)!",
})

# ------------------------------------------------------------------ messages, effects
L.update({
    "message.chaossuper.one_up": "1-UP!",
    "message.chaossuper.one_up_used": "Your extra life saves you!",
    "message.chaossuper.star_post": "Checkpoint!",
    "effect.chaossuper.extra_life": "Extra Life",
})

# ------------------------------------------------------------------ advancements
adv("fake_emerald", f"{NS}:first_emerald", f"{NS}:fake_green_chaos_emerald", "It's a Fake!", "Try to transform with a Fake Chaos Emerald.",
    {"go": {"trigger": "minecraft:impossible"}}, hidden=True)
adv("warp_ring", f"{NS}:root", f"{NS}:warp_ring", "Ring Warp", "Link two Warp Rings.", {"go": {"trigger": "minecraft:impossible"}})
adv("snowboard", f"{NS}:root", f"{NS}:snowboard", "Gotta Board Fast", "Get a snowboard, then hold it to ride.",
    {"get": {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": f"{NS}:snowboard"}]}}})
adv("structure", f"{NS}:root", f"{NS}:shrine_bricks", "Zone Explorer", "Find any of ChaosSuper's zones.",
    {s: {"trigger": "minecraft:location", "conditions": {"player": [{"condition": "minecraft:entity_properties", "entity": "this",
                                                                      "predicate": {"location": {"structures": f"{NS}:{s}"}}}]}}
     for s in ("emerald_shrine", "green_hill_outpost", "snowy_lodge", "emerald_altar", "emerald_geode", "emerald_tower", "master_emerald_altar", "sky_sanctuary", "eggman_base", "giant_ring", "mirror_shrine", "badnik_scrapyard", "clockwork_ruin", "speed_track", "loop_arch", "coastal_ruins", "rail_course", "fan_tower", "spike_labyrinth", "sky_islands", "badnik_factory", "ring_cave")})
w(f"{D}/advancement/structure.json", {**json.load(open(f"{D}/advancement/structure.json")),
                                       "requirements": [list(("emerald_shrine", "green_hill_outpost", "snowy_lodge", "emerald_altar", "emerald_geode", "emerald_tower", "master_emerald_altar", "sky_sanctuary", "eggman_base", "giant_ring", "mirror_shrine", "badnik_scrapyard", "clockwork_ruin", "speed_track", "loop_arch", "coastal_ruins", "rail_course", "fan_tower", "spike_labyrinth", "sky_islands", "badnik_factory", "ring_cave"))]})

# ------------------------------------------------------------------ structures (the .nbt templates come from tools/gen_structures.py)
WG = f"{D}/worldgen"
STRUCTS = {
    # name: (biome tag values, spacing, separation, salt, terrain adaptation)
    "emerald_shrine": (["#minecraft:is_forest", "#minecraft:is_jungle", "#minecraft:is_taiga", "minecraft:plains", "minecraft:meadow",
                        "minecraft:sunflower_plains", "#minecraft:is_savanna"], 56, 24, 71823311, "beard_thin"),
    "green_hill_outpost": (["minecraft:plains", "minecraft:sunflower_plains", "minecraft:meadow", "minecraft:flower_forest",
                            "#minecraft:is_savanna", "minecraft:cherry_grove"], 44, 18, 51122987, "beard_thin"),
    "snowy_lodge": (["minecraft:snowy_slopes", "minecraft:snowy_plains", "minecraft:grove", "minecraft:snowy_taiga",
                     "minecraft:frozen_peaks", "minecraft:jagged_peaks", "minecraft:ice_spikes"], 40, 16, 99012377, "beard_thin"),
}
# emerald structures: (biomes, spacing, separation, salt, terrain, pool elements [(template, weight)], extra structure fields)
OVERWORLD_LAND = ["#minecraft:is_forest", "#minecraft:is_jungle", "#minecraft:is_taiga", "minecraft:plains", "minecraft:meadow",
                  "minecraft:sunflower_plains", "#minecraft:is_savanna", "minecraft:cherry_grove"]
MORE = {
    "emerald_altar": (OVERWORLD_LAND, 60, 26, 33441207, "beard_thin", [(f"emerald_altar_{c}", 1) for c in COLORS], {}),
    "emerald_geode": (["#minecraft:is_overworld"], 34, 14, 88012741, "none", [("emerald_geode", 1)],
                      {"step": "underground_structures", "start_height": {"type": "minecraft:uniform", "min_inclusive": {"absolute": -48},
                                                                          "max_inclusive": {"absolute": 4}}}),
    "emerald_tower": (["#minecraft:is_savanna", "#minecraft:is_badlands", "minecraft:desert", "minecraft:plains", "minecraft:windswept_hills",
                       "minecraft:stony_shore"], 48, 20, 12093377, "beard_thin", [("emerald_tower_fake", 2), ("emerald_tower_real", 1)], {}),
    "master_emerald_altar": (["#minecraft:is_jungle", "minecraft:windswept_hills", "minecraft:windswept_forest", "minecraft:meadow",
                              "minecraft:stony_peaks", "minecraft:cherry_grove"], 120, 60, 70700777, "beard_box",
                             [("master_emerald_altar", 1)], {}),
    "sky_sanctuary": (["#minecraft:is_overworld"], 96, 40, 40404040, "none", [(f"sky_sanctuary_{c}", 1) for c in COLORS],
                      {"start_height": {"absolute": 215}}),
    "eggman_base": (["minecraft:plains", "#minecraft:is_savanna", "#minecraft:is_badlands", "minecraft:desert", "minecraft:windswept_hills"],
                    52, 22, 66600666, "beard_thin", [("eggman_base", 1)], {}),
    "giant_ring": (["minecraft:plains", "minecraft:meadow", "minecraft:flower_forest", "minecraft:cherry_grove", "minecraft:sunflower_plains",
                    "#minecraft:is_savanna"], 44, 18, 77177177, "beard_thin", [("giant_ring", 1)], {}),
    "mirror_shrine": (["minecraft:desert", "#minecraft:is_badlands", "minecraft:snowy_plains", "minecraft:ice_spikes", "minecraft:dark_forest",
                       "minecraft:windswept_savanna"], 72, 30, 19191919, "beard_thin", [("mirror_shrine", 1)], {}),
    "badnik_scrapyard": (["minecraft:plains", "#minecraft:is_savanna", "minecraft:desert", "#minecraft:is_badlands", "minecraft:swamp"],
                         40, 16, 31337313, "beard_thin", [("badnik_scrapyard", 1)], {}),
    "clockwork_ruin": (["#minecraft:is_forest", "#minecraft:is_taiga", "minecraft:meadow", "minecraft:plains", "minecraft:old_growth_birch_forest"],
                       50, 20, 12121212, "beard_thin", [("clockwork_ruin", 1)], {}),
    "speed_track": (["minecraft:plains", "minecraft:sunflower_plains", "minecraft:meadow", "#minecraft:is_savanna", "minecraft:desert"],
                    46, 18, 45454545, "beard_thin", [("speed_track", 1)], {}),
    "loop_arch": (["minecraft:plains", "minecraft:sunflower_plains", "minecraft:meadow", "minecraft:flower_forest", "minecraft:cherry_grove"],
                  42, 16, 63636363, "beard_thin", [("loop_arch", 1)], {}),
    "rail_course": (["minecraft:plains", "minecraft:sunflower_plains", "#minecraft:is_savanna", "#minecraft:is_badlands", "minecraft:desert"],
                    52, 20, 81818181, "beard_thin", [("rail_course", 1)], {}),
    "fan_tower": (["minecraft:plains", "minecraft:meadow", "#minecraft:is_forest", "minecraft:windswept_hills", "minecraft:cherry_grove"],
                  56, 22, 52525252, "beard_thin", [("fan_tower", 1)], {}),
    "spike_labyrinth": (["#minecraft:is_forest", "#minecraft:is_taiga", "#minecraft:is_jungle", "minecraft:plains", "minecraft:swamp"],
                        48, 20, 37373737, "beard_thin", [("spike_labyrinth", 1)], {}),
    "sky_islands": (["minecraft:plains", "minecraft:meadow", "minecraft:windswept_hills", "minecraft:cherry_grove", "minecraft:sunflower_plains"],
                    60, 24, 90909090, "beard_thin", [("sky_islands", 1)], {}),
    "badnik_factory": (["minecraft:plains", "#minecraft:is_savanna", "minecraft:desert", "#minecraft:is_badlands", "minecraft:windswept_gravelly_hills"],
                       64, 26, 66606660, "beard_thin", [("badnik_factory", 1)], {}),
    "ring_cave": (["#minecraft:is_forest", "#minecraft:is_taiga", "minecraft:plains", "minecraft:meadow", "#minecraft:is_hill"],
                  44, 18, 41414141, "beard_thin", [("ring_cave", 1)], {}),
    "coastal_ruins": (["minecraft:beach", "minecraft:snowy_beach", "minecraft:stony_shore"], 36, 14, 27272727, "beard_thin",
                      [("coastal_ruins", 1)], {}),
}
for name, (biomes, spacing, sep, salt, terrain) in STRUCTS.items():
    MORE[name] = (biomes, spacing, sep, salt, terrain, [(name, 1)], {})
for name, (biomes, spacing, sep, salt, terrain, elements, extra) in MORE.items():
    w(f"{D}/tags/worldgen/biome/has_structure/{name}.json", {"replace": False, "values": biomes})
    st = {
        "type": "minecraft:jigsaw", "biomes": f"#{NS}:has_structure/{name}", "step": "surface_structures",
        "terrain_adaptation": terrain, "spawn_overrides": {},
        "start_pool": f"{NS}:{name}/start", "size": 1, "start_height": {"absolute": 0},
        "project_start_to_heightmap": "WORLD_SURFACE_WG", "max_distance_from_center": 80, "use_expansion_hack": False}
    if "start_height" in extra:
        st.pop("project_start_to_heightmap")
    st.update(extra)
    w(f"{WG}/structure/{name}.json", st)
    w(f"{WG}/template_pool/{name}/start.json", {"fallback": "minecraft:empty", "elements": [
        {"weight": wt, "element": {"element_type": "minecraft:single_pool_element", "location": f"{NS}:{tpl}",
                                   "projection": "rigid", "processors": "minecraft:empty"}} for tpl, wt in elements]})
    w(f"{WG}/structure_set/{name}.json", {"structures": [{"structure": f"{NS}:{name}", "weight": 1}],
                                          "placement": {"type": "minecraft:random_spread", "spacing": spacing, "separation": sep, "salt": salt}})
w(f"{D}/tags/worldgen/structure/zones.json", {"replace": False, "values": [f"{NS}:{n}" for n in MORE]})
L.update({
    "zone.chaossuper.emerald_altar": "Hidden Palace Altar",
    "zone.chaossuper.emerald_geode": "Chaos Crystal Geode",
    "zone.chaossuper.emerald_tower": "Ruined Emerald Tower",
    "zone.chaossuper.master_emerald_altar": "Angel Island Altar",
    "zone.chaossuper.sky_sanctuary": "Sky Sanctuary",
    "zone.chaossuper.eggman_base": "Eggman Badnik Base",
    "zone.chaossuper.giant_ring": "Giant Ring",
    "zone.chaossuper.mirror_shrine": "Mirror Shrine",
    "zone.chaossuper.badnik_scrapyard": "Badnik Scrapyard",
    "zone.chaossuper.clockwork_ruin": "Clockwork Ruin",
    "zone.chaossuper.speed_track": "Speed Track",
    "zone.chaossuper.loop_arch": "Loop Arch",
    "zone.chaossuper.coastal_ruins": "Coastal Ruins",
    "zone.chaossuper.sky_islands": "Sky Islands",
    "zone.chaossuper.badnik_factory": "Badnik Factory",
    "zone.chaossuper.ring_cave": "Ring Cave",
    "zone.chaossuper.rail_course": "Rail Course",
    "zone.chaossuper.fan_tower": "Fan Tower",
    "zone.chaossuper.spike_labyrinth": "Spike Labyrinth",
})

# chest loot
def entry(item, weight, lo=1, hi=1):
    e = {"type": "minecraft:item", "name": item, "weight": weight}
    if hi > 1:
        e["functions"] = [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": lo, "max": hi}}]
    return e


w(f"{D}/loot_table/chests/emerald_shrine.json", {"type": "minecraft:chest", "pools": [
    # the prize: maybe a real Chaos Emerald... or one of Eggman's fakes
    {"rolls": 1, "entries": [entry(f"{NS}:{c}_chaos_emerald", 2) for c in COLORS] + [entry(f"{NS}:fake_{c}_chaos_emerald", 3) for c in COLORS]
     + [{"type": "minecraft:empty", "weight": 20}]},
    {"rolls": {"type": "minecraft:uniform", "min": 3, "max": 6}, "entries": [
        entry(f"{NS}:chaos_shard", 6, 1, 4), entry(f"{NS}:ring", 10, 5, 20), entry("minecraft:gold_ingot", 6, 1, 5),
        entry("minecraft:emerald", 5, 1, 4), entry(f"{NS}:personality_quiz", 1), entry(f"{NS}:warp_linker", 1),
        entry(f"{NS}:emerald_radar", 2)]}]})
for _n, _extra in (("sky_islands", [entry(f"{NS}:rail_post", 3, 2, 6), entry(f"{NS}:updraft_fan", 2), entry(f"{NS}:prison_capsule", 1)]
                    + [entry(f"{NS}:wisp_{c}_chaos_emerald", 1) for c in COLORS]),
                   ("badnik_factory", [entry(f"{NS}:badnik_kit", 5, 1, 3), entry(f"{NS}:animal_capsule", 3, 1, 2), entry(f"{NS}:base_alarm", 2),
                                       entry(f"{NS}:emerald_vault", 1), entry("minecraft:iron_ingot", 8, 3, 9), entry("minecraft:redstone", 6, 4, 12),
                                       entry(f"{NS}:warp_topaz", 1)]
                                      + [entry(f"{NS}:cyber_{c}_chaos_emerald", 1) for c in COLORS]),
                   ("ring_cave", [entry(f"{NS}:ring", 20, 20, 64), entry(f"{NS}:ring_monitor", 3), entry(f"{NS}:time_stone_shard", 0)
                                  if False else entry(f"{NS}:chaos_shard", 4, 2, 5), entry(f"{NS}:heart_crystal", 2)] + [entry(f"{NS}:shard_{c}_chaos_emerald", 1) for c in COLORS]),
                   ("loop_arch", []), ("rail_course", [entry(f"{NS}:world_{c}_chaos_emerald", 1) for c in COLORS] + [entry(f"{NS}:rail_post", 4, 4, 12), entry(f"{NS}:rail_wrench", 2), entry(f"{NS}:dash_ring", 2)]),
                   ("fan_tower", [entry(f"{NS}:updraft_fan", 3), entry(f"{NS}:rainbow_ring", 2)] + [entry(f"{NS}:crystal_{c}_chaos_emerald", 1) for c in COLORS]),
                   ("spike_labyrinth", [entry(f"{NS}:spikes", 3, 2, 8), entry(f"{NS}:shield_monitor", 2), entry(f"{NS}:invincibility_monitor", 1)]), ("speed_track", [entry(f"{NS}:dash_ring", 3, 1, 2), entry(f"{NS}:rainbow_ring", 2), entry(f"{NS}:speed_monitor", 2)]),
                   ("coastal_ruins", [entry("minecraft:prismarine_shard", 6, 2, 6), entry("minecraft:nautilus_shell", 1),
                                      entry(f"{NS}:bubble_shield_monitor", 2), entry("minecraft:heart_of_the_sea", 1)])):
    w(f"{D}/loot_table/chests/{_n}.json", {"type": "minecraft:chest", "pools": [
        {"rolls": 1, "entries": [entry(f"{NS}:{c}_chaos_emerald", 1) for c in COLORS] + [{"type": "minecraft:empty", "weight": 18}]},
        {"rolls": {"type": "minecraft:uniform", "min": 3, "max": 6}, "entries": [
            entry(f"{NS}:ring", 10, 5, 30), entry(f"{NS}:chaos_shard", 5, 1, 3), entry("minecraft:gold_ingot", 5, 1, 4)] + _extra}]})
w(f"{D}/loot_table/chests/mirror_shrine.json", {"type": "minecraft:chest", "pools": [
    {"rolls": 1, "entries": [entry(f"{NS}:inverted_{c}_chaos_emerald", 1) for c in COLORS] + [entry(f"{NS}:void_{c}_chaos_emerald", 1) for c in COLORS]
     + [{"type": "minecraft:empty", "weight": 10}]},
    {"rolls": {"type": "minecraft:uniform", "min": 3, "max": 6}, "entries": [
        entry("minecraft:amethyst_shard", 8, 2, 8), entry("minecraft:popped_chorus_fruit", 5, 1, 4), entry(f"{NS}:chaos_shard", 6, 1, 4),
        entry(f"{NS}:ring", 8, 5, 25), entry("minecraft:echo_shard", 1), entry("minecraft:tinted_glass", 3, 1, 4)]}]})
w(f"{D}/loot_table/chests/badnik_scrapyard.json", {"type": "minecraft:chest", "pools": [
    {"rolls": {"type": "minecraft:uniform", "min": 4, "max": 8}, "entries": [
        entry("minecraft:iron_ingot", 10, 2, 8), entry("minecraft:redstone", 8, 2, 10), entry("minecraft:copper_ingot", 8, 2, 8),
        entry("minecraft:comparator", 3), entry(f"{NS}:badnik_kit", 2), entry(f"{NS}:animal_capsule", 2), entry(f"{NS}:ring", 5, 3, 12),
        entry("minecraft:iron_bars", 4, 2, 6)]}]})
w(f"{D}/loot_table/chests/clockwork_ruin.json", {"type": "minecraft:chest", "pools": [
    {"rolls": 1, "entries": [entry(f"{NS}:{c}_time_stone", 1) for c in COLORS] + [{"type": "minecraft:empty", "weight": 12}]},
    {"rolls": {"type": "minecraft:uniform", "min": 3, "max": 6}, "entries": [
        entry("minecraft:clock", 4), entry("minecraft:gold_ingot", 6, 1, 4), entry("minecraft:copper_ingot", 8, 2, 8),
        entry(f"{NS}:ring", 8, 5, 20), entry(f"{NS}:chaos_shard", 4, 1, 3), entry("minecraft:compass", 2)]}]})
w(f"{D}/loot_table/chests/green_hill_outpost.json", {"type": "minecraft:chest", "pools": [
    {"rolls": {"type": "minecraft:uniform", "min": 3, "max": 6}, "entries": [
        entry(f"{NS}:ring", 12, 5, 30), entry(f"{NS}:speed_monitor", 3), entry(f"{NS}:shield_monitor", 3), entry(f"{NS}:invincibility_monitor", 1),
        entry(f"{NS}:life_monitor", 1), entry(f"{NS}:yellow_spring", 4, 1, 3), entry(f"{NS}:dash_panel", 4, 1, 3), entry(f"{NS}:chaos_shard", 3, 1, 2),
        entry(f"{NS}:star_post", 2), entry("minecraft:apple", 6, 1, 4), entry(f"{NS}:chili_dog", 6, 1, 3),
        entry(f"{NS}:emerald_radar", 1)]}]})
w(f"{D}/loot_table/chests/sky_sanctuary.json", {"type": "minecraft:chest", "pools": [
    {"rolls": 1, "entries": [entry(f"{NS}:{c}_sol_emerald", 2) for c in COLORS] + [entry(f"{NS}:{c}_chaos_emerald", 1) for c in COLORS]},
    {"rolls": {"type": "minecraft:uniform", "min": 4, "max": 7}, "entries": [
        entry(f"{NS}:ring", 10, 20, 60), entry(f"{NS}:chaos_shard", 8, 3, 8), entry("minecraft:gold_block", 4, 1, 3),
        entry(f"{NS}:air_shoes", 2), entry(f"{NS}:inhibitor_ring", 2), entry(f"{NS}:warp_ring", 3, 1, 2), entry(f"{NS}:zone_compass", 2),
        entry("minecraft:enchanted_golden_apple", 1)]}]})
w(f"{D}/loot_table/chests/eggman_base.json", {"type": "minecraft:chest", "pools": [
    {"rolls": {"type": "minecraft:uniform", "min": 4, "max": 7}, "entries": [
        entry(f"{NS}:fake_{c}_chaos_emerald", 1) for c in COLORS] + [
        entry(f"{NS}:dummy_ring_bomb", 8, 2, 6), entry("minecraft:iron_ingot", 8, 2, 8), entry("minecraft:redstone", 8, 4, 12),
        entry(f"{NS}:chaos_shard", 4, 1, 3), entry(f"{NS}:warp_linker", 2), entry(f"{NS}:motobug_spawn_egg", 1),
        entry(f"{NS}:ring", 6, 5, 20)]}]})
w(f"{D}/loot_table/chests/giant_ring.json", {"type": "minecraft:chest", "pools": [
    # the Special Stage: one time in four, a Chaos Emerald
    {"rolls": 1, "entries": [entry(f"{NS}:{c}_chaos_emerald", 1) for c in COLORS] + [{"type": "minecraft:empty", "weight": 21}]},
    {"rolls": {"type": "minecraft:uniform", "min": 3, "max": 5}, "entries": [
        entry(f"{NS}:ring", 12, 15, 45), entry(f"{NS}:ring_monitor", 3), entry(f"{NS}:star_post", 2), entry(f"{NS}:chili_dog", 4, 1, 3)]}]})
w(f"{D}/loot_table/chests/emerald_geode.json", {"type": "minecraft:chest", "pools": [
    {"rolls": 1, "entries": [entry(f"{NS}:{c}_chaos_emerald", 1) for c in COLORS] + [{"type": "minecraft:empty", "weight": 40}]},
    {"rolls": {"type": "minecraft:uniform", "min": 2, "max": 5}, "entries": [
        entry(f"{NS}:chaos_shard", 10, 2, 6), entry(f"{NS}:chaos_crystal_block", 4, 1, 3), entry("minecraft:amethyst_shard", 6, 2, 8),
        entry(f"{NS}:ring", 6, 5, 15), entry(f"{NS}:emerald_radar", 1)]}]})
w(f"{D}/loot_table/chests/snowy_lodge.json", {"type": "minecraft:chest", "pools": [
    {"rolls": 1, "entries": [entry(f"{NS}:snowboard", 1)]},
    {"rolls": {"type": "minecraft:uniform", "min": 2, "max": 5}, "entries": [
        entry(f"{NS}:ring", 10, 5, 20), entry("minecraft:snowball", 6, 4, 16), entry("minecraft:leather_boots", 2),
        entry("minecraft:cooked_salmon", 6, 1, 4), entry(f"{NS}:chaos_shard", 3, 1, 2), entry(f"{NS}:warp_linker", 1)]}]})

# ------------------------------------------------------------------ immersion pack 2: radar, chili dogs, Badniks, Spin Dash, form skins
item_flat("emerald_radar")
shaped("emerald_radar", [" R ", "ICI", " I "], {"R": "minecraft:redstone", "I": "minecraft:iron_ingot", "C": f"{NS}:chaos_shard"}, f"{NS}:emerald_radar")
item_flat("chili_dog")
shapeless("chili_dog", ["minecraft:bread", "minecraft:cooked_porkchop", "minecraft:beetroot"], f"{NS}:chili_dog", 2)
item_model("motobug_spawn_egg", {"parent": "minecraft:item/template_spawn_egg"})
w(f"{D}/loot_table/entities/motobug.json", {"type": "minecraft:entity", "pools": [
    {"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{NS}:ring", "functions": [
        {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 3}},
        {"function": "minecraft:enchanted_count_increase", "enchantment": "minecraft:looting", "count": {"type": "minecraft:uniform", "min": 0, "max": 1}}]}]},
    {"rolls": 1, "entries": [{"type": "minecraft:item", "name": "minecraft:iron_nugget", "functions": [
        {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 0, "max": 2}}]}]}]})
adv("badnik", f"{NS}:root", f"{NS}:motobug_spawn_egg", "Badnik Buster", "Wreck a Motobug and free the animal inside.",
    {"kill": {"trigger": "minecraft:player_killed_entity", "conditions": {"entity": [{"condition": "minecraft:entity_properties", "entity": "this",
                                                                                       "predicate": {"type": f"{NS}:motobug"}}]}}})
adv("spin_dash", f"{NS}:root", "minecraft:feather", "Rev It Up", "Rev a Spin Dash three times and let it rip.", {"go": {"trigger": "minecraft:impossible"}})
adv("emerald_radar", f"{NS}:root", f"{NS}:emerald_radar", "Treasure Hunter", "Get the Emerald Radar's signal into the red.",
    {"go": {"trigger": "minecraft:impossible"}})
L.update({
    "item.chaossuper.emerald_radar": "Emerald Radar",
    "item.chaossuper.chili_dog": "Chili Dog",
    "item.chaossuper.motobug_spawn_egg": "Motobug Spawn Egg",
    "entity.chaossuper.motobug": "Motobug",
    "radar.chaossuper.none": "No signal",
    "radar.chaossuper.emerald": "Chaos Emerald",
    "radar.chaossuper.ore": "Chaos ore",
    "message.chaossuper.skin.set": "Custom skin set for %s",
    "message.chaossuper.skin.cleared": "Custom skin removed for %s",
    "message.chaossuper.skin.bad": "That isn't a 64x64 skin PNG.",
    "message.chaossuper.skin.big": "That skin file is too big (the limit is %s KB).",
    "message.chaossuper.skin.disabled": "Custom form skins are turned off on this server.",
})

# effect particles
for name, tex in (("wind", ["wind"]), ("spray", [f"spray_{i}" for i in range(4)]), ("mist", ["mist_0", "mist_1"]), ("shockwave", ["shockwave"])):
    w(f"{A}/particles/{name}.json", {"textures": [f"{NS}:{t}" for t in tex]})

# ------------------------------------------------------------------ Sonic gear, Chaos Shard gear, QoL
for n in ("chaos_shard_sword", "chaos_shard_pickaxe", "chaos_shard_axe", "chaos_shard_shovel", "chaos_shard_hoe", "piko_piko_hammer", "shovel_claws"):
    item_model(n, {"parent": "minecraft:item/handheld", "textures": {"layer0": f"{NS}:item/{n}"}})
for n in ("chaos_shard_helmet", "chaos_shard_chestplate", "chaos_shard_leggings", "chaos_shard_boots", "air_shoes", "inhibitor_ring",
          "dummy_ring_bomb", "emerald_pouch", "chaossuper_guide"):
    item_flat(n)
S = f"{NS}:chaos_shard"
shaped("chaos_shard_sword", ["S", "S", "I"], {"S": S, "I": "minecraft:stick"}, f"{NS}:chaos_shard_sword")
shaped("chaos_shard_pickaxe", ["SSS", " I ", " I "], {"S": S, "I": "minecraft:stick"}, f"{NS}:chaos_shard_pickaxe")
shaped("chaos_shard_axe", ["SS", "SI", " I"], {"S": S, "I": "minecraft:stick"}, f"{NS}:chaos_shard_axe")
shaped("chaos_shard_shovel", ["S", "I", "I"], {"S": S, "I": "minecraft:stick"}, f"{NS}:chaos_shard_shovel")
shaped("chaos_shard_hoe", ["SS", " I", " I"], {"S": S, "I": "minecraft:stick"}, f"{NS}:chaos_shard_hoe")
shaped("chaos_shard_helmet", ["SSS", "S S"], {"S": S}, f"{NS}:chaos_shard_helmet")
shaped("chaos_shard_chestplate", ["S S", "SSS", "SSS"], {"S": S}, f"{NS}:chaos_shard_chestplate")
shaped("chaos_shard_leggings", ["SSS", "S S", "S S"], {"S": S}, f"{NS}:chaos_shard_leggings")
shaped("chaos_shard_boots", ["S S", "S S"], {"S": S}, f"{NS}:chaos_shard_boots")
shaped("piko_piko_hammer", ["RBR", "RBR", " I "], {"R": "minecraft:red_wool", "B": "minecraft:iron_block", "I": "minecraft:stick"},
       f"{NS}:piko_piko_hammer")
shaped("shovel_claws", ["I I", "WSW", " W "], {"I": "minecraft:iron_ingot", "W": "minecraft:white_wool", "S": S}, f"{NS}:shovel_claws")
shaped("air_shoes", ["R R", "WSW", "B B"], {"R": "minecraft:red_dye", "W": "minecraft:white_wool", "S": S, "B": "minecraft:blaze_powder"},
       f"{NS}:air_shoes")
shaped("inhibitor_ring", [" G ", "GSG", " G "], {"G": "minecraft:gold_ingot", "S": S}, f"{NS}:inhibitor_ring")
shapeless("dummy_ring_bomb", [f"{NS}:ring", "minecraft:gunpowder", "minecraft:gold_nugget"], f"{NS}:dummy_ring_bomb", 2)
shaped("emerald_pouch", [" S ", "L L", " L "], {"S": "minecraft:string", "L": "minecraft:leather"}, f"{NS}:emerald_pouch")
shapeless("chaossuper_guide", ["minecraft:book", f"{NS}:ring"], f"{NS}:chaossuper_guide")
for tag, items in {"swords": ["chaos_shard_sword"], "pickaxes": ["chaos_shard_pickaxe"], "axes": ["chaos_shard_axe"],
                   "shovels": ["chaos_shard_shovel"], "hoes": ["chaos_shard_hoe"], "head_armor": ["chaos_shard_helmet"],
                   "chest_armor": ["chaos_shard_chestplate"], "leg_armor": ["chaos_shard_leggings"],
                   "foot_armor": ["chaos_shard_boots", "air_shoes"],
                   "enchantable/durability": ["piko_piko_hammer", "shovel_claws"], "enchantable/mining": ["shovel_claws"],
                   "enchantable/weapon": ["piko_piko_hammer"]}.items():
    w(f"{D.replace('/chaossuper', '/minecraft')}/tags/item/{tag}.json", {"replace": False, "values": [f"{NS}:{i}" for i in items]})
w(f"{D}/tags/block/mineable/claws.json", {"replace": False, "values": ["#minecraft:mineable/pickaxe", "#minecraft:mineable/shovel"]})
L.update({
    "item.chaossuper.piko_piko_hammer": "Piko Piko Hammer",
    "item.chaossuper.shovel_claws": "Shovel Claws",
    "item.chaossuper.air_shoes": "Air Shoes",
    "item.chaossuper.inhibitor_ring": "Inhibitor Ring",
    "item.chaossuper.dummy_ring_bomb": "Dummy Ring Bomb",
    "entity.chaossuper.dummy_ring_bomb": "Dummy Ring Bomb",
    "item.chaossuper.chaos_shard_sword": "Chaos Shard Sword",
    "item.chaossuper.chaos_shard_pickaxe": "Chaos Shard Pickaxe",
    "item.chaossuper.chaos_shard_axe": "Chaos Shard Axe",
    "item.chaossuper.chaos_shard_shovel": "Chaos Shard Shovel",
    "item.chaossuper.chaos_shard_hoe": "Chaos Shard Hoe",
    "item.chaossuper.chaos_shard_helmet": "Chaos Shard Helmet",
    "item.chaossuper.chaos_shard_chestplate": "Chaos Shard Chestplate",
    "item.chaossuper.chaos_shard_leggings": "Chaos Shard Leggings",
    "item.chaossuper.chaos_shard_boots": "Chaos Shard Boots",
    "item.chaossuper.emerald_pouch": "Emerald Pouch",
    "item.chaossuper.chaossuper_guide": "ChaosSuper Field Guide",
    "tooltip.chaossuper.piko_piko_hammer": "Hold use, then let go: ground slam. Sneak as you let go: Hammer Jump.",
    "tooltip.chaossuper.shovel_claws": "Digs stone and dirt alike. Walk into a wall to climb; hold jump in the air to glide.",
    "tooltip.chaossuper.air_shoes": "Fast feet. Jump in mid-air to air-dash; hold jump to hover. No fall damage.",
    "tooltip.chaossuper.inhibitor_ring": "Use: Chaos Spear (%s rings; free and twice as strong while Super).",
    "tooltip.chaossuper.dummy_ring_bomb": "Looks just like a ring. Throw it.",
    "tooltip.chaossuper.chaos_armor": "Full set: Super burns rings half as fast, rings don't scatter when you're hit, a little speed. Mends while you're Super.",
    "tooltip.chaossuper.emerald_pouch": "%s / %s gems. Use: open it. Sneak-use: sweep your gems in. Gems inside still count.",
    "gui.chaossuper.pouch.inside": "Inside: %s / %s",
    "gui.chaossuper.pouch.chaos": "Chaos",
    "gui.chaossuper.pouch.dark": "Dark Chaos",
    "gui.chaossuper.pouch.inverted": "Inverted",
    "gui.chaossuper.pouch.cyber": "Cyber",
    "gui.chaossuper.pouch.shard": "Chaos Shards",
    "gui.chaossuper.pouch.paradox": "Paradox Prisms",
    "gui.chaossuper.pouch.void": "Void",
    "gui.chaossuper.pouch.world": "World Rings",
    "gui.chaossuper.pouch.wisp": "Wisp Cores",
    "gui.chaossuper.pouch.crystal": "Chaos Crystals",
    "gui.chaossuper.pouch.sol": "Sol",
    "gui.chaossuper.pouch.time": "Time Stones",
    "gui.chaossuper.pouch.other": "Fractured, Master, Ruby",
    "message.chaossuper.pouch": "Pouched %s gem(s) (%s inside)",
    "tooltip.chaossuper.snowboard": "Hold it to ride. Steer by looking; forward pushes off, back or sneak brakes. Fastest on snow and ice.",
    "message.chaossuper.master_charge": "The Master Emerald's power flows into you! (%s s after you step off)",
    "message.chaossuper.chaos_spear.rings": "A Chaos Spear needs %s rings",
})
adv("piko_hammer", f"{NS}:root", f"{NS}:piko_piko_hammer", "Hammer Time", "Get Amy's Piko Piko Hammer.",
    {"get": {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": f"{NS}:piko_piko_hammer"}]}}})
adv("chaos_armor", f"{NS}:root", f"{NS}:chaos_shard_chestplate", "Crystal Clear", "Wear a full set of Chaos Shard armor.",
    {"wear": {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": f"{NS}:{p}"} for p in
                                                                                     ("chaos_shard_helmet", "chaos_shard_chestplate",
                                                                                      "chaos_shard_leggings", "chaos_shard_boots")]}}})

# ------------------------------------------------------------------ the Zone Compass (the vanilla compass needle frames)
for i in range(32):
    w(f"{A}/models/item/zone_compass_{i:02d}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"minecraft:item/compass_{i:02d}"}})
overrides = []
for k in range(33):
    overrides.append({"predicate": {"angle": max(0.0, (2 * k - 1) / 64)}, "model": f"{NS}:item/zone_compass_{(16 + k) % 32:02d}"})
item_model("zone_compass", {"parent": "minecraft:item/generated", "textures": {"layer0": "minecraft:item/compass_16"}, "overrides": overrides})
shaped("zone_compass", [" S ", "MCM", " S "], {"S": f"{NS}:chaos_shard", "M": "minecraft:map", "C": "minecraft:compass"}, f"{NS}:zone_compass")
L.update({
    "item.chaossuper.zone_compass": "Zone Compass",
    "tooltip.chaossuper.zone_compass": "Use: point to the nearest unlooted zone. Sneak-use: choose which kind.",
    "tooltip.chaossuper.zone_compass.mode": "Looking for: %s",
    "tooltip.chaossuper.zone_compass.target": "Heading to: %s",
    "zone.chaossuper.any": "any zone",
    "zone.chaossuper.emerald_shrine": "Emerald Shrine",
    "zone.chaossuper.green_hill_outpost": "Green Hill Outpost",
    "zone.chaossuper.snowy_lodge": "Snowy Lodge",
    "message.chaossuper.zone.mode": "Zone Compass: looking for %s",
    "message.chaossuper.zone.found": "%s: %s blocks %s",
    "message.chaossuper.zone.none": "No unlooted zone found nearby",
    "message.chaossuper.zone.cleared": "Zone cleared! Use the Zone Compass again to find the next one",
    "direction.chaossuper.n": "north", "direction.chaossuper.ne": "northeast", "direction.chaossuper.e": "east",
    "direction.chaossuper.se": "southeast", "direction.chaossuper.s": "south", "direction.chaossuper.sw": "southwest",
    "direction.chaossuper.w": "west", "direction.chaossuper.nw": "northwest",
})
# ------------------------------------------------------------------ the movies
for n in ("ring_bag", "sonic_quill", "donut"):
    item_flat(n)
item_model("eggman_drone_spawn_egg", {"parent": "minecraft:item/template_spawn_egg"})
shaped("ring_bag", [" S ", "LRL", " L "], {"S": "minecraft:string", "L": "minecraft:leather", "R": f"{NS}:ring"}, f"{NS}:ring_bag")
shapeless("donut", ["minecraft:wheat", "minecraft:sugar", "minecraft:egg"], f"{NS}:donut", 3)
w(f"{D}/loot_table/entities/eggman_drone.json", {"type": "minecraft:entity", "pools": [
    {"rolls": 1, "entries": [entry(f"{NS}:ring", 1, 1, 4)]},
    {"rolls": 1, "entries": [entry("minecraft:redstone", 2, 1, 2), entry("minecraft:iron_nugget", 2, 1, 3), {"type": "minecraft:empty", "weight": 2}]},
    # Robotnik got his hands on one of Sonic's quills...
    {"rolls": 1, "conditions": [{"condition": "minecraft:killed_by_player"},
                                {"condition": "minecraft:random_chance_with_enchanted_bonus", "enchantment": "minecraft:looting",
                                 "unenchanted_chance": 0.05, "enchanted_chance": {"type": "minecraft:linear", "base": 0.07, "per_level_above_first": 0.02}}],
     "entries": [entry(f"{NS}:sonic_quill", 1)]}]})
for z, e in (("eggman_base", [entry(f"{NS}:sonic_quill", 2), entry(f"{NS}:eggman_drone_spawn_egg", 1)]),
             ("green_hill_outpost", [entry(f"{NS}:donut", 6, 1, 4), entry(f"{NS}:ring_bag", 1)]),
             ("sky_sanctuary", [entry(f"{NS}:ring_bag", 3), entry(f"{NS}:sonic_quill", 2)])):
    path = f"{D}/loot_table/chests/{z}.json"
    tbl = json.load(open(path))
    tbl["pools"][-1]["entries"] += e
    w(path, tbl)
adv("ring_portal", f"{NS}:root", f"{NS}:ring_bag", "Tossing Rings", "Throw a ring from the Ring Bag and step through the portal.",
    {"go": {"trigger": "minecraft:impossible"}})
adv("sonic_quill", f"{NS}:root", f"{NS}:sonic_quill", "Blue Lightning", "Let loose the power in one of Sonic's quills.",
    {"go": {"trigger": "minecraft:impossible"}}, frame="goal")
adv("drone", f"{NS}:badnik", f"{NS}:eggman_drone_spawn_egg", "Drone Down", "Bring down one of Robotnik's drones.",
    {"kill": {"trigger": "minecraft:player_killed_entity", "conditions": {"entity": [{"condition": "minecraft:entity_properties", "entity": "this",
                                                                                       "predicate": {"type": f"{NS}:eggman_drone"}}]}}})
# the Chrome Comet (robot boss)
item_flat("eggman_remote")
item_model("chrome_comet_spawn_egg", {"parent": "minecraft:item/template_spawn_egg"})
shaped("eggman_remote", ["IRI", "ISI", "IGI"], {"I": "minecraft:iron_ingot", "R": "minecraft:redstone_block",
                                               "S": f"{NS}:chaos_shard", "G": "minecraft:gold_ingot"}, f"{NS}:eggman_remote")
w(f"{D}/loot_table/entities/chrome_comet.json", {"type": "minecraft:entity", "pools": [
    {"rolls": 1, "entries": [entry(f"{NS}:ring", 1, 20, 40)]},
    {"rolls": 1, "entries": [entry(f"{NS}:chaos_shard", 1, 4, 8)]},
    {"rolls": 1, "conditions": [{"condition": "minecraft:killed_by_player"}],
     "entries": [entry(f"{NS}:{c}_chaos_emerald", 1) for c in COLORS] + [{"type": "minecraft:empty", "weight": 7}]},
    {"rolls": 1, "entries": [entry(f"{NS}:sonic_quill", 1), {"type": "minecraft:empty", "weight": 3}]}]})
adv("chrome_comet", f"{NS}:badnik", f"{NS}:chrome_comet_spawn_egg", "Scrap Metal", "Defeat the Chrome Comet.",
    {"go": {"trigger": "minecraft:impossible"}}, frame="challenge")
# Comet robots: the workshop, cores and remotes
model("robot_workshop", {"parent": "minecraft:block/cube_bottom_top", "textures": {
    "top": t("robot_workshop_top"), "side": t("robot_workshop_side"), "bottom": t("robot_workshop_bottom")}})
bs("robot_workshop", {"": {"model": f"{NS}:block/robot_workshop"}})
item_block("robot_workshop")
loot_self("robot_workshop")
shaped("robot_workshop", ["IRI", "ICI", "BSB"], {"I": "minecraft:iron_ingot", "R": "minecraft:redstone", "C": "minecraft:crafting_table",
                                                "B": "minecraft:iron_block", "S": f"{NS}:chaos_shard"}, f"{NS}:robot_workshop")
for n in ("bot_core", "bot_remote"):
    item_flat(n)
shaped("bot_remote", [" R ", "ICI", "IGI"], {"R": "minecraft:redstone_torch", "I": "minecraft:iron_ingot", "C": "minecraft:comparator",
                                           "G": "minecraft:gold_ingot"}, f"{NS}:bot_remote")
adv("workshop", f"{NS}:root", f"{NS}:robot_workshop", "Some Assembly Required", "Build a Bot Core at a Robot Workshop.",
    {"go": {"trigger": "minecraft:impossible"}})
adv("comet_bot", f"{NS}:workshop", f"{NS}:bot_core", "It's Alive!", "Deploy a Comet Bot of your own design.",
    {"go": {"trigger": "minecraft:impossible"}}, frame="goal")
L.update({
    "block.chaossuper.robot_workshop": "Robot Workshop",
    "item.chaossuper.bot_core": "Bot Core",
    "item.chaossuper.bot_remote": "Bot Remote",
    "entity.chaossuper.comet_bot": "Comet Bot",
    "tooltip.chaossuper.bot_core": "Use on the ground to deploy. Sneak-right-click your bot with an empty hand to pack it up. Edit it at a Robot Workshop.",
    "tooltip.chaossuper.bot_core.skin": "Wearing the skin of %s",
    "tooltip.chaossuper.bot_core.health": "Damaged: %s%% health",
    "tooltip.chaossuper.bot_remote.1": "Use: switch your bots between Follow, Stay and Guard (here)",
    "tooltip.chaossuper.bot_remote.2": "Sneak-use at a creature: attack it",
    "tooltip.chaossuper.bot_remote.3": "Sneak-use on a block: go there and wait",
    "tooltip.chaossuper.bot_remote.4": "Sneak-use at nothing: pick a squad. Right-click a bot: move it to the next squad",
    "tooltip.chaossuper.bot_remote.squad": "Commanding: %s",
    "squad.chaossuper.all": "All bots",
    "squad.chaossuper.n": "Squad %s",
    "message.chaossuper.bot.squad": "Commanding %s (%s in range)",
    "message.chaossuper.bot.squad_set": "%s is now in squad %s",
    "message.chaossuper.bot.none_squad": "No bots of yours in range (%s)",
    "gui.chaossuper.workshop.name": "Name",
    "gui.chaossuper.workshop.name_hint": "name your robot",
    "slot.chaossuper.head": "Head", "slot.chaossuper.arms": "Arms", "slot.chaossuper.legs": "Legs",
    "slot.chaossuper.back": "Back", "slot.chaossuper.core": "Core",
    "part.chaossuper.head.dome": "Dome", "part.chaossuper.head.crest": "Crest", "part.chaossuper.head.horned": "Horned",
    "part.chaossuper.head.hood": "Hood",
    "part.chaossuper.arms.claws": "Claws", "part.chaossuper.arms.heavy": "Heavy Fists", "part.chaossuper.arms.blaster": "Blaster",
    "part.chaossuper.legs.standard": "Standard", "part.chaossuper.legs.thrusters": "Thrusters", "part.chaossuper.legs.springs": "Springs",
    "part.chaossuper.back.none": "None", "part.chaossuper.back.jetpack": "Jetpack", "part.chaossuper.back.shield": "Shield Gen",
    "part.chaossuper.back.fins": "Fins",
    "part.chaossuper.core.standard": "Standard", "part.chaossuper.core.overcharged": "Overcharged",
    "part.chaossuper.core.armored": "Armored", "part.chaossuper.core.repair": "Repair",
    "channel.chaossuper.head": "Head", "channel.chaossuper.body": "Body", "channel.chaossuper.arms": "Arms",
    "channel.chaossuper.legs": "Legs", "channel.chaossuper.back": "Back", "channel.chaossuper.trim": "Trim",
    "channel.chaossuper.joints": "Joints", "channel.chaossuper.glow": "Glow",
    "order.chaossuper.follow": "Follow", "order.chaossuper.stay": "Stay", "order.chaossuper.guard": "Guard",
    "order.chaossuper.attack": "Attack", "order.chaossuper.goto": "Go to",
    "gui.chaossuper.workshop": "Robot Workshop",
    "gui.chaossuper.workshop.build": "Build Bot Core",
    "gui.chaossuper.workshop.save": "Save to Core",
    "gui.chaossuper.workshop.random": "Random",
    "gui.chaossuper.workshop.reset": "Reset",
    "gui.chaossuper.workshop.skin": "Minecraft skin",
    "gui.chaossuper.workshop.skin_hint": "player name",
    "gui.chaossuper.workshop.use_skin": "Wear skin",
    "gui.chaossuper.workshop.drag": "drag to turn",
    "gui.chaossuper.workshop.cost_line": "Costs %s iron, %s redstone, %s Chaos Shard",
    "message.chaossuper.workshop.built": "Bot Core built! Use it on the ground to deploy your robot.",
    "message.chaossuper.workshop.saved": "Design saved to the Bot Core",
    "message.chaossuper.workshop.cost": "You need %s iron ingots, %s redstone and %s Chaos Shard",
    "message.chaossuper.bot.status": "%s: %s/%s health, %s, squad %s",
    "message.chaossuper.bot.destroyed": "%s was destroyed! Its core survived.",
    "message.chaossuper.bot.disabled": "Comet Bots are turned off on this server",
    "message.chaossuper.bot.too_many": "You already have %s bots out",
    "message.chaossuper.bot.none": "No bots of yours in range",
    "message.chaossuper.bot.order": "%s bot(s), %s: %s",
    "message.chaossuper.bot.attack": "%s bot(s): attack %s!",
    "message.chaossuper.bot.goto": "%s bot(s): go to %s, %s, %s",
})

# 1.9.11: become your robot, pilot it remotely, separate arms and legs, parts that break
adv("machine", f"{NS}:comet_bot", f"{NS}:bot_core", "Ghost in the Machine", "Become one of your own robots.",
    {"go": {"trigger": "minecraft:impossible"}}, frame="goal")
adv("pilot", f"{NS}:comet_bot", f"{NS}:bot_remote", "Remote Possibility", "Pilot one of your bots from afar.",
    {"go": {"trigger": "minecraft:impossible"}})
L.update({
    "key.chaossuper.machine": "Machine: hop body / step out / disconnect",
    "slot.chaossuper.arms": "Right Arm", "slot.chaossuper.legs": "Right Leg",
    "slot.chaossuper.left_arm": "Left Arm", "slot.chaossuper.left_leg": "Left Leg",
    "tooltip.chaossuper.bot_core": "Use on the ground to deploy. Sneak-use to become this robot yourself. Sneak-right-click your bot with an empty hand to pack it up.",
    "tooltip.chaossuper.bot_remote.5": "Sneak-use at one of your bots: pilot it remotely (Machine key to disconnect)",
    "tooltip.chaossuper.limb.broken": "BROKEN",
    "tooltip.chaossuper.limb.worn": "(%s%% damaged)",
    "message.chaossuper.limb.broke": "%s: the %s broke! %s Replace it at a Robot Workshop.",
    "limb.chaossuper.effect.head": "Sensors are failing.",
    "limb.chaossuper.effect.arms": "That arm hits weakly (a blaster on it won't fire).",
    "limb.chaossuper.effect.left_arm": "That arm hits weakly (a blaster on it won't fire).",
    "limb.chaossuper.effect.legs": "Limping.",
    "limb.chaossuper.effect.left_leg": "Limping.",
    "limb.chaossuper.effect.back": "Back gear is offline.",
    "limb.chaossuper.effect.core": "The core is sputtering.",
    "message.chaossuper.machine.disabled": "Robot bodies are turned off on this server",
    "message.chaossuper.machine.become": "You are now %s!",
    "message.chaossuper.machine.help": "Machine key (G) on one of your bots: hop into it. Sneak + Machine key: step out. Iron ingots patch you up; a Robot Workshop refits and repairs you.",
    "message.chaossuper.machine.left": "You stepped out of %s",
    "message.chaossuper.machine.hop": "Transferred into %s",
    "message.chaossuper.machine.not_yours": "That bot isn't yours",
    "message.chaossuper.machine.hint_machine": "Look at one of your bots to hop into it, or sneak to step out",
    "message.chaossuper.machine.hint_human": "Look at one of your bots to transfer into it, or sneak-use a Bot Core to become it",
    "message.chaossuper.pilot.disabled": "Remote piloting is turned off on this server",
    "message.chaossuper.pilot.start": "Piloting %s. Machine key to disconnect.",
    "message.chaossuper.pilot.ended": "Disconnected: back in your own body",
    "message.chaossuper.pilot.hurt": "Link broken: your body was hit!",
    "message.chaossuper.pilot.lost": "Link lost",
    "message.chaossuper.pilot.range": "Out of range",
    "message.chaossuper.pilot.busy": "Someone else is piloting that bot",
    "message.chaossuper.pilot.taken": "Link lost: someone moved into that bot",
    "hud.chaossuper.pilot": "PILOTING %s",
    "hud.chaossuper.pilot.health": "Health %s/%s",
    "hud.chaossuper.pilot.leave": "[%s] disconnect",
    "gui.chaossuper.workshop.repair": "Repair (%s iron, %s rs)",
    "gui.chaossuper.workshop.refit": "Refit My Body",
    "message.chaossuper.workshop.repair_cost": "Replacing those parts needs %s iron ingots and %s redstone",
    "message.chaossuper.workshop.repaired": "Damaged parts replaced",
    "message.chaossuper.workshop.refit": "Your body has been refitted",
})

L.update({
    "block.chaossuper.bumper": "Bumper",
    "effect.chaossuper.flame_shield": "Flame Shield",
    "effect.chaossuper.bubble_shield": "Bubble Shield",
    "effect.chaossuper.lightning_shield": "Lightning Shield",
    "slot.chaossuper.body": "Body",
    "part.chaossuper.body.standard": "Standard",
    "gui.chaossuper.workshop.import": "Import part...",
    "gui.chaossuper.import": "Import a Custom Part",
    "gui.chaossuper.import.help": "Put .bbmodel files (texture embedded) in your chaossuper_parts folder, pick one, then upload it to the server.",
    "gui.chaossuper.import.empty": "No .bbmodel files yet: get the templates, or open the folder and add your own.",
    "gui.chaossuper.import.slot": "Slot: %s",
    "gui.chaossuper.import.tint": "Take the robot's colours",
    "gui.chaossuper.import.upload": "Upload",
    "gui.chaossuper.import.folder": "Open folder",
    "gui.chaossuper.import.templates": "Get templates of every built-in part (saved to chaossuper_parts/templates)",
    "gui.chaossuper.import.templates_saved": "Saved %s templates to chaossuper_parts/templates: open them in Blockbench",
    "gui.chaossuper.import.pick": "Pick a file first",
    "gui.chaossuper.import.sent": "Uploading %s...",
    "gui.chaossuper.import.bones": "Model around 0,0,0 = the joint (neck, right shoulder, right hip, mid-back or waist). Arms and legs: model the right one.",
    "message.chaossuper.part.imported": "Imported robot part %s. Pick it in the Robot Workshop.",
    "message.chaossuper.part.invalid": "That part couldn't be imported: %s",
    "message.chaossuper.part.too_big": "That part is too big (the limit is %s KB)",
    "message.chaossuper.part.taken": "%s belongs to someone else: rename your file",
    "message.chaossuper.part.full": "No room for more parts on this server",
    "message.chaossuper.part.no_permission": "You can't import parts on this server",
    "quiz.chaossuper.q9": "Pick a way to cross a canyon.",
    "quiz.chaossuper.a9a": "Backflip across it.",
    "quiz.chaossuper.a9b": "Build a bridge so everyone can cross.",
    "quiz.chaossuper.a9c": "Jump. I'll figure out the landing.",
    "quiz.chaossuper.a9d": "Sing until someone carries me over.",
    "quiz.chaossuper.q11": "You find a sealed vault in ancient ruins. You...",
    "quiz.chaossuper.a11a": "...crack it open. Whatever's inside is mine.",
    "quiz.chaossuper.a11b": "...race to the top of the ruins to see what else is out there.",
    "quiz.chaossuper.a11c": "...stand guard so nobody else gets hurt opening it.",
    "quiz.chaossuper.a11d": "...wait for whoever owns it, and become them.",
    "quiz.chaossuper.q10": "Your team just won. You...",
    "quiz.chaossuper.a10a": "...do a victory flip.",
    "quiz.chaossuper.a10b": "...thank every single teammate.",
    "quiz.chaossuper.a10c": "...want a harder fight next time.",
    "quiz.chaossuper.a10d": "...throw a party.",
    "personality.chaossuper.acrobatic": "Acrobatic",
    "personality.chaossuper.acrobatic.perk": "Jump again in midair for a flipping double jump. Half fall damage.",
    "personality.chaossuper.noble": "Noble",
    "personality.chaossuper.noble.perk": "+2 hearts, and players near you take less damage.",
    "personality.chaossuper.reckless": "Reckless",
    "personality.chaossuper.reckless.perk": "Below half health you get Strength and Speed. Your hits knock harder.",
    "personality.chaossuper.cheerful": "Cheerful",
    "personality.chaossuper.cheerful.perk": "Jump Boost all the time, +1 luck, and a happy jump.",
})
L.update({
    "item.chaossuper.ring_bag": "Ring Bag",
    "tooltip.chaossuper.ring_bag": "Sneak-use: remember this spot. Use: throw a ring to open a portal back here.",
    "tooltip.chaossuper.ring_bag.rings": "Holding %s rings",
    "tooltip.chaossuper.ring_bag.store": "Sweeps up rings in your inventory (not your hotbar). Right-click it in your inventory to take a stack out, or with rings to put them in.",
    "item.chaossuper.ring_bag.count": "%s (%s)",
    "tooltip.chaossuper.hyper_ability": "Hyper ability: %s",
    "tooltip.chaossuper.true_power": "%sx the power of a normal Chaos Emerald. Never burns out.",
    "ability.chaossuper.green": "Life (regeneration, plants grow around you)",
    "ability.chaossuper.red": "Power (strength, your hits burn)",
    "ability.chaossuper.blue": "Water (breathe and swim like Sonic wishes he could)",
    "ability.chaossuper.yellow": "Speed (Speed II, Haste II)",
    "ability.chaossuper.cyan": "Wind (Jump Boost III)",
    "ability.chaossuper.purple": "Chaos sense (night vision, hostile mobs glow)",
    "ability.chaossuper.white": "Protection (Resistance II, fire resistance)",
    "tooltip.chaossuper.charge": "Power: %s%%",
    "tooltip.chaossuper.burned_out": "Burned out! Recharge it on an Emerald Pedestal (or rest)",
    "tooltip.chaossuper.relight": "Recovered %s%% (works again at %s%%)",
    "message.chaossuper.burned_out": "%s has burned out!",
    "message.chaossuper.recharged": "Your emeralds are glowing again",
    "tooltip.chaossuper.ring_bag.dest": "Leads to %s, %s, %s (%s)",
    "message.chaossuper.ring_bag.set": "The rings will take you to %s, %s, %s",
    "message.chaossuper.ring_bag.unset": "Sneak-use the bag first to pick where its rings lead",
    "message.chaossuper.ring_bag.empty": "You need a ring to throw",
    "entity.chaossuper.portal_ring": "Ring Portal",
    "item.chaossuper.sonic_quill": "Sonic's Quill",
    "tooltip.chaossuper.sonic_quill": "Use: a burst of blue lightning that strikes everything hostile nearby. Badniks don't stand a chance.",
    "item.chaossuper.donut": "Donut",
    "item.chaossuper.eggman_drone_spawn_egg": "Eggman Drone Spawn Egg",
    "entity.chaossuper.eggman_drone": "Eggman Drone",
    "entity.chaossuper.chrome_comet": "Chrome Comet",
    "item.chaossuper.eggman_remote": "Eggman's Remote",
    "item.chaossuper.chrome_comet_spawn_egg": "Chrome Comet Spawn Egg",
    "tooltip.chaossuper.eggman_remote": "Use on the ground to call down the Chrome Comet. It's not friendly.",
    "message.chaossuper.comet_overdrive": "Chrome Comet: OVERDRIVE",
    "message.chaossuper.comet_defeated": "The Chrome Comet has been scrapped!",
    "message.chaossuper.comet_disabled": "The Chrome Comet is turned off on this server",
})

# put one in each zone's chest, so finding one zone leads you to the next
for z in ("emerald_shrine", "green_hill_outpost", "snowy_lodge", "emerald_geode", "eggman_base", "giant_ring", "mirror_shrine", "badnik_scrapyard", "clockwork_ruin", "speed_track", "loop_arch", "coastal_ruins", "rail_course", "fan_tower", "spike_labyrinth", "sky_islands", "badnik_factory", "ring_cave"):
    path = f"{D}/loot_table/chests/{z}.json"
    t = json.load(open(path))
    t["pools"].append({"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{NS}:zone_compass", "weight": 1},
                                                {"type": "minecraft:empty", "weight": 3}]})
    w(path, t)

PICK += ["speed_monitor", "shield_monitor", "invincibility_monitor", "life_monitor", "star_post", "warp_ring"]
PICK += ["robot_workshop", "data_core"]
model("time_capsule", {"parent": "minecraft:block/cube_bottom_top", "textures": {
    "top": f"{NS}:block/time_capsule_top", "side": f"{NS}:block/time_capsule_side", "bottom": f"{NS}:block/time_capsule_bottom"}})
bs("time_capsule", {"": {"model": f"{NS}:block/time_capsule"}})
item_block("time_capsule")
loot_self("time_capsule")
shaped("time_capsule", ["ICI", "IBI", "III"], {"I": "minecraft:iron_ingot", "C": "minecraft:clock", "B": "minecraft:barrel"}, f"{NS}:time_capsule")
PICK += ["time_capsule"]

# the time machine
model("chaos_plating", {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}:block/chaos_plating"}})
bs("chaos_plating", {"": {"model": f"{NS}:block/chaos_plating"}})
item_block("chaos_plating")
loot_self("chaos_plating")
model("time_core", {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}:block/time_core"}})
bs("time_core", {"": {"model": f"{NS}:block/time_core"}})
item_block("time_core")
loot_self("time_core")
for _h in ("bottom", "top"):
    for _side in ("left", "right"):
        for _open in ("", "_open"):
            model(f"chaos_plating_door_{_h}_{_side}{_open}", {"parent": f"minecraft:block/door_{_h}_{_side}{_open}",
                "textures": {"bottom": f"{NS}:block/chaos_plating_door_bottom", "top": f"{NS}:block/chaos_plating_door_top"}})
_door = {}
_rot = {"east": 0, "south": 90, "west": 180, "north": 270}
for _f, _y in _rot.items():
    for _half, _h in (("lower", "bottom"), ("upper", "top")):
        for _hinge in ("left", "right"):
            for _op in ("false", "true"):
                if _op == "false":
                    _m, _yy = f"chaos_plating_door_{_h}_{_hinge}", _y
                elif _hinge == "left":
                    _m, _yy = f"chaos_plating_door_{_h}_left_open", (_y + 90) % 360
                else:
                    _m, _yy = f"chaos_plating_door_{_h}_right_open", (_y + 270) % 360
                _v = {"model": f"{NS}:block/{_m}"}
                if _yy:
                    _v["y"] = _yy
                _door[f"facing={_f},half={_half},hinge={_hinge},open={_op}"] = _v
bs("chaos_plating_door", _door)
item_flat("chaos_plating_door")
w(f"{D}/loot_table/blocks/chaos_plating_door.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [
    {"type": "minecraft:item", "name": f"{NS}:chaos_plating_door", "conditions": [{"condition": "minecraft:block_state_property",
        "block": f"{NS}:chaos_plating_door", "properties": {"half": "lower"}}]}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
w(f"{D}/tags/item/time_stones.json", {"values": [f"{NS}:{c}_time_stone" for c in ("white", "red", "yellow", "green", "cyan", "blue", "purple")]})
shaped("chaos_plating", ["III", "ISI", "III"], {"I": "minecraft:iron_ingot", "S": f"{NS}:chaos_shard"}, f"{NS}:chaos_plating", 8)
shaped("chaos_plating_door", ["PP", "PP", "PP"], {"P": f"{NS}:chaos_plating"}, f"{NS}:chaos_plating_door", 3)
shaped("time_core", ["PCP", "STS", "PCP"], {"P": f"{NS}:chaos_plating", "C": "minecraft:clock", "S": f"{NS}:chaos_shard",
    "T": f"#{NS}:time_stones"}, f"{NS}:time_core")
PICK += ["chaos_plating", "chaos_plating_door", "time_core"]
model("satellite_uplink", {"parent": "minecraft:block/cube_bottom_top", "textures": {
    "top": f"{NS}:block/satellite_uplink_top", "side": f"{NS}:block/satellite_uplink_side", "bottom": f"{NS}:block/satellite_uplink_bottom"}})
bs("satellite_uplink", {"": {"model": f"{NS}:block/satellite_uplink"}})
item_block("satellite_uplink")
loot_self("satellite_uplink")
shaped("satellite_uplink", ["IEI", "IRI", "PPP"], {"I": "minecraft:iron_ingot", "E": "minecraft:ender_eye", "R": "minecraft:redstone_block",
    "P": f"{NS}:chaos_plating"}, f"{NS}:satellite_uplink")
PICK += ["satellite_uplink"]
model("holomap", {"parent": "minecraft:block/cube_bottom_top", "textures": {
    "top": f"{NS}:block/holomap_top", "side": f"{NS}:block/holomap_side", "bottom": f"{NS}:block/chaos_plating"}})
bs("holomap", {"": {"model": f"{NS}:block/holomap"}})
item_block("holomap")
loot_self("holomap")
shaped("holomap", ["GGG", "PMP", "PRP"], {"G": "minecraft:glass_pane", "P": f"{NS}:chaos_plating", "M": "minecraft:map",
    "R": "minecraft:redstone_block"}, f"{NS}:holomap", 2)
PICK += ["holomap"]
model("time_branch", {"parent": "minecraft:block/cube_bottom_top", "textures": {
    "top": f"{NS}:block/time_branch_top", "side": f"{NS}:block/time_branch_side", "bottom": f"{NS}:block/chaos_plating"}})
bs("time_branch", {"": {"model": f"{NS}:block/time_branch"}})
item_block("time_branch")
loot_self("time_branch")
shaped("time_branch", ["ECE", "PTP", "PPP"], {"E": "minecraft:ender_eye", "C": "minecraft:clock", "P": f"{NS}:chaos_plating",
    "T": f"{NS}:time_core"}, f"{NS}:time_branch")
PICK += ["time_branch"]
for _b in ("base_alarm", "emerald_vault"):
    model(_b, {"parent": "minecraft:block/cube_bottom_top", "textures": {"top": f"{NS}:block/{_b}_top", "side": f"{NS}:block/{_b}_side",
        "bottom": f"{NS}:block/{_b}_top"}})
    bs(_b, {"": {"model": f"{NS}:block/{_b}"}})
    item_block(_b)
    loot_self(_b)
bs("base_alarm", {"powered=false": {"model": f"{NS}:block/base_alarm"}, "powered=true": {"model": f"{NS}:block/base_alarm"}})
shaped("base_alarm", ["IRI", "RNR", "IRI"], {"I": "minecraft:iron_ingot", "R": "minecraft:redstone", "N": "minecraft:note_block"}, f"{NS}:base_alarm")
shaped("emerald_vault", ["OIO", "ICI", "OIO"], {"O": "minecraft:obsidian", "I": "minecraft:iron_block", "C": "minecraft:chest"}, f"{NS}:emerald_vault")
item_flat("badnik_kit")
shaped("badnik_kit", ["IRI", "ICI", "IWI"], {"I": "minecraft:iron_ingot", "R": "minecraft:redstone", "C": "minecraft:comparator",
    "W": "minecraft:iron_bars"}, f"{NS}:badnik_kit", 2)
item_flat("animal_capsule")
shaped("animal_capsule", [" I ", "GSG", " I "], {"I": "minecraft:iron_ingot", "G": "minecraft:glass", "S": "minecraft:slime_ball"}, f"{NS}:animal_capsule", 2)
PICK += ["base_alarm", "emerald_vault"]
# Dash Ring / Rainbow Ring: an upright square hoop (4 bars) facing north, rotated by the blockstate
def _hoop(tex):
    f = {k: {"texture": "#r"} for k in ("north", "south", "east", "west", "up", "down")}
    return {"parent": "minecraft:block/block", "textures": {"r": tex, "particle": tex}, "elements": [
        {"from": [0, 0, 7], "to": [16, 2, 9], "faces": f}, {"from": [0, 14, 7], "to": [16, 16, 9], "faces": f},
        {"from": [0, 2, 7], "to": [2, 14, 9], "faces": f}, {"from": [14, 2, 7], "to": [16, 14, 9], "faces": f}]}
for _b in ("dash_ring", "rainbow_ring"):
    model(_b, _hoop(f"{NS}:block/{_b}"))
    bs(_b, {f"facing={f}": ({"model": f"{NS}:block/{_b}", "y": y} if y else {"model": f"{NS}:block/{_b}"})
            for f, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))})
    item_block(_b)
    loot_self(_b)
shaped("dash_ring", ["BIB", "I I", "BIB"], {"B": "minecraft:blue_dye", "I": "minecraft:iron_ingot"}, f"{NS}:dash_ring", 2)
shaped("rainbow_ring", ["RYG", "B C", "PWO"], {"R": "minecraft:red_dye", "Y": "minecraft:yellow_dye", "G": "minecraft:lime_dye",
    "B": "minecraft:blue_dye", "C": "minecraft:cyan_dye", "P": "minecraft:purple_dye", "W": "minecraft:gold_ingot", "O": "minecraft:orange_dye"},
    f"{NS}:rainbow_ring", 2)
PICK += ["dash_ring", "rainbow_ring"]
_rf = {k: {"texture": "#r"} for k in ("north", "south", "east", "west", "up", "down")}
model("grind_rail", {"parent": "minecraft:block/block", "textures": {"r": f"{NS}:block/grind_rail", "particle": f"{NS}:block/grind_rail"},
    "elements": [{"from": [6, 2, 0], "to": [10, 3, 16], "faces": _rf}, {"from": [7, 0, 2], "to": [9, 2, 4], "faces": _rf},
                 {"from": [7, 0, 12], "to": [9, 2, 14], "faces": _rf}]})
bs("grind_rail", {"axis=z": {"model": f"{NS}:block/grind_rail"}, "axis=x": {"model": f"{NS}:block/grind_rail", "y": 90}})
_sf = {k: {"texture": "#s"} for k in ("north", "south", "east", "west", "up", "down")}
_spk = [{"from": [0, 0, 0], "to": [16, 1, 16], "faces": _sf}]
for _x in (2, 10):
    for _z in (2, 10):
        _spk += [{"from": [_x, 1, _z], "to": [_x + 4, 3, _z + 4], "faces": _sf}, {"from": [_x + 1, 3, _z + 1], "to": [_x + 3, 6, _z + 3], "faces": _sf},
                 {"from": [_x + 1.5, 6, _z + 1.5], "to": [_x + 2.5, 8, _z + 2.5], "faces": _sf}]
model("spikes", {"parent": "minecraft:block/block", "textures": {"s": f"{NS}:block/spike", "particle": f"{NS}:block/spike"}, "elements": _spk})
model("updraft_fan", {"parent": "minecraft:block/cube_bottom_top", "textures": {"top": f"{NS}:block/updraft_fan_top",
    "side": f"{NS}:block/updraft_fan_side", "bottom": f"{NS}:block/updraft_fan_side"}})
bs("spikes", {"": {"model": f"{NS}:block/spikes"}})
bs("updraft_fan", {"powered=false": {"model": f"{NS}:block/updraft_fan"}, "powered=true": {"model": f"{NS}:block/updraft_fan"}})
for _b in ("grind_rail", "spikes", "updraft_fan"):
    item_block(_b)
    loot_self(_b)
shaped("grind_rail", ["III", "N N"], {"I": "minecraft:iron_ingot", "N": "minecraft:iron_nugget"}, f"{NS}:grind_rail", 8)
shaped("spikes", [" I ", "III", "SSS"], {"I": "minecraft:iron_ingot", "S": "minecraft:smooth_stone_slab"}, f"{NS}:spikes", 4)
shaped("updraft_fan", ["IBI", "IPI", "IRI"], {"I": "minecraft:iron_ingot", "B": "minecraft:iron_bars", "P": "minecraft:piston",
    "R": "minecraft:redstone"}, f"{NS}:updraft_fan")
PICK += ["grind_rail", "spikes", "updraft_fan"]
_pf = {k: {"texture": "#p"} for k in ("north", "south", "east", "west", "up", "down")}
model("rail_post", {"parent": "minecraft:block/block", "textures": {"p": f"{NS}:block/rail_post", "particle": f"{NS}:block/rail_post"},
    "elements": [{"from": [6, 0, 6], "to": [10, 14, 10], "faces": _pf}, {"from": [5, 0, 5], "to": [11, 2, 11], "faces": _pf},
                 {"from": [5, 12, 5], "to": [11, 15, 11], "faces": _pf}]})
bs("rail_post", {"": {"model": f"{NS}:block/rail_post"}})
item_block("rail_post")
loot_self("rail_post")
shaped("rail_post", [" I ", " I ", "ISI"], {"I": "minecraft:iron_ingot", "S": "minecraft:smooth_stone"}, f"{NS}:rail_post", 4)
item_flat("rail_wrench")
shaped("rail_wrench", [" I ", " GI", "I  "], {"I": "minecraft:iron_ingot", "G": "minecraft:gold_ingot"}, f"{NS}:rail_wrench")
PICK += ["rail_post"]
model("prison_capsule", {"parent": "minecraft:block/cube_bottom_top", "textures": {"top": f"{NS}:block/prison_capsule_top",
    "side": f"{NS}:block/prison_capsule_side", "bottom": f"{NS}:block/rail_post"}})
model("prison_capsule_open", {"parent": "minecraft:block/cube_bottom_top", "textures": {"top": f"{NS}:block/prison_capsule_open",
    "side": f"{NS}:block/prison_capsule_side", "bottom": f"{NS}:block/rail_post"}})
bs("prison_capsule", {"open=false": {"model": f"{NS}:block/prison_capsule"}, "open=true": {"model": f"{NS}:block/prison_capsule_open"}})
item_block("prison_capsule")
loot_self("prison_capsule")
shaped("prison_capsule", ["RRR", "IBI", "III"], {"R": "minecraft:red_concrete", "I": "minecraft:iron_ingot", "B": "minecraft:iron_bars"},
       f"{NS}:prison_capsule")
PICK += ["prison_capsule"]
for _i in ("warp_topaz", "heart_crystal", "metal_virus_sample"):
    item_flat(_i)
shaped("warp_topaz", ["GYG", "YEY", "GYG"], {"G": "minecraft:gold_ingot", "Y": "minecraft:glowstone_dust", "E": f"{NS}:yellow_chaos_emerald"}, f"{NS}:warp_topaz")
shaped("heart_crystal", ["GRG", "RDR", "GRG"], {"G": "minecraft:gold_ingot", "R": "minecraft:redstone_block", "D": "minecraft:diamond"}, f"{NS}:heart_crystal")
# the Metal Virus is creative-only: no recipe, no loot
model("metal_virus_mass", {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}:block/metal_virus_mass"}})
bs("metal_virus_mass", {"": {"model": f"{NS}:block/metal_virus_mass"}})
item_block("metal_virus_mass")
loot_self("metal_virus_mass")
PICK += ["metal_virus_mass"]
model("metal_grass_block", {"parent": "minecraft:block/cube_bottom_top", "textures": {"top": f"{NS}:block/metal_grass_block_top",
    "side": f"{NS}:block/metal_grass_block_side", "bottom": f"{NS}:block/metal_dirt"}})
model("metal_dirt", {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}:block/metal_dirt"}})
model("metal_log", {"parent": "minecraft:block/cube_column", "textures": {"end": f"{NS}:block/metal_log_top", "side": f"{NS}:block/metal_log"}})
model("metal_log_horizontal", {"parent": "minecraft:block/cube_column_horizontal", "textures": {"end": f"{NS}:block/metal_log_top", "side": f"{NS}:block/metal_log"}})
model("metal_leaves", {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}:block/metal_leaves"}})
model("metal_sprout", {"parent": "minecraft:block/cross", "textures": {"cross": f"{NS}:block/metal_sprout"}})
for _b in ("metal_grass_block", "metal_dirt", "metal_leaves", "metal_sprout"):
    bs(_b, {"": {"model": f"{NS}:block/{_b}"}})
bs("metal_log", {"axis=y": {"model": f"{NS}:block/metal_log"}, "axis=z": {"model": f"{NS}:block/metal_log_horizontal", "x": 90},
                 "axis=x": {"model": f"{NS}:block/metal_log_horizontal", "x": 90, "y": 90}})
for _b in ("metal_grass_block", "metal_dirt", "metal_log", "metal_leaves"):
    item_block(_b)
    loot_self(_b)
item_flat("metal_sprout", f"{NS}:block/metal_sprout")
PICK += ["metal_grass_block", "metal_dirt", "metal_log", "metal_leaves", "metal_sprout"]
model("liquid_metal", {"parent": "minecraft:block/thin_block", "textures": {"particle": f"{NS}:block/liquid_metal", "t": f"{NS}:block/liquid_metal"},
    "elements": [{"from": [0, 0, 0], "to": [16, 1, 16], "faces": {
        "up": {"uv": [0, 0, 16, 16], "texture": "#t"}, "down": {"uv": [0, 0, 16, 16], "texture": "#t", "cullface": "down"},
        "north": {"uv": [0, 15, 16, 16], "texture": "#t"}, "south": {"uv": [0, 15, 16, 16], "texture": "#t"},
        "east": {"uv": [0, 15, 16, 16], "texture": "#t"}, "west": {"uv": [0, 15, 16, 16], "texture": "#t"}}}]})
bs("liquid_metal", {f"reach={i}": {"model": f"{NS}:block/liquid_metal"} for i in range(8)})
item_block("liquid_metal")
PICK += ["liquid_metal"]
model("gravity_core", {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}:block/gravity_core"}})
bs("gravity_core", {"": {"model": f"{NS}:block/gravity_core"}})
item_block("gravity_core")
loot_self("gravity_core")
shaped("gravity_core", ["OPO", "PSP", "OPO"], {"O": "minecraft:crying_obsidian", "P": "minecraft:ender_pearl", "S": f"{NS}:chaos_shard"}, f"{NS}:gravity_core")
PICK += ["gravity_core"]
item_flat("coal_engine")
shaped("coal_engine", ["IFI", "ICI", "IPI"], {"I": "minecraft:iron_ingot", "F": "minecraft:furnace", "C": "minecraft:coal_block", "P": "minecraft:piston"}, f"{NS}:coal_engine")
item_flat("redstone_engine")
shaped("redstone_engine", ["IRI", "ECE", "IRI"], {"I": "minecraft:iron_ingot", "R": "minecraft:redstone_block", "E": "chaossuper:coal_engine", "C": "minecraft:comparator"}, f"{NS}:redstone_engine")
item_flat("blaze_engine")
shaped("blaze_engine", ["GBG", "BEB", "GBG"], {"G": "minecraft:gold_ingot", "B": "minecraft:blaze_rod", "E": "chaossuper:redstone_engine"}, f"{NS}:blaze_engine")
item_flat("chaos_engine")
shaped("chaos_engine", ["SPS", "PEP", "SPS"], {"S": "chaossuper:chaos_shard", "P": "chaossuper:chaos_plating", "E": "chaossuper:blaze_engine"}, f"{NS}:chaos_engine")
item_flat("master_engine")
shaped("master_engine", ["SNS", "DED", "SNS"], {"S": "chaossuper:chaos_shard", "N": "minecraft:nether_star", "D": "minecraft:diamond_block", "E": "chaossuper:chaos_engine"}, f"{NS}:master_engine")

item_flat("booster_mod")
shaped("booster_mod", ["RXR", "ICI", "RIR"], {"R": "minecraft:redstone", "I": "minecraft:iron_ingot", "C": f"{NS}:chaos_shard", "X": "minecraft:fire_charge"}, f"{NS}:booster_mod")
item_flat("overdrive_mod")
shaped("overdrive_mod", ["RXR", "ICI", "RIR"], {"R": "minecraft:redstone", "I": "minecraft:iron_ingot", "C": f"{NS}:chaos_shard", "X": "minecraft:sugar"}, f"{NS}:overdrive_mod")
item_flat("plating_mod")
shaped("plating_mod", ["RXR", "ICI", "RIR"], {"R": "minecraft:redstone", "I": "minecraft:iron_ingot", "C": f"{NS}:chaos_shard", "X": "chaossuper:chaos_plating"}, f"{NS}:plating_mod")
item_flat("shockwave_mod")
shaped("shockwave_mod", ["RXR", "ICI", "RIR"], {"R": "minecraft:redstone", "I": "minecraft:iron_ingot", "C": f"{NS}:chaos_shard", "X": "minecraft:piston"}, f"{NS}:shockwave_mod")
item_flat("nanites_mod")
shaped("nanites_mod", ["RXR", "ICI", "RIR"], {"R": "minecraft:redstone", "I": "minecraft:iron_ingot", "C": f"{NS}:chaos_shard", "X": "minecraft:glistering_melon_slice"}, f"{NS}:nanites_mod")
item_flat("sonar_mod")
shaped("sonar_mod", ["RXR", "ICI", "RIR"], {"R": "minecraft:redstone", "I": "minecraft:iron_ingot", "C": f"{NS}:chaos_shard", "X": "minecraft:amethyst_shard"}, f"{NS}:sonar_mod")

w(f"{MC}/mineable/pickaxe.json", {"replace": False, "values": [f"{NS}:{n}" for n in PICK]})


# 1.9.12: the Data Core and projections
model("data_core", {"parent": "minecraft:block/cube_bottom_top", "textures": {
    "top": f"{NS}:block/data_core_top", "side": f"{NS}:block/data_core_side", "bottom": f"{NS}:block/data_core_bottom"}})
bs("data_core", {"": {"model": f"{NS}:block/data_core"}})
item_block("data_core")
loot_self("data_core")
shaped("data_core", ["GRG", "ESE", "IDI"], {"G": "minecraft:glass", "R": "minecraft:redstone_block", "E": "minecraft:ender_pearl",
                                         "S": f"{NS}:chaos_shard", "I": "minecraft:iron_block", "D": "minecraft:diamond"}, f"{NS}:data_core")
L.update({
    "block.chaossuper.data_core": "Data Core",
    "tooltip.chaossuper.bot_core": "Use on the ground to deploy. Right-click a Data Core holding it to upload yourself into this robot (for good!). Sneak-right-click your bot with an empty hand to pack it up.",
    "key.chaossuper.machine": "Machine: hop body / eject / disconnect",
    "message.chaossuper.datacore.hold_core": "Hold a Bot Core and right-click to upload yourself into that robot. There's no coming back.",
    "message.chaossuper.datacore.anchored": "Your mind is anchored to this Data Core",
    "message.chaossuper.datacore.needed": "You need to upload yourself at a Data Core first",
    "message.chaossuper.datacore.lost": "Your Data Core was destroyed! Your projection has no anchor: right-click another Data Core.",
    "message.chaossuper.machine.help": "Machine key (G) on one of your bots: hop into it. Sneak + G: eject (the body stays, you become a projection). If a body is destroyed you wake up at your Data Core.",
    "message.chaossuper.machine.ejected": "You left %s and are now a projection",
    "message.chaossuper.machine.hint_machine": "Look at one of your bots to hop into it, or sneak to eject",
    "message.chaossuper.machine.hint_projection": "Look at one of your bots to hop into it, or sneak-use a Bot Core",
    "message.chaossuper.machine.hint_human": "Upload yourself at a Data Core (holding a Bot Core) to become a machine",
    "message.chaossuper.machine.human": "You are human again",
    "message.chaossuper.projection.respawn": "Your body was destroyed. You wake at your Data Core as a projection: find a new body.",
    "message.chaossuper.projection.no_core": "Your body was destroyed and you have no Data Core: you're a projection. Right-click a Data Core to anchor yourself.",
    "message.chaossuper.projection.out": "You've left your Data Core's range: get back within %s minutes or be torn back",
    "message.chaossuper.projection.torn": "Your signal gave out: you've been torn back to your Data Core",
    "hud.chaossuper.projection": "PROJECTION",
    "hud.chaossuper.projection.no_core": "No Data Core: right-click one to anchor yourself",
    "hud.chaossuper.projection.distance": "Data Core: %s / %s blocks",
    "hud.chaossuper.projection.other_dim": "Data Core: another dimension",
    "hud.chaossuper.projection.fading": "Signal fading: %s until you're torn back",
    "hud.chaossuper.projection.recovering": "Signal recovering: %s",
})

L.update({"message.chaossuper.machine.copycat": "A machine mind has no personality of its own: you're a Copycat now. Scan others to borrow theirs."})


# 1.9.16: hijacking bots, the EMP grenade
item_flat("emp_grenade")
shaped("emp_grenade", ["CIC", "IRI", "CIC"], {"C": "minecraft:copper_ingot", "I": "minecraft:iron_ingot", "R": "minecraft:redstone_block"},
       f"{NS}:emp_grenade", 4)
adv("hijack", f"{NS}:machine", f"{NS}:bot_remote", "Hostile Takeover", "Hack someone else's Comet bot and make it yours.",
    {"go": {"trigger": "minecraft:impossible"}})
L.update({
    "item.chaossuper.emp_grenade": "EMP Grenade",
    "entity.chaossuper.emp_grenade": "EMP Grenade",
    "tooltip.chaossuper.emp_grenade": "Throw it: knocks out Comet bots, jams robot bodies, fries badniks and drones",
    "message.chaossuper.machine.not_yours": "That bot isn't yours (a machine could hack it)",
    "message.chaossuper.machine.jammed": "EMP! Your systems are jammed",
    "message.chaossuper.pilot.emp": "Link lost: EMP!",
    "message.chaossuper.pilot.hijacked": "Link lost: someone hijacked that bot!",
    "message.chaossuper.hijack.machines_only": "Only a machine can hack a bot",
    "message.chaossuper.hijack.too_far": "Get within 8 blocks to hack it",
    "message.chaossuper.hijack.busy": "Someone's already hacking that bot",
    "message.chaossuper.hijack.limit": "You can't control any more bots",
    "message.chaossuper.hijack.alert": "%s is being hacked by %s!",
    "message.chaossuper.hijack.success": "Access granted: %s is yours now",
    "message.chaossuper.hijack.lost": "%s was hijacked by %s!",
    "message.chaossuper.hijack.failed": "Access denied! %s fought back",
    "message.chaossuper.hijack.repelled": "%s fought off a hack from %s",
    "message.chaossuper.hijack.lost_signal": "Hack called off: lost the signal",
    "hud.chaossuper.hack": "HACKING %s",
    "hud.chaossuper.hack.keys": "Type the arrows with your movement keys",
    "hud.chaossuper.hack.granted": "ACCESS GRANTED",
    "hud.chaossuper.hack.denied": "ACCESS DENIED",
    "message.chaossuper.machine.help": "Machine key (G) on one of your bots: hop into it; on someone else's: hack it. Sneak + G: eject (the body stays, you become a projection). If a body is destroyed you wake up at your Data Core.",
})

L.update({
    "message.chaossuper.time.need_stones": "You need at least one Time Stone to travel through time",
    "message.chaossuper.time.left": "Time left here: %s (each Time Stone gives 3 minutes; all seven, no limit)",
    "message.chaossuper.time.pulled_back": "Your time ran out: the timeline pulled you back to the Present",
    "message.chaossuper.time.wrong_world": "Time travel only works in the overworld, the Past or the Future",
    "message.chaossuper.time.arrived.past": "The Past: the land before anyone came",
    "message.chaossuper.time.arrived.future": "The Future: long after everyone's gone",
    "message.chaossuper.time.arrived.present": "Back in the Present",
    "block.chaossuper.time_capsule": "Time Capsule",
    "item.chaossuper.booster_mod": "Booster Mod",
    "item.chaossuper.overdrive_mod": "Overdrive Mod",
    "item.chaossuper.plating_mod": "Plating Mod",
    "item.chaossuper.shockwave_mod": "Shockwave Mod",
    "item.chaossuper.nanites_mod": "Nanite Mod",
    "item.chaossuper.sonar_mod": "Sonar Mod",
    "item.chaossuper.booster_mod.desc": "Boost key (R): a rocket dash where you look, twice in the air. Faster running.",
    "item.chaossuper.overdrive_mod.desc": "Sneak + boost key: 10 s of speed, strength and haste, then you overheat. 1 min recharge.",
    "item.chaossuper.plating_mod.desc": "+6 armour and +3 toughness.",
    "item.chaossuper.shockwave_mod.desc": "No fall damage: big landings send out a shockwave instead.",
    "item.chaossuper.nanites_mod.desc": "Constant self-repair.",
    "item.chaossuper.sonar_mod.desc": "Pings every creature within 24 blocks every 5 s, making them glow.",
    "item.chaossuper.mod.how": "Use while you're a machine to install (4 slots), or have a trusted player fit it",
    "key.chaossuper.machine_boost": "Machine boost (sneak: overdrive)",
    "message.chaossuper.mod.installed": "Installed: %s (%s/%s slots)",
    "message.chaossuper.mod.already": "That mod is already installed",
    "message.chaossuper.mod.full": "All %s mod slots are full (/chaossuper mods remove to free one)",
    "message.chaossuper.mod.not_machine": "Only machines can install mods",
    "message.chaossuper.mod.no_booster": "No Booster Mod installed",
    "message.chaossuper.mod.cooling": "Overdrive recharging (%ss)",
    "message.chaossuper.mod.overdrive": "OVERDRIVE",
    "message.chaossuper.mod.overheat": "Overheated! Cooling down...",
    "message.chaossuper.mod.shut_you": "%s shut you down for maintenance",
    "message.chaossuper.mod.shut_them": "%s is shut down: right-click with a mod to fit it, empty-handed to pull the last one out, sneak + right-click to boot them up",
    "message.chaossuper.mod.shutdown_bar": "SYSTEMS OFFLINE (%ss)",
    "message.chaossuper.mod.booted": "Systems back online",
    "message.chaossuper.mod.booted_them": "%s is back online",
    "message.chaossuper.mod.none": "No mods to remove",
    "message.chaossuper.mod.removed": "Your %s was removed",
    "block.chaossuper.satellite_uplink": "Satellite Uplink",
    "message.chaossuper.satellite.linked": "Satellite Uplink online: your projection's tether, bot remote and repairs reach 160 blocks from here. Right-click for an orbital scan.",
    "message.chaossuper.satellite.no_sky": "The Uplink can't see the sky: it needs open air above it to reach the satellite",
    "message.chaossuper.satellite.not_yours": "That Uplink belongs to someone else",
    "message.chaossuper.satellite.recharging": "Orbital scan recharging (%ss)",
    "message.chaossuper.satellite.scan": "Orbital scan: %s creatures marked",
    "message.chaossuper.time.arrived.jungle": "The Overgrown Future: nature took it all back",
    "message.chaossuper.time.arrived.primordial": "The Primordial Era: a wild world, long before anyone",
    "message.chaossuper.time.arrived.machine": "The Machine Future: the robots won",
    "message.chaossuper.time.arrived.frozen": "The Frozen Future: an endless ice age",
    "message.chaossuper.machine.era.primordial": "the Primordial Era",
    "message.chaossuper.machine.era.machine": "the Machine Future",
    "message.chaossuper.machine.era.frozen": "the Frozen Future",
    "message.chaossuper.era.locked.primordial": "The Primordial Era is out of reach: the fossil record isn't deep enough yet (creatures fallen in the Past: %s/%s)",
    "message.chaossuper.era.locked.machine": "The Machine Future isn't certain yet: build more robot bodies (%s/%s)",
    "message.chaossuper.era.locked.frozen": "The Frozen Future isn't coming yet: seal ice and snow into Time Capsules in the Present (%s/%s)",
    "message.chaossuper.era.opened": "A new time can now be reached: %s!",
    "title.chaossuper.era.present": "The Present",
    "title.chaossuper.era.past": "The Past",
    "title.chaossuper.era.future": "The Ruined Future",
    "title.chaossuper.era.jungle": "The Overgrown Future",
    "title.chaossuper.era.primordial": "The Primordial Era",
    "title.chaossuper.era.machine": "The Machine Future",
    "title.chaossuper.era.frozen": "The Frozen Future",
    "title.chaossuper.era.flooded": "The Flooded Future",
    "title.chaossuper.era.crystal": "The Crystal Future",
    "title.chaossuper.era.volcanic": "The Volcanic Past",
    "title.chaossuper.era.kingdom": "The Golden Age Past",
    "title.chaossuper.era.home": "Home again",
    "title.chaossuper.era.unlimited": "Seven Time Stones: stay as long as you like",
    "title.chaossuper.era.stay": "You can stay %s",
    "message.chaossuper.time.warning": "%s seconds until you're pulled back to the Present!",
    "message.chaossuper.era.status.home": "You're in %s, with %s Time Stone(s).",
    "message.chaossuper.era.status.stranded": "You're stranded in %s! Find a Time Stone or a time machine.",
    "message.chaossuper.era.status.unlimited": "You're in %s with %s Time Stone(s): no time limit.",
    "message.chaossuper.era.status.timed": "You're in %s: %s left before you're pulled back (%s Time Stone(s)).",
    "key.chaossuper.timeline": "Timeline (time jump page)",
    "block.chaossuper.holomap": "Holomap Table",
    "block.chaossuper.time_branch": "Time Branch",
    "message.chaossuper.branch.need_stone": "Splitting the timeline needs a Time Stone on you",
    "message.chaossuper.branch.full": "The timeline can't take more than %s branches",
    "message.chaossuper.branch.created": "%s split the timeline: %s now exists!",
    "message.chaossuper.time.arrived.branch": "A branch of time",
    "title.chaossuper.era.dawn": "The Dawn of Time",
    "title.chaossuper.era.shattered": "The Shattered Present",
    "title.chaossuper.era.nightfall": "The Nightfall Present",
    "message.chaossuper.time.arrived.dawn": "The Dawn of Time: the world has only just cooled",
    "message.chaossuper.time.arrived.shattered": "The Shattered Present: Chaos energy broke the world apart",
    "message.chaossuper.time.arrived.nightfall": "The Nightfall Present: the sun never came back",
    "message.chaossuper.machine.era.dawn": "the Dawn of Time",
    "message.chaossuper.machine.era.shattered": "the Shattered Present",
    "message.chaossuper.machine.era.nightfall": "the Nightfall Present",
    "message.chaossuper.era.locked.dawn": "The Dawn of Time is out of reach: visit the Primordial Era more (%s/%s)",
    "message.chaossuper.era.locked.shattered": "The Shattered Present hasn't happened yet: someone has to reach the Crystal Future first",
    "message.chaossuper.era.locked.nightfall": "The Nightfall Present is still forming: let more nights pass in the Present (%s/%s)",
    "message.chaossuper.machine.branch_locked": "That branch of time is closed to time machines (its creator didn't allow them)",
    "message.chaossuper.machine.branch_outside": "The machine wouldn't fit inside that branch: move it closer to where the branch split off",
    "message.chaossuper.branch.merge.missing": "There's no branch with that number (see /chaossuper branch list)",
    "message.chaossuper.branch.merge.same": "A branch can't be merged into itself",
    "message.chaossuper.branch.merge.busy": "Another merge is still going: wait for it to finish",
    "message.chaossuper.branch.merged": "%s has been merged into %s",
    "message.chaossuper.ring_hit": "-%s rings! (%s left)",
    "message.chaossuper.rings_shattered": "Your last rings scattered: you dropped out of Super!",
    "message.chaossuper.downed_out_of_super": "Downed in battle: you dropped out of Super",
    "message.chaossuper.low_rings": "Low on rings: %s left!",
    "order.chaossuper.mine": "Working",
    "message.chaossuper.bots.order": "Bots: %s",
    "message.chaossuper.bots.attack": "Bots attacking %s",
    "message.chaossuper.bots.dance": "Your bots break into a dance!",
    "message.chaossuper.bots.scout": "Scout report: %s hostiles within 32 blocks; ores within 12: %s",
    "message.chaossuper.bots.nothing_to_do": "Your bots look around... there's nothing to do here",
    "message.chaossuper.bots.no_blocks": "Your bots are out of building blocks: put some in their inventory (right-click a bot with an empty hand)",
    "message.chaossuper.bots.no_torches": "Your bots are out of torches: put some in their inventory (right-click a bot with an empty hand)",
    "message.chaossuper.bots.working.bridge": "%s bot(s) building a bridge (%s blocks long) where you're facing, from their own blocks",
    "message.chaossuper.bots.working.tunnel": "%s bot(s) digging a tunnel (%s blocks to clear) where you're facing",
    "message.chaossuper.bots.working.light": "%s bot(s) lighting up %s dark spots with their torches",
    "message.chaossuper.bots.working.harvest": "%s bot(s) harvesting %s ripe crops (and replanting)",
    "message.chaossuper.bots.working.fetch": "%s bot(s) fetching %s dropped items",
    "message.chaossuper.bots.working.clear": "%s bot(s) clearing %s blocks around you",
    "message.chaossuper.bots.done.bridge": "Bridge finished!",
    "message.chaossuper.bots.done.tunnel": "Tunnel dug!",
    "message.chaossuper.bots.done.light": "All lit up!",
    "message.chaossuper.bots.done.harvest": "Harvest done!",
    "message.chaossuper.bots.done.fetch": "Everything fetched!",
    "message.chaossuper.bots.done.clear": "Area cleared!",
    "message.chaossuper.bots.mining": "%s bot(s) heading out to mine %s",
    "message.chaossuper.bots.called_back": "%s bot(s) called back from mining",
    "message.chaossuper.bots.delivered": "Your bots brought back %s items",
    "message.chaossuper.bots.none_left": "Your bots can't find any more %s nearby",
    "item.chaossuper.coal_engine": "Coal Engine",
    "item.chaossuper.redstone_engine": "Redstone Engine",
    "item.chaossuper.blaze_engine": "Blaze Engine",
    "item.chaossuper.chaos_engine": "Chaos Engine",
    "item.chaossuper.master_engine": "Master Engine",
    "engine.chaossuper.coal": "Coal Engine",
    "engine.chaossuper.redstone": "Redstone Engine",
    "engine.chaossuper.blaze": "Blaze Engine",
    "engine.chaossuper.chaos": "Chaos Engine",
    "engine.chaossuper.master": "Master Engine",
    "engine.chaossuper.speed": "+%s%% speed while burning fuel",
    "engine.chaossuper.fuel.coal": "Burns coal, charcoal or coal blocks",
    "engine.chaossuper.fuel.redstone": "Burns redstone dust or blocks",
    "engine.chaossuper.fuel.blaze": "Burns blaze powder or rods (and keeps you fireproof)",
    "engine.chaossuper.fuel.chaos": "Burns Chaos Shards",
    "engine.chaossuper.fuel.master": "Burns Chaos Shards, or a Nether Star for ages",
    "engine.chaossuper.how": "Use on one of your bots, or on yourself as a machine, to fit it. A running engine lets a bot fly",
    "message.chaossuper.engine.fitted": "%s fitted",
    "message.chaossuper.engine.empty": "Your %s is out of fuel: running on battery",
    "message.chaossuper.engine.how": "Engines fit machines: use it on one of your bots, or while you're a machine",
    "message.chaossuper.bots.hurt": "%s is badly damaged (%s%%)! Give it iron (or put some in its inventory)",
    "message.chaossuper.bots.dry": "%s's engine is out of fuel",
    "message.chaossuper.bots.no_chest": "There's no chest or container within 16 blocks of you",
    "message.chaossuper.bots.stored": "Your bots stored %s items in the nearest container",
    "block.chaossuper.base_alarm": "Base Alarm",
    "block.chaossuper.emerald_vault": "Emerald Vault",
    "item.chaossuper.badnik_kit": "Badnik Kit",
    "item.chaossuper.badnik_kit.desc": "Right-click the ground to build a Motobug loyal to you: it attacks intruders, never you",
    "item.chaossuper.animal_capsule": "Animal Capsule",
    "item.chaossuper.animal_capsule.desc": "Right-click an animal to capture it; right-click the ground to let it out",
    "item.chaossuper.animal_capsule.full": "Animal Capsule (%s)",
    "item.chaossuper.animal_capsule.holding": "Holding: %s",
    "entity.chaossuper.loyal_badnik": "%s's Badnik",
    "message.chaossuper.alarm": "INTRUDER ALERT: %s at your base alarm (%s, %s, %s)",
    "message.chaossuper.vault.locked": "The vault is locked",
    "message.chaossuper.capsule.sends_to": "Close the lid to send the contents to %s",
    "message.chaossuper.capsule.nowhere": "There's no later time to send things to from here",
    "block.chaossuper.dash_ring": "Dash Ring",
    "block.chaossuper.rainbow_ring": "Rainbow Ring",
    "key.chaossuper.sonic_camera": "Toggle Sonic camera",
    "block.chaossuper.grind_rail": "Grind Rail",
    "block.chaossuper.spikes": "Spikes",
    "block.chaossuper.updraft_fan": "Updraft Fan",
    "message.chaossuper.act.start": "ACT START! Reach a Goal Sign (use it) to stop the clock.",
    "message.chaossuper.act.clear": "ACT CLEAR!  Time %s  |  Rings +%s  |  Rank %s",
    "block.chaossuper.rail_post": "Rail Post",
    "item.chaossuper.rail_wrench": "Rail Wrench",
    "item.chaossuper.rail_wrench.desc": "Click a Rail Post, then another, to link or unlink them. Sneak-click a post to tilt it.",
    "message.chaossuper.rail.first": "Now click the Rail Post to link it to",
    "message.chaossuper.rail.cancel": "Cancelled",
    "message.chaossuper.rail.far": "Too far: posts can link up to %s blocks apart",
    "message.chaossuper.rail.linked": "Rails linked",
    "message.chaossuper.rail.unlinked": "Rails unlinked",
    "message.chaossuper.rail.tilt": "Rail tilt: %s°",
    "message.chaossuper.time.strain": "Time strain! Your %s shattered from jumping again too soon. You had %s:%s left to wait.",
    "message.chaossuper.time.strain_next": "Time strain: wait %s minutes before your next jump, or a gem will shatter",
    "message.chaossuper.act.record": "NEW RECORD for this goal!",
    "message.chaossuper.act.best": "Record here: %s by %s",
    "block.chaossuper.prison_capsule": "Prison Capsule",
    "message.chaossuper.warp.link_loading": "The other ring is far away and still loading: click again in a moment",
    "message.chaossuper.warp.loading": "Warping... (the far side is still loading)",
    "message.chaossuper.warp.timeout": "The warp couldn't reach the far side in time",
    "message.chaossuper.mimic.become": "You are now %s",
    "message.chaossuper.mimic.drop": "You let the disguise go",
    "message.chaossuper.mimic.nothing": "Look at a player (or a zombie) to become them",
    "entity.chaossuper.mirror_double": "Mirror Double",
    "message.chaossuper.mirror_double.appear": "The Inverted Emeralds show your reflection... and it steps out. Beat yourself to unlock Mirror Super!",
    "message.chaossuper.mirror_double.beaten": "You shattered your reflection. Mirror Super is yours!",
    "message.chaossuper.ring_bag.portals_off": "Ring portals are switched off for now",
    "key.chaossuper.form_ability": "Super form ability",
    "message.chaossuper.ability.not_super": "Form abilities work while you're Super",
    "message.chaossuper.ability.cooldown": "%s ready in %s s",
    "message.chaossuper.ability.no_target": "Look at something to swap with",
    "personality.chaossuper.treasure": "Treasure Hunter",
    "personality.chaossuper.treasure.perk": "Lucky (+2 luck). Dig faster underground, and nearby diamond, emerald and gold ores sparkle for you.",
    "personality.chaossuper.windy": "Windy",
    "personality.chaossuper.windy.perk": "Ride the wind: sprinting speeds you up, sprint-jumps carry you further, and you take less fall damage.",
    "personality.chaossuper.guardian": "Guardian",
    "personality.chaossuper.guardian.perk": "Stand your ground: hold still for a second and you take far less damage. Harder to knock back.",
    "message.chaossuper.mimic.bad_name": "Names are 3-16 letters, numbers or _",
    "gui.chaossuper.mimic.title": "Who will you be?",
    "gui.chaossuper.mimic.name": "Name",
    "gui.chaossuper.mimic.random_name": "Random name",
    "gui.chaossuper.mimic.random_skin": "Random skin",
    "gui.chaossuper.mimic.become": "Become",
    "gui.chaossuper.mimic.page": "Page %s / %s",
    "item.chaossuper.warp_topaz": "Warp Topaz",
    "item.chaossuper.warp_topaz.desc": "Use: cure the Metal Virus in everything within 8 blocks. Sneak-use: warp up to 16 blocks.",
    "item.chaossuper.heart_crystal": "Heart Crystal",
    "item.chaossuper.heart_crystal.desc": "Use: heal fully and gain extra hearts (2 minute cooldown).",
    "item.chaossuper.metal_virus_sample": "Metal Virus Sample",
    "item.chaossuper.metal_virus_sample.desc": "Use on a creature or a living block to start the Metal Virus. Creative only.",
    "block.chaossuper.metal_virus_mass": "Metal Virus Mass",
    "block.chaossuper.metal_grass_block": "Metal Grass Block",
    "block.chaossuper.metal_dirt": "Metal Dirt",
    "block.chaossuper.metal_log": "Metal Log",
    "block.chaossuper.metal_leaves": "Metal Leaves",
    "block.chaossuper.metal_sprout": "Metal Sprout",
    "block.chaossuper.liquid_metal": "Liquid Metal",
    "effect.chaossuper.metal_virus": "Metal Virus",
    "entity.chaossuper.zombot": "Zombot",
    "message.chaossuper.virus.infected": "You've caught the Metal Virus! Find a Warp Topaz, or go Super, before it takes you.",
    "message.chaossuper.virus.cured": "The Metal Virus is gone.",
    "message.chaossuper.virus.super": "Your Super form burns the Metal Virus away!",
    "message.chaossuper.virus.immune": "That can't catch the Metal Virus",
    "message.chaossuper.virus.stage1": "Your limbs feel heavy... (Metal Virus stage 1)",
    "message.chaossuper.virus.stage2": "Your skin is turning to metal... (stage 2)",
    "message.chaossuper.virus.stage3": "You can barely move... (stage 3, last chance!)",
    "message.chaossuper.virus.turned": "The Metal Virus has taken you. You're a machine now.",
    "message.chaossuper.topaz.cured": "The Warp Topaz cured %s",
    "message.chaossuper.virus.evolved": "The Metal Virus has evolved! Generation %s: %s",
    "block.chaossuper.gravity_core": "Gravity Core",
    "message.chaossuper.gravity.status": "Gravity: %s, reach %s, strength %s, facing %s (use: mode, sneak-use: reach, redstone: strength, compass: direction)",
    "gravity.chaossuper.planet": "Planet",
    "gravity.chaossuper.cylinder": "Cylinder",
    "gravity.chaossuper.ring": "Ring",
    "gravity.chaossuper.cube": "Cube",
    "gravity.chaossuper.plane": "Plane",
    "gravity.chaossuper.repel": "Repel",
    "gravity.chaossuper.zero": "Zero-G",
    "message.chaossuper.space.enter": "You've left the atmosphere. Low gravity, no air: be Super, or wear a glass block on your head!",
    "message.chaossuper.space.no_air": "You can't breathe in space!",
    "item.chaossuper.grapple_gun": "Grapple Gun",
    "item.chaossuper.knights_blade": "Knight's Blade",
    "tooltip.chaossuper.ring": "Collect them! 50 lets you go Super, every new 100 earns an extra life.\nWhen you're hit, they scatter instead of you taking the full hit.",
    "tooltip.chaossuper.chaos_shard": "Crafting material for Chaos gear and gadgets.\nFound in Chaos Ore, storms and zones.",
    "tooltip.chaossuper.emerald_radar": "Use to point toward the nearest Chaos Emerald.",
    "tooltip.chaossuper.emerald_pouch": "Holds your emeralds and gems without using inventory slots.",
    "tooltip.chaossuper.ring_bag": "Stores a big pile of rings. They still count for going Super.",
    "tooltip.chaossuper.zone_compass": "Points to the nearest ChaosSuper zone.",
    "tooltip.chaossuper.rail_wrench": "Links Rail Posts into grind rails.\nUse on posts in order to bend a rail between them.",
    "tooltip.chaossuper.warp_linker": "Links two Warp Rings together.",
    "tooltip.chaossuper.sonic_guide": "The in-game guide to everything in ChaosSuper.",
    "tooltip.chaossuper.master_emerald": "Keeps the seven emeralds steady. Needed to go Hyper.",
    "tooltip.chaossuper.grapple_gun": "Use on a block up to 40 away to get pulled to it.",
    "tooltip.chaossuper.knights_blade": "Kills fill your Soul gauge.\nUse: Soul Dash. Crouch + use at 10 souls: Soul Surge.",
    "tooltip.chaossuper.inhibitor_ring": "Stops you transforming while you hold it.",
    "tooltip.chaossuper.air_shoes": "Run faster and keep your momentum.",
    "tooltip.chaossuper.chili_dog": "Food. A quick boost of speed.",
    "tooltip.chaossuper.yellow_spring": "Bounces you up. Place it on a wall to launch sideways.",
    "tooltip.chaossuper.red_spring": "A stronger spring.",
    "tooltip.chaossuper.dash_panel": "Rockets you along the way it faces.",
    "tooltip.chaossuper.dash_ring": "Fly through it to be launched the way it faces.",
    "tooltip.chaossuper.rainbow_ring": "Launches you high and far.",
    "tooltip.chaossuper.grind_rail": "A straight rail to grind on. Jump to hop off.",
    "tooltip.chaossuper.rail_post": "Link posts with the Rail Wrench for curved, sloped rails.",
    "tooltip.chaossuper.updraft_fan": "Blows you upward. A redstone signal turns it off.",
    "tooltip.chaossuper.spikes": "Hurts whatever steps on it. Watch your rings.",
    "tooltip.chaossuper.bumper": "Bounces you away hard.",
    "tooltip.chaossuper.star_post": "A checkpoint. Touch it to set your respawn point.",
    "tooltip.chaossuper.goal_sign": "The end of an act. Pass it to finish and see your time.",
    "tooltip.chaossuper.gravity_core": "Makes a gravity field you can walk around (always straight along one axis).\nUse: mode (Auto reads the blocks built round it). Crouch + use: size. Redstone: strength. Compass: facing.",
    "tooltip.chaossuper.ring_monitor": "Break it for 10 rings.",
    "tooltip.chaossuper.speed_monitor": "Break it for a burst of speed.",
    "tooltip.chaossuper.invincibility_monitor": "Break it for a short spell of invincibility.",
    "tooltip.chaossuper.life_monitor": "Break it for an extra life.",
    "tooltip.chaossuper.shield_monitor": "Break it for a shield that takes one hit.",
    "tooltip.chaossuper.flame_shield_monitor": "Break it for a flame shield: fireproof, with an air dash.",
    "tooltip.chaossuper.bubble_shield_monitor": "Break it for a bubble shield: breathe underwater, bounce.",
    "tooltip.chaossuper.lightning_shield_monitor": "Break it for a lightning shield: double jump, pulls rings.",
    "tooltip.chaossuper.warp_ring": "Link two with the Warp Linker to step between them.",
    "tooltip.chaossuper.emerald_pedestal": "Display an emerald on it.",
    "tooltip.chaossuper.prison_capsule": "Break it open to free the animals inside.",
    "block.chaossuper.star_grass": "Star Grass",
    "gravity.chaossuper.auto": "Auto",
    "tooltip.chaossuper.star_grass": "Grass that grows on whichever side is up.\nOn a planet it faces away from the core; elsewhere, the side you place it on.\nSpreads over nearby dirt.",
    "block.chaossuper.gravity_modifier": "Gravity Modifier",
    "tooltip.chaossuper.gravity_modifier": "Shapes a Gravity Core's pull. Build a line or platform of them touching the core,\nand gravity comes from every block of it equally (walk along a beam or over a flat world).",
    "gravity.chaossuper.orbit": "Orbit",
    "block.chaossuper.metal_plating": "Metal Plating",
    "block.chaossuper.metal_bricks": "Metal Bricks",
    "itemGroup.chaossuper.gear": "ChaosSuper: Gear & Items",
    "itemGroup.chaossuper.zones": "ChaosSuper: Zones & Level Blocks",
    "itemGroup.chaossuper.space": "ChaosSuper: Space & Gravity",
    "itemGroup.chaossuper.tech": "ChaosSuper: Robots & Villains",
    "itemGroup.chaossuper.more": "ChaosSuper: Time & More",
    "title.chaossuper.era.metal": "The Metal Future",
    "message.chaossuper.machine.era.metal": "the Metal Future",
    "message.chaossuper.era.locked.metal": "The Metal Future hasn't happened yet: someone has to time-travel while infected with the Metal Virus",
    "message.chaossuper.time.virus_burned": "The time warp burns the Metal Virus out of you... but you feel a trace of it slip on ahead, into the future.",
    "block.chaossuper.metal_fluid": "Fluid Metal",
    "item.chaossuper.metal_fluid_bucket": "Bucket of Fluid Metal",
    "tooltip.chaossuper.metal_fluid_bucket": "Water the Metal Virus got into. Flows slowly,\ninfects whatever wades in, and spreads the virus to what it touches.",
    "message.chaossuper.virus.metaloid": "You've become a Metaloid: all metal, through and through. Only a Super's burn or a Warp Topaz can bring you back.",
    "block.chaossuper.metal_shell": "Metal Shell",
    "key.chaossuper.time_back": "Time jump: one era back",
    "key.chaossuper.time_forward": "Time jump: one era forward",
    "message.chaossuper.time.one_step": "%s is too far: you can only jump one step along the timeline (see the Timeline page, Y)",
    "message.chaossuper.time.arrived.flooded": "The Flooded Future: the ice melted and the seas rose",
    "message.chaossuper.time.arrived.crystal": "The Crystal Future: Chaos energy crystallised over everything",
    "message.chaossuper.time.arrived.volcanic": "The Volcanic Past: a world on fire",
    "message.chaossuper.time.arrived.kingdom": "The Golden Age Past: villages everywhere, in their prime",
    "message.chaossuper.machine.era.flooded": "the Flooded Future",
    "message.chaossuper.machine.era.crystal": "the Crystal Future",
    "message.chaossuper.machine.era.volcanic": "the Volcanic Past",
    "message.chaossuper.machine.era.kingdom": "the Golden Age Past",
    "message.chaossuper.era.locked.flooded": "The Flooded Future comes after the ice age: someone has to reach the Frozen Future first",
    "message.chaossuper.era.locked.crystal": "Not enough Chaos energy has built up for the Crystal Future yet (Super transformations: %s/%s)",
    "message.chaossuper.era.locked.volcanic": "The Volcanic Past isn't burning yet: pour lava in the Primordial Era or the Past (%s/%s)",
    "message.chaossuper.era.locked.kingdom": "The Golden Age hasn't begun: trade with villagers in the Past (%s/%s)",
    "message.chaossuper.era.ice": "The ice age draws closer (%s/%s)",
    "message.chaossuper.capsule.sent.past": "Sealed! The contents will be waiting here in the Past... ages older.",
    "message.chaossuper.capsule.blocked.past": "Something stands in this spot in the Past: the capsule wouldn't survive.",
    "message.chaossuper.capsule.full.past": "The capsule in the Past is full: some things stayed behind.",
    "message.chaossuper.machine.era.jungle": "the Overgrown Future",
    "message.chaossuper.timeline.locked": "The Overgrown Future isn't reachable yet: grow trees and breed animals in the Past to restore the timeline (%s/%s)",
    "message.chaossuper.timeline.shift": "The timeline shifts toward a greener Future (%s/%s)",
    "message.chaossuper.timeline.restored": "The timeline has been restored! The Overgrown Future can now be reached.",
    "message.chaossuper.theft.stole": "You snatched %s from %s!",
    "message.chaossuper.theft.lost": "%s stole your %s!",
    "message.chaossuper.theft.granted": "You can now steal Chaos Emeralds and Time Stones: hit a player to snatch one.",
    "message.chaossuper.theft.revoked": "You can no longer steal stones.",
    "block.chaossuper.chaos_plating": "Chaos Plating",
    "block.chaossuper.chaos_plating_door": "Chaos Plating Door",
    "block.chaossuper.time_core": "Time Core",
    "message.chaossuper.machine.target": "Time Core set for: %s (sneak + right-click or a redstone pulse to launch)",
    "message.chaossuper.machine.era.past": "the Past",
    "message.chaossuper.machine.era.present": "the Present",
    "message.chaossuper.machine.era.future": "the Future",
    "message.chaossuper.machine.unsealed": "The time machine isn't sealed: it needs a closed box of Chaos Plating (and doors) around the Time Core",
    "message.chaossuper.machine.wrong_world": "Time only flows here in the Overworld, the Past and the Future",
    "message.chaossuper.machine.arrived": "The time machine has landed in %s",
    "jei.chaossuper.aging": "Aging (Time Capsule)",
    "jei.chaossuper.aging.note": "Past → Present, Present → Future",
    "jei.chaossuper.aging.chance": "One possible outcome (down to chance)",
    "message.chaossuper.capsule.sent.present": "Sealed! The contents will be waiting here in the Present... a little older.",
    "message.chaossuper.capsule.sent.future": "Sealed! The contents will be waiting here in the Future... a lot older.",
    "message.chaossuper.capsule.blocked.present": "Something stands in this spot in the Present: the capsule wouldn't survive.",
    "message.chaossuper.capsule.blocked.future": "Something stands in this spot in the Future: the capsule wouldn't survive.",
    "message.chaossuper.capsule.full.present": "The capsule in the Present is full: some things stayed behind.",
    "message.chaossuper.capsule.full.future": "The capsule in the Future is full: some things stayed behind.",
    "item.chaossuper.aged.aged": "Aged %s",
    "item.chaossuper.aged.timeless": "Timeless %s",
    "item.chaossuper.aged.vintage": "Vintage %s",
    "item.chaossuper.aged.cracked": "Cracked %s",
    "item.chaossuper.aged.weathered": "Weathered %s",
    "item.chaossuper.aged.worn": "Worn %s",
    "lore.chaossuper.aged.aged": "Tarnished by the ages: weaker, but broken in and far sturdier",
    "lore.chaossuper.aged.timeless": "Gold doesn't tarnish: as good as new, and built to last",
    "lore.chaossuper.aged.vintage": "Old, well kept and a little sturdier",
    "lore.chaossuper.aged.cracked": "Dried and cracked with age: it won't last much longer",
    "lore.chaossuper.aged.weathered": "Worn smooth: a little slower, a lot sturdier",
    "lore.chaossuper.aged.worn": "Worn by time, but still holding up",
    "message.chaossuper.time.crop": "Your crop went wild: it's ripe in the Present!",
    "message.chaossuper.time.named": "That name will be carried down the ages: look for a descendant in the Present.",
    "entity.chaossuper.descendant": "%s %s",
    "message.chaossuper.time.stone_found": "A Time Stone, buried in the ore!",
    "message.chaossuper.time.stones_flung": "Your Time Stones were flung back into the Present (around %s, %s, %s). You're stranded!",
    "message.chaossuper.time.stranded": "You have no Time Stone: you're stranded in this time!",
    "message.chaossuper.time.stranded_bar.past": "Stranded in the Past: find a Time Stone (try emerald ore), or wait for a friend",
    "message.chaossuper.time.stranded_bar.future": "Stranded in the Future: find a Time Stone (try time capsules in the ruins), or wait for a friend",
    "message.chaossuper.time.stranded_wake": "You wake up still stranded in this time.",
    "message.chaossuper.time.unstranded": "A Time Stone! You can travel through time again.",
    "key.chaossuper.machine_menu": "Machine menu (jump to any of your bodies)",
    "screen.chaossuper.bodies": "Machine Menu",
    "screen.chaossuper.bodies.current": "In body: %s. Pick a body to jump into it.",
    "screen.chaossuper.bodies.projection": "Projection. Pick a body to jump into it.",
    "screen.chaossuper.bodies.none": "You don't own any bodies yet. Build a bot at the Robot Workshop.",
    "message.chaossuper.bodies.waking": "Waking up a far body...",
    "message.chaossuper.bodies.lost": "That body is gone (destroyed or taken).",
    "message.chaossuper.time.ripple": "Your sapling took root: it has grown into a tree in the Present!",
    "message.chaossuper.time.ripple_blocked": "Your sapling can't take root in the Present here (something's in the way).",
})
