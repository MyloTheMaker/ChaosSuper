# ChaosSuper

> **Super Sonic for Minecraft.** Collect the Chaos Emeralds and go Super: Hyper, Master, Burning, Dark, Omega, Neo, TRUE
> and more. Fly and run like Sonic, use Chaos Control, and take on a personality. Swing Amy's hammer, climb with
> Knuckles' claws, smash Badniks, warp through rings, shred on a snowboard, and explore emerald ruins and a floating Sky Sanctuary for treasure. Almost everything can be
> configured in-game. See [CHANGELOG.md](CHANGELOG.md) for what's new.

Super Sonic for Minecraft **1.21.1** (Fabric). Collect the seven **Chaos Emeralds** or the **Master Emerald**, then go
**Super**. You get a golden aura, Sonic-style flight and running, near-infinite health and damage, and **Chaos Control**.
With fewer emeralds you can still go **Hyper**, but it's much weaker and gets stronger with every emerald you carry.

**Needs:** Fabric Loader 0.16.5+, Fabric API, Java 21.
**Optional:** [DeltaItems](https://github.com/MyloTheMaker/DeltaItems), Soulbound: Turnbattle. ChaosSuper adds compat
for both but doesn't need either.
**Download:** the jar from the [latest release](https://github.com/MyloTheMaker/ChaosSuper/releases/latest). Each
release's notes list its changes and the jar's SHA-256, so you can check your download.
Put it on the server and on every client.

## Gems

### Chaos Emeralds and Dark Chaos Emeralds

There are two sets of seven (green, red, blue, yellow, cyan, purple, white):

- **Chaos Emeralds** (ids `green_chaos_emerald`...): the hexagon sprites.
- **Dark Chaos Emeralds** (ids `dark_green_chaos_emerald`...): the same gems, drained to a deep violet-black.

In 3D (in your hand, on the ground, in item frames, on pedestals and in the transformation orbit) every Chaos and
Dark Chaos Emerald is the **brilliant-cut gem from `Emerald.bbmodel`**: a 12-sided stone with a flat table, a ring of
crown facets and a pointed pavilion. Each facet takes a colour from that emerald's own sprite. Inventories and the HUD
show the 2D sprite. Every gem has a shine that sweeps across it every few seconds.

- **Chaos Ore** (and Deepslate Chaos Ore) is found underground in the Overworld. It also generates in modded
  dimensions, including DeltaItems' Dark World stones. Mine it with an iron pickaxe or better for **Chaos Shards**
  (Fortune works).
- **Chaos Emerald** = 4 Chaos Shards + 4 dye of its colour around a vanilla emerald.
- **Dark Chaos Emerald** = a Chaos Emerald of that colour + 4 crying obsidian + 4 ink sacs.
- **Fractured Emerald**: all seven of a set, crafted together. There are two: **Fractured Chaos Emerald** and
  **Fractured Dark Chaos Emerald**.
- **Master Emerald** = 8 Blocks of Chaos Crystal (9 shards each) around a Block of Emerald. It's the same brilliant cut,
  much bigger. Placed, it stands on its point, about 1.5 blocks across.
- **Rings**: 1 gold nugget makes 20 rings. Ring Monitors drop 8–12. With DeltaItems, 1 Dark Dollar makes 10.

Chaos and Dark Chaos Emeralds count together toward the seven for Super (`forms.allowMixedSets`).

### Artifacts

| Artifact | Recipe | What it does |
|---|---|---|
| **Sol Emeralds** (7) | a Chaos Emerald of that colour + 4 blaze powder + 4 magma cream | all seven unlock **Burning Super** |
| **Time Stones** (7) | a Chaos Emerald of that colour + 4 clocks + 4 amethyst shards | with all seven, time stops last 2× as long and recharge 2× faster, and you unlock **Time Warp** (rewind yourself 5 seconds, including position and health) |
| **Phantom Ruby** | a red Chaos Emerald + 4 echo shards + 4 Chaos Shards | **Phantom**: monsters nearby turn on each other and glow, and you turn invisible |

## Forms (H)

You get the strongest form your inventory allows. Every form burns rings, and as you gain or lose gems your form
changes to match.

| Form | Needs | Power | Extras |
|---|---|---|---|
| **Hyper** | 1–6 Chaos Emeralds, 25 rings | 8–50% | rainbow aura |
| **Super** | all 7 Chaos Emeralds (Chaos and Dark can mix), 50 rings | 100% | gold |
| **Burning Super** | all 7 Sol Emeralds, 50 rings | 125% | everything you hit catches fire; fire and lava can't hurt you |
| **Master Super** | the Master Emerald, 50 rings | 150% | green aura |
| **Dark Super** | all 7 Dark Chaos Emeralds, 50 rings | 130% | its own aura: dark-tinted skin, a flickering shell of black smoke, a violet crackle and black lightning |
| **Neo** | Copycats only, once unlocked (see Personalities); **no emeralds needed**, 70 rings | 100% | burns rings **7× as fast**; every Chaos Emerald colour you carry cuts that by one step (to normal speed at six) |
| **OMEGA** | both Fractured Emeralds, 100 rings | **1000%** | everything above, plus 2 rings a second and a longer transformation |
| **TRUE Super** | Super, Burning, Omega **and** Dark all available at once (7 Chaos, 7 Sol, 7 Dark Chaos and both Fractured Emeralds), 200 rings | **2000%** | **all four forms in one**: Burning's fire, Dark's aura and black lightning, Omega's power (Chaos Control included); an aura that cycles through all their colours, a huge transformation and about 3.3 rings a second |

### True Chaos Emeralds

The creative-only **True Chaos Emeralds** are **10× as good** as normal ones. Super, Hyper and TRUE Super power
scale with the share of your Chaos Emeralds that are True, and so does how long your rings last. All seven True gives
10× the power and rings that last 10× as long; one True emerald alone in Hyper is 10× that Hyper. They never burn
out. `forms.trueEmeraldMultiplier` sets the multiplier.

### Emerald power

Chaos, Sol and Fractured Emeralds hold a charge. While they keep you transformed they spend it: each gem a form uses
drains together, and a full gem lasts about **20 minutes** of transformation (TRUE Super burns twice as fast). Spare
gems of the same colour wait their turn. A gem with nothing left is **burned out**: it doesn't count until it's
recharged to at least a quarter of its power, so you'll drop to Hyper or revert. Its item bar and the HUD's emerald row show how much is left.

Recharging:
- **Resting**: gems in your inventory recover while you're not transformed (full in about 30 minutes).
- **Emerald Pedestal**: set a gem on one and it's full again in about 3 minutes.
- **Master Emerald**: everything recharges 6× faster near a placed Master Emerald (pedestals within 8 blocks, you
  within 4). Standing on it still powers you up for free.

The Master Emerald never runs dry, and Neo uses no emeralds. Settings are under `forms`: `emeraldCharge`,
`emeraldPowerMinutes`, `emeraldRechargeMinutes`, `pedestalRechargeMinutes` and `masterRechargeMultiplier`.
`/chaossuper charge <players> <percent>` sets it.

### Hyper abilities

In **Hyper** each Chaos Emerald colour you carry gives its own ability, so even one emerald is worth something:

| Colour | Ability |
|---|---|
| Green | Life: Regeneration, and plants around you grow |
| Red | Power: Strength, and your hits set things on fire |
| Blue | Water: Water Breathing, Dolphin's Grace, Conduit Power |
| Yellow | Speed: Speed II, Haste II |
| Cyan | Wind: Jump Boost III |
| Purple | Chaos sense: Night Vision, and hostile mobs within 20 blocks glow |
| White | Protection: Resistance II, Fire Resistance |

`forms.hyperColorAbilities` turns this off.

### The form wheel and merged forms

When you press H and more than one form is open to you, a **form wheel** pops up. It shows every form your own gems
allow, plus **team** versions when other players are nearby. Click a form (or press its number) to become it. The form
you pick sticks: it won't auto-switch to your strongest one while you're transformed. With only one option, H
transforms you straight away.

**Merging:** right-click any two forms (both solo, or both team), then click **MERGE** in the centre (or press Enter).
You become both at once, for example **Dark + Burning**:

- **Power:** the two powers added together (`forms.mergePowerMultiplier`).
- **Rings:** both forms burn rings at the same time.
- **Extras:** you get both forms' perks, so Dark + Burning has the black-smoke aura and sets things on fire.
- **Aura:** alternates between the two colours.

### Team Super

Team transformations work for **any form your group's combined gems allow**: Super, Hyper, Dark, Burning, Master,
Omega, or a merge of two. If players are within **10 blocks**, the form wheel offers team versions. Pick one and
everyone there is invited. If your group's gems allow only a single team form and nothing solo, the invite goes out
straight away. They join by pressing their own Super key or clicking **[Join]** in chat,
within 10 seconds. Everyone who joins transforms together. Beams of light link each player to the centre of the group
while the seven emeralds gather overhead, circling wide, then tightening and climbing, until a burst finishes the
transformation. The team keeps its form as long as everyone stays within 24 blocks of the group and you still hold the
gems for it between you. Neo is personal, so it can't be a team form. Each member needs 20 rings and burns their own. All of this can be changed under `forms.team*`.

### True Chaos Emeralds

Creative-only Chaos Emeralds: they're never craftable and only come from the creative tab or
`/chaossuper emeralds <player> true`. They have a glowing white-gold outline. Each one counts as a Chaos Emerald.
Every copy gets its own identity, and the **whole server is told in chat**:

- when someone first picks one up,
- whenever it changes hands,
- whenever it's placed on or taken from an Emerald Pedestal (with coordinates, which you can turn off in
  `trueEmeralds.coordinates`).

**While transformed:**
- **Flight**, Sonic-style: you fly where you look, build up speed and glide to a stop. **Sprint to boost.**
- **Running**: speed builds the longer you run, carries through jumps, and lets you run across water. It has real
  momentum: let go and you skid to a stop (sneak to brake harder), turns get wider the faster you go, and reversing at
  speed digs in and skids first.
- **Skidding** has its own pose (leaning back, lead foot planted, arms out) that everyone sees, with dust and sound.
  Ordinary players get momentum too (at their normal speed): sprint and let go and you slide to a stop. It's on by
  default and can be turned off with "Momentum for all" in the Chaos menu.
- **Damage**: none by default (the void and /kill still work). No fall damage, fire, drowning, hunger or bad effects.
- **Huge damage**: dealt damage scales with power, plus faster attacks, faster mining, longer reach and ramming.
  Movement scales only up to 2× power, so Omega is still controllable.

## Animations

- **Flight** blends with your speed:
  - a hover with loose arms and a bent knee,
  - the classic one-arm-forward cruise,
  - a boost with both arms swept back.

  Your whole body leans into the direction you're flying.
- **Running fast**: arms swept back, legs a blur, a forward lean.
- **Transformation**: you curl up while the gems spiral in and you spin faster and faster, then burst open. The orbit
  shows Sol Emeralds for Burning and Fractured Emeralds for Omega.
- **Abilities**:
  - Chaos Control raises an emerald overhead.
  - Chaos Blast curls up, then explodes outward.
  - The homing attack is a spinning ball.
  - Warp, Time Warp and Phantom are a two-handed cast.
  - Reverting flings your arms up as the gems burst away from you and streak up into the sky, then you slump.
- **Gems**:
  - Gems on **Emerald Pedestals** float, bob and turn (any gem works, including the Master Emerald).
  - Every gem has a shine sweep.
  - The ring spins, the dash panel's arrows scroll, the monitor's ring spins, and the Master Emerald block pulses.
- **3D gems**: inventories show the 2D sprite. In your hand, on the ground, in frames and on pedestals, every Chaos
  and Dark Chaos Emerald is the `Emerald.bbmodel` brilliant cut. Other gems (Sol Emeralds, Time Stones, the Phantom
  Ruby and the Fractured Emeralds) are 3D models shaped from their own sprites. The menu option "Brilliant gems" puts
  those on the brilliant cut too.

## Abilities

- **Chaos Control (Z)** works while transformed, or just by holding any gem. Pick its mode in the menu:
  - **Time stop**
  - **Warp**
  - **Time Warp** (needs the Time Stones or Omega)
  - **Phantom** (needs the Phantom Ruby)
- **Chaos Blast (sneak + Z)**
- **Homing Attack (B)**

## Personalities

Every player can have a personality: a small, always-on taste of a Super gimmick. Use the **Personality Quiz** (a book
you get on first join, or craft from a book, a Chaos Shard and a feather). It asks eight questions and gives you the
personality that fits. Ops can skip the quiz and pick one directly from the same screen, or use
`/chaossuper personality set <player> <id>`.

| Personality | Perk |
|---|---|
| **Speedy** | +10% speed and Sonic-style momentum running, a weaker taste of Super (strength in `personality.speedyStrength`). Speedy players have their **own run animation** everyone can see: arms whipped back and chin up past a sprint, legs blurring into a figure-eight peel-out flat out, and a **spin jump** when they jump at speed |
| **Clever** | jump again in midair and hold to fly for ~3 s, Tails-style (a stamina bar shows); half fall damage |
| **Tough** | +2 attack damage, +40% mining speed, jump again in midair to glide like Knuckles |
| **Edgy** | Chaos Warp (16 blocks) with no emerald, and all Chaos Control recharges 25% faster |
| **Kind** | slowly heals every player near you; your hits knock back harder |
| **Fiery** | fire and lava can't hurt you; your hits set things alight |
| **Psychic** | items float to you from 7 blocks away; sneak in midair to drift down |
| **Sly** | sneak and stand still for 2 s to turn invisible; +1 luck |
| **Easygoing** | slower hunger, hold your breath twice as long, +1 luck |
| **Mechanical** | +2 armor, never drown, poison and wither don't take |
| **Copycat** | **senses** transformed players and anyone carrying emeralds within 48 blocks (a chat alert, at most once a minute per player). Biocopying someone **while they're transformed** unlocks **Neo** for good. **Can't use Chaos Control.** Instead the Chaos Control key **scans the biodata** of whoever you're looking at and copies their personality for 3 minutes (20 s cooldown). It works on mobs too: a fox is Sly, a blaze is Fiery, an iron golem is Tough, and so on. |
| **Acrobatic** | jump again in midair for a flipping double jump; half fall damage |
| **Noble** | +2 hearts; players near you take less damage |
| **Reckless** | Strength and Speed while below half health; your hits knock harder |
| **Cheerful** | Jump Boost all the time, +1 luck, and a happy jump |

Each movement perk has its own animation: Clever's flight, Tough's flat glide, Psychic's float down, Acrobatic's
flip and Cheerful's jump.

Server settings are in the menu's Server tab under `personality`. They cover whether the system is on, the free quiz
on join, retakes, whether everyone can pick directly, Speedy's strength, the Copycat's scan range, copy length and
cooldown, mob scanning, and Edgy's warp range and recharge.

## Your own sounds

Put sound files in the repo's `bundled_sounds/` folder, named after the slot they replace (for example
`spring.wav`). They're packed into the mod when it's built; see `bundled_sounds/README.md` for the slots.

