# ChaosSuper

Super Sonic for Minecraft **1.21.1** (Fabric). Collect the seven **Chaos Emeralds** or the **Master Emerald**, then go
**Super**. You get a golden aura, Sonic-style flight and running, near-infinite health and damage, and **Chaos Control**.
With fewer emeralds you can still go **Hyper**, but it's much weaker and gets stronger with every emerald you carry.

**Needs:** Fabric Loader 0.16.5+, Fabric API, Java 21.
**Optional:** [DeltaItems](https://github.com/MyloTheMaker/DeltaItems), Soulbound: Turnbattle. ChaosSuper adds compat
for both but doesn't need either.
**Download:** the jar from the [latest release](https://github.com/MyloTheMaker/ChaosSuper/releases/tag/latest).
Put it on the server and on every client.

## Getting the emeralds

- **Chaos Ore** (and Deepslate Chaos Ore) is found underground in the Overworld. It also generates in modded dimensions:
  DeltaItems' Dark World stones (Cliffs, Dark Expanse...) count as host rock. Mine it for **Chaos Shards**
  (Fortune works, iron pickaxe or better).
- **Chaos Emerald** = 4 Chaos Shards + 4 dye of its colour around a vanilla emerald. There are seven: green, red, blue,
  yellow, cyan (light blue dye), purple and white.
- **Master Emerald** = 8 Blocks of Chaos Crystal (9 shards each) around a Block of Emerald.
- **Rings**: 1 gold nugget makes 20 rings. Ring Monitors drop 8-12 when broken. With DeltaItems installed, 1 Dark Dollar
  makes 10 rings.

## Going Super (H)

| Form | Needs | Power |
|---|---|---|
| **Super** | all 7 Chaos Emeralds **or** the Master Emerald, plus 50 rings | full |
| **Hyper** | 1-6 emeralds plus 25 rings | 8%-50%, scaling with how many emeralds you carry |

The same key transforms (Super if you qualify, otherwise Hyper) and reverts. Transforming plays an animation: the
emeralds spiral around you, then there's a flash and a burst. **Super burns one ring a second** (Hyper is slower), and
when the rings run out, you change back. If you pick up more emeralds while Hyper, it gets stronger right away, and
once you have all seven it becomes Super.

**While Super:**
- **Flight** (you come out of the transformation already flying; double-tap jump to take off again), Sonic-style: you fly where you look, build up speed and glide to a stop. **Sprint to boost.**
- **Running**: speed builds the longer you run, carries through jumps, and lets you **run across water**. Higher step
  height lets you run up hills.
- **Near-infinite health**: no damage by default (the void and /kill still work), plus no fall damage, fire, drowning,
  hunger or bad effects.
- **Huge damage**: x5 damage and +20 attack damage, plus faster attacks, faster mining and longer reach.
- **Ramming**: hitting mobs at speed damages them. Above 40 m/s you set off a sonic boom.
- A gold-tinted skin and an energy aura that everyone sees. Hyper cycles through the rainbow instead.

## Abilities

- **Chaos Control (Z)** works while Super, or just by holding one Chaos Emerald. Pick the mode in the menu:
  - **Time stop**: everything nearby freezes in mid-air (mobs, players and projectiles). Other Super players keep moving.
  - **Warp**: teleport to where you're looking.
- **Chaos Blast (sneak + Z)**: a big damaging shockwave. Super/Hyper only, costs rings.
- **Homing Attack (B)**: lock on to the nearest creature you're looking at and slam into it. With no target, it's an
  air dash.

## The menu (J)

It shows your emeralds, rings and form, and has these tabs:
- **Look**: aura, gold skin, Hyper rainbow, emerald orbit, screen flash, time-stop tint, aura opacity.
- **HUD**: ring counter, emerald tracker, cooldown bars, which corner.
- **Controls**: Sonic flight or creative flight, Sonic running, water running, your own speed cap, turn response,
  keybinds.
- **Abilities**: Chaos Control mode, plus buttons to use the abilities.
- **Server (op)**: every gameplay setting, including ring costs and drain, power, damage, speeds, Hyper scaling,
  Chaos Control, homing, blast and ore. Changes apply live. You can also change them with
  `/chaossuper config <key> <value>` or in `config/chaossuper.json`.

## Blocks

- **Master Emerald Shrine**: Shrine Stone, Bricks, Cracked, Chiseled, Tiles, Pillar, Stairs, Slab and Wall.
- **Emerald Pedestal**: set a Chaos Emerald on it to display it.
- Block of Chaos Crystal.
- **Green Hill**: Checkered Soil (dark and light) and Checkered Tiles.
- **Yellow and Red Springs**, a **Dash Panel**, a **Ring Monitor** and a spinning **Goal Sign**.

## Commands

- `/chaossuper status`
- `/chaossuper super|hyper|revert [players]` (op)
- `/chaossuper emeralds [players]` (op)
- `/chaossuper config [key [value]] | reload` (op)

## Compat (all optional)

- **Soulbound: Turnbattle**: you can't stay Super during a turn-based battle. You change back when one starts, and you
  can't transform during one. Rings drain half as fast in a Dark World.
- **DeltaItems**: Chaos Ore generates in its Dark World stones. Its dimensions count as Dark Worlds for the ring bonus.
  Dark Dollars can be crafted into rings.

## Building

GitHub Actions builds every push to `main` and publishes the jar as the `latest` release. To regenerate the assets, run
`python3 tools/gen_data.py` (JSON) and `python3 tools/make_textures.py` (textures).