## Building it yourself

- **One click:** on GitHub, open the **Actions** tab, pick **Build the mod (no release)**, press **Run workflow**
  (choose a branch, or type a tag or commit), and download the jar from the run's **Artifacts** when it finishes
  (about 3 minutes). Nothing is published.
- **Releases:** every push to `main` builds and publishes the numbered release from `gradle.properties` and
  `CHANGELOG.md`, and runs the server and in-game tests. The **build** workflow can also be run by hand from the
  Actions tab.
- **Locally:** `gradle build` (Java 21); the jar ends up in `build/libs/`.

## Figura (and other scripts)

While you're transformed you have the status effect **`chaossuper:super_form`**. Its amplifier is the form:

| Amplifier | Form |
|---|---|
| 0 | Super |
| 1 | Hyper |
| 2 | Master |
| 3 | Burning |
| 4 | Omega |
| 5 | Dark Super |
| 6 | Neo |
| 7 | TRUE Super |

When two forms are merged you also have the hidden **`chaossuper:merged_form`**. Its amplifier is the second form
(same numbers).

During the transformation animation you have **`chaossuper:transforming`** (same amplifiers). You always have the hidden
**`chaossuper:personality`**: 0 Speedy, 1 Clever, 2 Tough, 3 Edgy, 4 Kind, 5 Fiery, 6 Psychic, 7 Sly, 8 Easygoing,
9 Mechanical, 10 Copycat. A Copycat shows the personality it is copying. A ready-made avatar is in
[`extras/figura`](extras/figura). Status effects are only
visible to the player who has them, so in Figura, read it on the host and ping it to everyone:

```lua
local FORMS = {[0] = "super", "hyper", "master", "burning", "omega"}
local current = "none"
function events.tick()
  if not host:isHost() then return end
  local form = "none"
  for _, e in ipairs(player:getStatusEffects()) do
    if e.name == "effect.chaossuper.super_form" then form = FORMS[e.amplifier] or "super" end
  end
  if form ~= current then current = form; pings.chaosForm(form) end
end
function pings.chaosForm(form)
  -- e.g. show golden quills: models.model.SuperQuills:setVisible(form ~= "none")
end
```

## Soulbound: Turnbattle

Being transformed now makes you **stronger in turn-based battles**. Each 1.0 of form power adds:

- +25 Offense
- +20 Defense
- +25 Magic
- +20 Vitality (more max HP)
- +10 IQ
- +5 Luck

Turnbattle's stat caps rise with your power, so the boost isn't wasted. Super adds those amounts once, Master 1.5×,
and Omega 10×. Rings don't drain during a battle. The numbers are in the menu's Server tab under `compat`. Rings still
drain half as fast in a Dark World.

## The menu (J)

It shows your emeralds, rings and form, and has these tabs:
- **Look**: aura, gold skin, Hyper rainbow, emerald orbit, screen flash, time-stop tint, aura opacity, Super poses,
  flight lean, and brilliant 3D gems for every set.
- **HUD**: ring counter, emerald tracker, cooldown bars, which corner.
- **Controls**: Sonic flight or creative flight, Sonic running, water running, your own speed cap, turn response,
  keybinds.
- **Abilities**: Chaos Control mode, plus buttons to use the abilities.
- **Server (op)**: every gameplay setting, including ring costs and drain, power, damage, speeds, Hyper scaling,
  Chaos Control, homing, blast and ore. Changes apply live. You can also change them with
  `/chaossuper config <key> <value>` or in `config/chaossuper.json`.

## Sonic world

### Warp Rings

Place a **Warp Ring** (gold, an Eye of Ender and a Chaos Shard). A giant golden ring stands over it, facing you. Use
a **Warp Linker** on one ring, then on another, and they're a pair, even across dimensions. Sneak-use a ring to
unlink it. Breaking a ring unlinks its partner.

Anything that passes through a linked ring (players, mobs, dropped items, arrows) comes out of the other one. It
keeps its speed and exits on the matching side. A linked ring fills with a shimmering portal and a **projection of the
other side**: a hologram of the blocks around the partner ring, turned to match and shrunk to fit inside the ring. You
see the side you'd come out on, so it changes as you walk around the ring.

### Snowboard

Craft one (planks and slime balls) and **hold it in your main hand to ride**; switch items to step off. It picks up
speed downhill, fastest on snow and ice, and hops up 1-block bumps. Look where you want to go, hold forward to push off,
back or sneak to brake, and jump to catch air. You ride crouched and sideways with your arms out, lean into turns,
grab the board in the air, spin a 360 on big jumps and absorb the landing. You take **no fall damage** while riding
(or for a moment after stepping off); `gear.snowboardNoFallDamage` turns that off.

### Item monitors, Star Posts and rings

- **Monitors**: break one for its power-up. **Speed Shoes** give Speed III for 20 s. **Shield** gives absorption.
  **Invincibility** gives 15 s of near-immunity. A **1-Up** cancels your next death within 20 minutes. The Ring
  Monitor still gives rings. Craft them from a Ring Monitor; only Silk Touch keeps the monitor itself.
- **Star Post**: touch it (use it) to make it your checkpoint. The lamp turns from blue to red.
- **Ring Pickups**: floating, spinning rings for building levels. Run through one to collect it.
- **Ring loss**: get hit while you're not transformed and up to 20 of your rings burst out in two circles, and the hit
  does half damage. Grab them back before they blink out (8 s). **Toggle it with `sonic.ringLoss`** (menu → Server →
  `sonic`, or `/chaossuper config sonic.ringLoss false`). The amount, damage reduction, time and whether other
  players' hits count are all settings too.

### Fake Chaos Emeralds

An emerald, a dye and some redstone make a **Fake Chaos Emerald**. It looks, reads and renders exactly like the real
thing, but it never counts toward any form. Try to transform while carrying one and it blows up in your hands
(`sonic.fakeEmeraldsExplode`, or set it to just fizzle). A Copycat's biodata scan exposes everyone's fakes. Once
exposed, a fake is named as one. Shrine chests hide them alongside the real thing.

### Speed effects

Menu → **Effects**. These are worked out on each player's own screen for everyone they can see, so they add no
network traffic:

- **Wind:** streaks of wind flow off anyone moving fast, dust kicks up behind runners, and you hear the wind rise
  with your speed.
- **Speed lines:** anime-style lines at the edges of your screen at top speed (first person).
- **Sonic boom:** breaking into top speed sets off a shockwave ring, a cone of cloud and a boom.
- **Landing impacts:** hard landings send out a ground shockwave, fling dirt from the block you hit and shake the
  camera (a little for anyone nearby too). Super landings hit harder. Dropping into water throws up a splash column.
- **Water blast:** race across water, or just above it, and the water is blown aside. You get walls of spray in a V
  out to both sides, a rooster tail behind, mist over the trench, wake rings and rushing water. The faster and lower
  you are, the harder it goes.

Each can be switched off, as can camera shake and the effect sounds.

### Sonic gear

- **Piko Piko Hammer** (Amy): heavy hits that send things flying. Hold use to wind up, then let go to slam a shockwave
  that hurts and throws back everything around you (bigger the longer the wind-up). Sneak as you let go for a
  **Hammer Jump**.
- **Shovel Claws** (Knuckles): one tool for everything a pickaxe or shovel digs. Walk into a wall to **climb** it
  (sneak to hang on), and hold jump while falling to **glide**.
- **Air Shoes** (Shadow): +35% speed, half-block step-up and no fall damage. Jump again in mid-air to **air-dash**;
  hold jump while falling to **hover** on their jets.
- **Inhibitor Ring** (Shadow): use it to throw a **Chaos Spear** that strikes the first thing in your line of sight.
  It costs 2 rings, and is free and twice as strong while Super.
- **Dummy Ring Bomb** (Tails): looks just like a ring; throw it and it explodes on impact (no block damage unless you
  turn on `gear.ringBombBreaksBlocks`).

### Chaos Shard tools and armor

A full set of tools and armor crafted from Chaos Shards: netherite, recoloured chaos-teal, between diamond and
netherite in strength. (The textures are made from the game's netherite textures when the mod is built, so none of
Mojang's textures are stored in the repo.) They **mend themselves while
you're Super**. Wearing the **full armor set** means:

- Super burns rings half as fast (`gear.chaosArmorDrainMultiplier`).
- Rings don't scatter when you're hit.
- You move 10% faster, and the ring magnet's range is doubled.

### Finding structures

The **Zone Compass** (a compass, two maps and two Chaos Shards) points to the nearest ChaosSuper zone (any of the
structures below) that **hasn't been looted yet**:

- Use it to search; the needle swings there, and you're told how far away it is and in which direction.
- Sneak-use to choose what to look for: any zone, or one kind.
- A zone counts as looted once someone opens or breaks its chest, takes the emerald off its pedestal, or mines its
  Master Emerald. The world remembers that, so the compass moves on,
  and tells you when the zone you were heading to has been cleared.
- `/chaossuper zone` does the same search.
- Every zone's chest may hold another compass.

### Quality of life

- **Emerald Pouch**: one slot for all your gems. **Use** it to open it: six rows of gem slots (gems only) and,
  beside them, a checklist of every set (Chaos, Dark, Sol, Time Stones, Fractured, Master, Ruby). Gems you have are
  lit, missing ones are dimmed, spent ones show a power bar and burned-out ones are tinted red. **Sneak-use** sweeps
  every gem in your inventory into it. Gems inside still count for transforming. True Chaos Emeralds stay out, since they're tracked by who holds them.
- **Ring magnet**: loose rings within 3.5 blocks fly to you, doubled while Super or in Chaos armor. Rings knocked out
  of you by a hit don't fly back by themselves.
- **Keep your gems on death** (`gear.keepEmeraldsOnDeath`, on by default): your Chaos Emeralds, other gems and pouch
  come back when you respawn.
- **ChaosSuper Field Guide**: a page on every part of the mod. New players are given one (`gear.giveGuideOnJoin`),
  or craft one from a book and a ring.

### Custom skins for every form

Menu → Look → **Form skins...** Put 64x64 skin PNGs in `config/chaossuper/skins/` (there's an **Open skins folder**
button), pick one for any of Super, Hyper, Master, Burning, Omega, Dark and Neo, choose classic or slim arms, and
press **Apply**. The skin uploads to the server, which keeps it with the world and hands it to everyone. When you
transform you change skin in the flash halfway through, and change back when you revert. Merged forms use the first
form's skin (or the second's if the first has none).

- Custom skins aren't tinted gold unless you turn on **Tint form skins**. **Show form skins** turns them all off on
  your screen.
- Server settings: `skins.enabled` and `skins.maxKilobytes`. Ops can wipe someone's with
  `/chaossuper skin clear <players>`.

### Spin Dash

Speedy players and anyone in a Super form: crouch, tap jump to rev (up to 5 times), then let go of crouch to blast off
as a spinning ball. You roll the way you look, and anything you hit takes damage (`sonic.spinDashDamage`, multiplied
by form power when Super). Turn it off with `sonic.spinDash`.

### Badniks

**Motobugs** roll around plains, meadows, forests, savannas and cherry groves in broad daylight and ram anyone they
see. They're weak: wreck one and the animal powering it pops out free (a chicken, rabbit, pig or parrot), along with a
few rings. They never crowd an area (`sonic.badniks` turns them off).

### Emerald Radar and Chili Dogs

- **Emerald Radar** (iron, redstone, a Chaos Shard): hold it to go treasure hunting. It beeps faster the closer you
  are to a Chaos Emerald (on the ground, on a pedestal or in someone's pockets; fakes fool it too). Failing that, it
  picks up Chaos ore at half range. The action bar shows signal strength, never the exact spot. Range is
  `sonic.radarRange`.
- **Chili Dog** (bread, a cooked porkchop, a beetroot): hearty food that gives Speed II for 30 seconds.

### From the movies

- **Ring Bag** (leather, string and a ring): the bag of rings from the films, and where your rings live.
  - **Storage**: it holds up to **2,147,483,647 rings** in one slot. Rings in your main inventory (not the hotbar)
    are swept into it, and rings in the bag count for everything: transforming, the ring drain and abilities. Getting
    hit spills loose rings first. Right-click the bag in your inventory to take out a stack, or right-click it while
    holding rings to put them in. Its name and bar show how many it holds.
  - **Portals**: **sneak-use** to remember where you're standing; **use** to throw a ring from the bag. It flies as a
    small spinning ring (the same model as a Warp Ring) and, where it lands, swells into a full-size golden ring with
    a glowing portal inside, back to that spot, for 10 seconds. Anything that goes through comes out there, even
    across dimensions. Settings: `sonic.ringBagPortalSeconds`, `sonic.ringBagCrossDimension`.
- **Sonic's Quill**: one of Sonic's quills, crackling with the energy that blacked out the Pacific Northwest. Use it
  for a burst of **blue lightning** that arcs to every hostile mob within 8 blocks, knocking them back and slowing
  them, and destroys Badniks outright. It has a 10-second cooldown and 64 uses. Drones sometimes drop one, and the
  Eggman Base and Sky Sanctuary chests can hold one. Settings: `sonic.quillDamage`, `sonic.quillRadius` and
  `sonic.quillCooldownSeconds`.
- **Eggman Drones**: Robotnik's hovering drones from the first movie. They patrol plains, deserts, savannas, badlands
  and hills (and one Eggman Base spawner makes them). They circle you a few blocks up, and their eye glows red as they
  charge a laser that stops at walls. They're fragile; drops are rings, redstone, iron and sometimes a quill.
  `sonic.drones` turns them off.
- **Donut** (wheat, sugar, an egg; makes 3): a snack for the Donut Lord. Speed I for 15 seconds.

### Comet robots

Design your own robot at a **Robot Workshop** (iron, redstone, a crafting table, iron blocks and a Chaos Shard).
Right-click it to open the designer:
- **A live 3D preview** that you can drag to turn.
- **Seven part slots, each with pre-made parts.** The right and left arm, and the right and left leg, are separate:
  mix a blaster with a heavy fist, or a thruster with a spring.
  - **Head**: Dome (antenna), Crest, Horned (+1 damage) or Hood (+2 armour)
  - **Each arm**: Claws, Heavy Fist (+2 damage each, and knockback) or Blaster (shoots a beam in its glow colour from
    range; two blasters fire twice as fast)
  - **Each leg**: Standard, Thruster (faster; a pair means no fall damage) or Spring (higher jumps, sturdier)
  - **Back**: none, Jetpack (flies after you), Shield Gen (+armour and a fresh barrier every 20 s) or Fins (faster)
  - **Core**: Standard, Overcharged (+50% damage, faster shots, sparks), Armored (+armour, health and
    knockback resistance) or Repair (heals itself)
- **Eight colour channels**: head, body, arms, legs, back, trim, joints and glow. The visor, chest core and thrusters
  glow in the dark. Click a swatch to cycle the palette, or type any hex colour. **Random** and **Reset** are there
  too.
- **A Minecraft skin**: type a player name and tick **Wear skin** to have the bot wear that player's skin on a player
  body instead.

**Build Bot Core** costs 8 iron, 4 redstone and a Chaos Shard. Use the core on the ground to deploy your bot.
Holding a core when you open the workshop edits that robot instead, for free.

Looking after your bots:
- Right-click your bot to see its health and orders. Repair it with iron ingots.
- Sneak-right-click it with an empty hand to pack it back into its core; its design, name and health are kept.
- If it's destroyed, its core drops so you can rebuild it.

Name your robot in the field under the preview; the name goes on the core and over the robot's head.

**Damaged parts.** Every hit lands on a part: high hits on the head, low hits on the legs, hits from behind on the
back, hits from one side on that side's arm and leg. Falls hurt the legs; explosions and fire hurt everything a
little. About 40% of the body's health in hits on one part breaks it. Worn parts look scorched, broken ones go dark and
spark, and the Bot Core's tooltip lists each part's condition. A broken part stops working until it's replaced:
- **Arm**: hits 30% weaker per broken arm; a blaster on it won't fire.
- **Leg**: limping (slow, short jumps; with both broken, no jumping).
- **Back**: the jetpack, shield or fins go offline.
- **Core**: weaker hits and armour; a repair core stops healing.
- **Head**: sensors fail (bots barely see; a player in the body keeps losing their vision).

Hold the core (or be the robot) at a Robot Workshop and press **Repair**: one iron ingot per 50 points of damage, plus
one redstone per broken part. Iron ingots still patch up health in the field.

### Become your robot

Becoming a machine is permanent: once you've uploaded, only an operator's `/chaossuper human <player>` turns you back.

- **Upload at a Data Core.** Craft a **Data Core** (glass, redstone blocks, ender pearls, a Chaos Shard, iron blocks
  and a diamond), place it, and right-click it holding a Bot Core. You become that robot, and the Data Core becomes your
  anchor.
- **You become a Copycat**: a machine mind has no personality of its own, only what it scans from others.
- **In a body** you look like your robot (with every player animation: Super flight, snowboarding, swimming and so
  on, plus the Super aura). Its parts set your armour, strength, speed and jumping, and they wear and
  break like a bot's. Machines don't eat, breathe or get poisoned. They heal slowly (fast with a Repair core), and iron
  ingots patch them up. A jetpack turns a fall into a glide; a blaster arm fires with the **Machine key (G)**.
- **Hop bodies**: look at one of your bots (up to 64 blocks away) and press **G** to transfer into it. The body you
  left stays behind as a bot on Stay.
- **Eject**: **sneak + G** leaves your body standing (or puts it back in a core if you're at your bot limit), and you
  carry on as a **projection**.
- **Swap**: sneak-use a Bot Core to take that body; a body you were in goes back into a core.
- **Refit yourself**: open a Robot Workshop with an empty hand while you're in a body to change your parts, colours
  and name, or to repair yourself.

**Projections.** Without a body you're a flickering cyan hologram of your last body:
- You can't be hurt, and mobs ignore you; you can also fly.
- You can't fight, mine, build or use items. You can still use Data Cores, workshops, Bot Cores and the Bot Remote,
  so you can get a body back.
- **When a body is destroyed** its core drops, drained, and you wake up **at your Data Core** as a projection.
- **The tether**: a projection is held to its Data Core. Stray more than 96 blocks away (or into another dimension) and
  a timer starts: after **49 minutes** away you're torn back to the core. Coming back into range recharges the timer at
  twice the speed. The top of the screen shows the distance and the time left.
- Right-click another Data Core to move your anchor. If your Data Core is broken, your projection loses its anchor
  (no tether, but you'll respawn at your normal spawn) until you right-click another one.

Settings: `robots.machineForm`, `robots.dataCoreRange` (96) and `robots.projectionMinutes` (49).

### Hijacking and EMPs

- **Hijack**: only a machine (in a body or projected) can do it. Look at someone else's bot within 8 blocks and press
  **G**. The bot freezes and a sequence of arrows appears: type it with your movement keys before the timer runs out.
  Armoured cores and hoods make the sequence longer; a broken head or a stunned bot makes it shorter. Succeed and the
  bot is yours (following you, squad 1). Slip up and you take a shock and the bot turns on you. Its owner is warned
  either way, and loses any pilot link when it's taken.
- **EMP Grenade** (copper ingots in the corners, iron ingots on the sides, a redstone block in the middle; makes 4):
  throw it.
  Within 7 blocks, Comet bots are knocked out for 10 seconds and their pilots cut off. Robot bodies stagger and their
  blaster, jetpack and shield are jammed for 10 seconds. Projections flicker. Badniks, Eggman drones, golems and the
  Chrome Comet take heavy damage. People who aren't machines aren't affected.

### Pilot a bot remotely

**Sneak-use the Bot Remote at one of your bots** to take the controls without leaving your body. You see through the
bot and drive it with your own keys: move, jump, sprint, sneak, aim with the mouse, attack to punch or fire its
blaster. With a jetpack, hold jump in mid-air to fly (jump climbs, sneak sinks). Your own body stands still, so
keep it safe: getting hurt snaps you back. **G** disconnects; the link also breaks if the bot is destroyed, goes out
of range (the remote's range, or the server's loaded distance if that's shorter), or you change dimension.

**Bot Remote** commands your army (up to 24 bots each, within 128 blocks). Bots stand in formation around you or
around the spot you send them to. Right-click a bot with the remote to move it to the next squad (1 to 5), and
sneak-use the remote at nothing to pick which squad it commands (or All bots):
- **Use**: cycles **Follow → Stay → Guard**. Follow defends you like a wolf and flies after you with a jetpack. Stay
  powers down in place. Guard holds the spot where you are and attacks hostile mobs.
- **Sneak-use at a creature**: attack it.
- **Sneak-use on a block**: go there and wait.

Settings are under `robots` (cost, how many bots each player can have, base health and damage, remote range,
`machineForm` and `piloting`).

**Custom parts**: put Blockbench `.bbmodel` files in your `chaossuper_parts` folder, then use **Import part...** in
the workshop. Save the model with its texture embedded. To start from an existing piece, press **Get templates** in
the import screen: it saves a Blockbench model of every built-in part into `chaossuper_parts/templates`, already set up
for the importer. The same files are in `docs/robot_part_templates/`. Parts that should ship with the mod itself go in
the repo's `bundled_parts/<slot>/` folder (see `bundled_parts/README.md`).
- **Slots**: pick head, arms, legs, back or body. An arm or leg part can go on either side (pick it for each in the
  workshop). A part replaces that slot's built-in pieces and moves with the robot.
- **Joints**: model around 0,0,0 at the joint: the neck for heads, the right shoulder for arms, the right hip for
  legs, the mid-back for back parts, and the waist for bodies. Model the right arm or leg; the left is mirrored. Rotated
  groups and cubes are fine.
- **Textures**: any size works. Per-face UV or Box UV are both fine, and so is a texture whose UV size differs from
  the project's (Blockbench 4.9+ saves it per texture). Only cubes are read (no meshes), and the texture must be
  embedded in the file, not linked.
- **Colours**: tick "Take the robot's colours" and a greyscale texture is painted with that slot's colour. Any texture
  whose name contains "glow" is drawn glowing.
- **Storage**: the server keeps parts in `config/chaossuper/robot_parts/<slot>/` and sends them to players as needed.
  Owners can drop `.bbmodel` files there and run `/chaossuper parts reload`. `/chaossuper parts list` and
  `/chaossuper parts delete <id>` manage them.
- **Settings**: `robots.customParts`, `importPermissionLevel` (0 = anyone, 2 = ops), `maxPartKilobytes`, `maxParts`
  and `maxPartsPerPlayer`.

**Chrome Comet (boss)**: Eggman's top Comet robot, in chrome and black with a red glow. Call it down with **Eggman's
Remote**.
- It hovers and circles you, then either crouches and launches a missile dash, or spreads its arms and fires a beam
  from its core.
- Hit it too often too fast and it raises a shield. Below half health it goes into Overdrive.
- It has 200 health and drops rings, Chaos Shards, sometimes a Chaos Emerald and sometimes a quill.
- `sonic.robotBoss` turns it off.

### Rare structures

- **Emerald Shrine** (forests, jungles, taigas, plains, meadows, savannas): a ruined shrine-brick altar with a pedestal.
  Its chest may hold a real Chaos Emerald... or a fake.
- **Green Hill Outpost** (plains, meadows, flower forests, savannas, cherry groves): a checkered course with a Star Post,
  dash panels, a spring, an arc of rings, monitors and a goal sign. The chest has rings and power-ups.
- **Snowy Lodge** (snowy slopes, plains, groves, taigas and peaks): a spruce cabin with a snowboard in the chest.

- Standing on a **placed Master Emerald** powers you up: you transform straight away, free of rings, and keep the
  power for 30 seconds after you step off.
- **Hidden Palace Altar** (forests, jungles, taigas, plains, meadows, savannas, cherry groves): a round shrine with seven
  pedestals for the seven emeralds. One still holds its Chaos Emerald, a random colour each time.
- **Chaos Crystal Geode** (deep underground, anywhere in the Overworld): a hollow geode of Chaos Crystal and chaos ore,
  with an empty pedestal at its heart and a chest of shards that may hold an emerald.
- **Ruined Emerald Tower** (savannas, badlands, deserts, plains, windswept hills): climb the ladder to the emerald on
  top. It's a Fake two times in three.
- **Angel Island Altar** (very rare: jungles, windswept hills and forests, meadows, stony peaks, cherry groves): a
  stepped temple with the **Master Emerald** on top and seven empty pedestals around it.
- **Sky Sanctuary** (rare, anywhere in the Overworld, floating high in the sky): a giant island with a white-and-gold
  temple, a ring of pillars and four bridges lined with rings. Inside is the altar of the seven Sol Emeralds; one is
  still there, and the chest always holds a Sol or Chaos Emerald.
- **Eggman Badnik Base** (plains, savannas, badlands, deserts, windswept hills): a steel factory with two Motobug
  spawners and a chest of Eggman tech: Dummy Ring Bombs, Fake Emeralds, iron and redstone.
- **Giant Ring** (plains, meadows, flower fields, savannas): a huge golden ring on a checkered platform. The chest has
  a one in four chance of a Chaos Emerald, like clearing a Special Stage.

They're all rare and can be found with the Zone Compass, `/chaossuper zone` or `/locate structure chaossuper:<name>`.

## Blocks

- **Master Emerald Shrine**: Shrine Stone, Bricks, Cracked, Chiseled, Tiles, Pillar, Stairs, Slab and Wall.
- **Emerald Pedestal**: set a Chaos Emerald on it to display it.
- Block of Chaos Crystal.
- **Green Hill**: Checkered Soil (dark and light) and Checkered Tiles.
- **Yellow and Red Springs**, a **Dash Panel**, a **Ring Monitor** and a spinning **Goal Sign**.
- **Speed Shoes, Shield, Invincibility and 1-Up Monitors**, the **Star Post**, **Ring Pickups** and the **Warp Ring**.

## Commands

- `/chaossuper status`
- `/chaossuper super|hyper|master|burning|omega|dark|neo|revert [players]` (op)
- `/chaossuper team join`: join a Team Super you've been invited to
- `/chaossuper emeralds [players] [chaos|dark|fractured|sol|time|true|artifacts|everything]` (op)
- `/chaossuper config [key [value]] | reload` (op)

## Compat (all optional)

- **Soulbound: Turnbattle**: the stat boost above. Turning back into normal at the start of a battle is now off by
  default; turn on `compat.turnbattleRevertInBattle` if you want it back.
- **DeltaItems**: Chaos Ore generates in its Dark World stones. Its dimensions count as Dark Worlds for the ring bonus.
  Dark Dollars can be crafted into rings.

## Building

GitHub Actions builds every push to `main` and publishes the jar as the `latest` release. It also boots a server and
a real client, runs a scripted showcase, and pushes screenshots to the `ci-screens` branch. To regenerate the assets, run
`python3 tools/gen_data.py` (JSON) and `python3 tools/make_textures.py` (textures).
