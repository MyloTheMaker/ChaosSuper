# Changelog

Every release of ChaosSuper (Minecraft 1.21.1, Fabric). The newest is at the top. Earlier builds were all published
as `1.0.0`; the versions below 1.8.0 are those builds, numbered afterwards.

## [1.9.197]
### Changed
- SNOWGRAVE+ looks like the real thing:
  - The caster floats with their arms raised wide, head tipped back, legs hanging.
  - Red strings run from their hands and head up to a red heart above them, like a puppet's.
  - White ribbons of snow circle the caster.
  - The pillar is a glowing blue column of snow, dotted with big white flakes, pulsing as it rises.
  - Big white snow falls all around.
  - Everyone nearby sees the screen turn to a dark purple-blue night with a glowing grid stretching to the horizon, and big soft snowflakes drifting down it (instead of the white-out and black bars).

## [1.9.196]
### Added
- The Proceed route, expanded:
  - Frost meter: ice mages see their Proceed level (and FROSTMANCER at max) in the corner.
  - The mage's thoughts: each new level brings a quiet line in their chat.
  - While a mage is proceeding, whatever they're about to hit glows, and the player giving the orders gets Speed.
  - Ice statues: anything Snowgrave or SNOWGRAVE+ kills is left behind as ice in its shape (it melts in the light).
  - Frostmancer passives: water freezes under your feet, snow follows you, nothing can freeze you, and hostile mobs near you slow down.
  - New ice spells: Frost Barrage (ice shards at up to 5 enemies, stronger the colder you are) and Glacier Wall (a wall of packed ice that shatters after 10 seconds).
  - Advancements: Proceed., Snowgrave, Colder, Frostmancer and SNOWGRAVE+ (the last two hidden).
- Blizzards: sometimes when it snows, a blizzard rolls in. Out in the cold without a fire nearby (campfire, fire, lava or a lit furnace) you slowly freeze and slow down, and snow piles up around you. Arctic and Volcanic habitats and Frostmancers don't mind. Admins: /chaossuper blizzard start|stop.
- Ice Skates (leather boots over an iron ingot): a big speed boost on any ice.
- Ice Cream (snowball, sugar, milk, sweet berries; makes 3): puts out fire and gives Fire Resistance. Sometimes, brain freeze.
- /infohud: speed (blocks per second), coordinates, facing, biome and habitat in the corner.

## [1.9.195]
### Changed
- SNOWGRAVE+ is more cinematic:
  - The caster rises about 5 blocks into the air and hangs there for the whole storm, then floats down.
  - Everyone nearby hears a tone of overlapping Proceeds, rising and falling in pitch.
  - The storm is now a pulsing pillar of snow reaching up into the sky.
  - The creature you target is held completely still until it ends.

## [1.9.194]
### Added
- Frostmancer: an ice mage who reaches the max Proceed level (10) becomes a Frostmancer, permanently.
  - Ability slot 1 freezes to Iceshock and slot 2 to SNOWGRAVE+; neither can be changed.
  - Using Iceshock gives you the Proceed effect (buffs, and you cast at whatever you hit or look at for 30 seconds).
  - SNOWGRAVE+: the air goes still and white, then a towering storm swallows everything around the target for 6 seconds and freezes it all to death. Water turns to packed ice, lava to obsidian, snow everywhere. Everyone nearby gets letterbox bars, a white-out and screen shake.
  - The Proceed voice plays in a Frostmancer's head over and over, sometimes overlapping, as if someone keeps pressing the key. Only they can hear it.
- /chaossuper frost <0-10> (admins): set your frost level, for testing (10 makes you a Frostmancer, lower undoes it).

## [1.9.193]
### Changed
- The Field Guide is now the ChaosSuper Wiki: open the book, press Guide in the J menu, or type /wiki.
  - Search across everything, and browse by category: Basics, Newer stuff, Abilities, Habitats, Items, Blocks, Entities, Keybinds, Commands, Dimensions and every system in the mod.
  - It updates itself: abilities and habitats are read from the game, and the rest from the feature list built with each release.

## [1.9.192]
### Changed
- Proceed sound: your sound is now the main one, with the distorted voice faint and muffled underneath.

## [1.9.191]
### Changed
- The Proceed sound now layers your second sound over the distorted, echoing voice.

## [1.9.190]
### Changed
- Proceed is now a key (default X): look at an ice mage within 10 blocks and press it. It no longer needs sneaking and right-clicking.
### Added
- A distorted, echoing "Proceed" voice plays for the mage and the player who said it.
- /chaossuper selfproceed (admins): proceed yourself for testing; you cast at whatever you hit or look at.

## [1.9.189]
### Added
- Ice magic: the Iceshock ability freezes what you look at with a burst of frost.
- Thorn Ring (iron nuggets, sweet berries, blue ice): keep it in your hotbar or offhand and Iceshock becomes Snowgrave, a rising storm of ice that shreds everything around the target and freezes the ground. Each cast costs you health, and the ring slowly hurts you while you wear it.
- Proceed: a player without ice magic sneak-uses an Iceshock mage with an empty hand. The mage's ice grows permanently colder (up to 10 levels, each one more damage), they get Strength and Resistance, and for 30 seconds they cast at whatever the other player attacks or looks at, without a cooldown.

## [1.9.188]
### Added
- Habitats: pick where you come from with /habitat (or bind "Habitat: pick"). Each gives perks, passives and a drawback:
  - Land: +4 hearts' worth of health, faster, knockback resistant, slower hunger.
  - Aquatic: breathe and see underwater, fast swimming, full-speed underwater mining, rain heals; you drown on land unless you wear a glass block on your head (fish bowl) or stay wet; slower on land.
  - Sky: no fall damage, higher jumps, glide by sneaking while falling, faster under open sky; less health, weak underground.
  - Volcanic: immune to fire and lava, fast in lava, stronger in the Nether; water and rain burn, slow in the cold.
  - Arctic: never freeze, fast on snow and ice, stronger in the cold; heat drains and weakens you, burn longer.
  - Forest: heal and speed in forests and jungles, sneak to grow nearby crops; weak in deserts, badlands and the Nether, burn longer.
  - Cave: night vision, Haste and deep-down toughness underground; sunlight weakens and slows you.

## [1.9.187]
### Fixed
- Players no longer spawn inside the ground after switching dimensions or teleporting far. The gravity engine had disabled vanilla's hold in chunks that haven't loaded yet, so you fell through terrain before it arrived; you now wait in place until the chunk loads, like vanilla.

## [1.9.186]
### Added: Cat Form
Play as a cat. `/catform` (or bind "Cat form: settings") opens it. Turn it on, pick colours (it starts in black fur with cyan rim light and pink eyes), choose which parts show, and save. Everyone sees it.
- **The look**: cat **ears** (with inner ears in your accent colour), a long **tail** that droops and curls, sways when you're still and swishes when you move, **glowing eyes**, **rim-light** edges along the ears and tail, and soft **light orbs** drifting around you.
- **Cat eyes**: night vision. **Land on your feet**: no fall damage.
- **Pounce**: sneak and jump to leap forward. **Climb**: hold jump against a wall.
- **Purr**: sneak and keep still to purr and slowly heal.
- **Nine lives**: a fatal hit leaves you on one heart instead, nine times a day (refilled each morning).
- **Creepers back off** (and won't go off) and **phantoms leave you alone**, like with real cats. A little extra jump, too.
- **Meow**: press `;`.
- **Yarn ball** (string and magenta wool): a big ball of yarn to sit on. Use it to sit, sneak to get up.

## [1.9.185]
### Fixed
- **The animation template has a root bone**: every bone in the exported template (`/chaosstyle template`, or Style > Animations > Export template) now sits inside a `root` bone. Rotate, move or scale it to move the whole player. Its pivot is where the game turns the player (halfway up), so what you see in Blockbench is what you get in game. Re-export the template to get it, and wrap your bones in a group named `root` to add it to an existing project (`player`, `whole` and `all` work too).
- **Super animations can move the whole body**: the root bone used to work only in the move, event, ability and emote slots. Custom transform, homing, **flight**, run, revert and victory animations now rotate, move and scale the whole player too.
- **Custom flight animations work with flight lean on**: when your custom flight animation moves the root bone, it takes over the body's angle instead of having the built-in flight lean stacked on top. You no longer need to turn flight lean off for it to look right. Flight animations without a root bone still get the lean as before.

## [1.9.184]
### Added: holidays all year round
Each holiday goes by the real date, greets everyone with a title card when it starts, and fills the air with something of its own (toggle with `holidayFx`). Admins can preview any of them with `/chaossuper holiday <name|auto|none>`.
- **New Year** (Dec 31 to Jan 2): a countdown to real midnight on New Year's Eve, then fireworks over everyone. **Party hats**, **party poppers** (a burst of confetti), confetti in the air, and fireworks at every in-game midnight.
- **Lunar New Year** (by the lunar calendar, 2027 to 2034): **red envelopes** (open for lucky ring counts, maybe gold), glowing **red paper lanterns** to hang, red and gold sparkles, and fireworks at midnight.
- **Valentine's Day** (Feb 13 to 15): **boxes of chocolates** (Regeneration and Absorption), **love letters** (give one to another player and you both get Regeneration II and hearts), and hearts in the air.
- **St. Patrick's Day** (Mar 16 to 18): **four-leaf clovers** turn up in the grass you break (use one for 10 minutes of Luck II), plus green sparkles.
- **April Fools** (Apr 1): everyone is upside down. Plus **whoopee cushions**. Step on one.
- **Easter** (worked out each year): an **egg hunt**, with decorated **Easter eggs** hiding in the grass around you (open them for rings, **chocolate bunnies** and maybe Chaos Shards), and cherry petals drifting down.
- **Sonic's Birthday** (June 23): **rings rain from the sky** around everyone, **birthday cake** (Speed and Jump Boost), confetti and fireworks.
- **Summer festival** (Jun 20 to Jul 10): **sparklers** that fizz while you hold them, fireflies at night, and fireworks at midnight.
- **Halloween** (Oct 24 to Nov 1): **trick or treat** at villagers with an empty hand (once each a day: candy, or a trick), monsters show up in pumpkin heads, bat swarms at night, **candy corn**, and drifting souls and ash.
- **Harvest festival** (around US Thanksgiving): mature crops sometimes drop extra, a hearty **roast dinner**, and autumn leaves falling.

## [1.9.183]
### Added: Christmas pack 3
- **Festive wear**: a **Santa Hat** and an **Ugly Christmas Sweater** (knitted tree, snowflake, stripes). Both jingle softly as you walk, and the sweater keeps you from freezing.
- **Wrapping paper and gifts**: hold wrapping paper in one hand and anything in the other, then use it. It becomes a **Wrapped Gift** tagged "From <you>". Whoever uses it unwraps it, with fireworks.
- **Advent calendar**: one door a day for everyone, December 1st to 25th. Rings, treats and Chaos Shards, getting bigger toward Christmas. Christmas Eve and Day hold presents, a Prism Shard and a Snow Globe.
- **Snow globe**: shake it for a burst of snow and a little music-box tune.
- **Tree decorations**: **ornaments** in six colours (hang them under leaves or anything, use one to change its colour), a glowing, sparkling **tree topper star**, and striped **candy cane blocks**.
- **Snowball fights** in the festive season: a snowball hit chills, with a moment of slowness, frost and a puff of snow.
- **Santa's flyover**: on Christmas Eve and Christmas night, a sleigh streaks across the sky over someone with jingling bells, dropping presents as it passes.
- **Fruitcake** (very filling, very heavy, occasionally regrettable) and **peppermints** (Speed and Night Vision).

## [1.9.182]
### Added: Sonic Mania pack
- **Blue Spheres bonus stage**: use a star post while carrying 25+ rings and bonus stars circle above it. Jump into them within 10 seconds. A checkerboard stage is built high in the sky. You run on your own, getting faster, and left / right turn you a quarter turn, lined up with the grid. Every blue sphere you pass turns red. Turn them all red to clear it (Chaos Shards and 50 rings, plus a "PERFECT!" bonus and maybe a Prism Shard if you're quick). Touch a red sphere and it's over. Either way the stage vanishes and you're back at the star post. Admins can also start one with `/chaossuper bluespheres`.
- **Classic HUD**: Mania-style SCORE / TIME / RINGS in the corner, with yellow labels and the ring count flashing red at zero. Score is 10 a ring and 100 for anything you hit that goes down. `/classichud` toggles it.
### Added: Christmas pack 2
- **Gingerbread cookies** (wheat, sugar, cocoa): a snack with Haste.
- **Hot cocoa** (milk, cocoa, sugar, bottles): a drink that thaws you out, puts out fire and gives some regeneration.
- **String lights** (string and glowstone): lay them on any surface. They glow and their colours chase round.
- **Mistletoe**: hang it from a ceiling. Anyone standing under it gets hearts and gentle regeneration.

## [1.9.181]
### Added: incursion pack
- **Meteors**: lumps of the other world's ground fall out of the sky near players and land with a bang. They come faster as the worlds close in.
- **Incursion Anchor** (crying obsidian, amethyst, a Chaos Shard): holds the land within 24 blocks still. No bleed, tearing or meteors there, and a collision spares it. Each anchor (up to 4) also slowly helps seal the incursion and shines a beam into the sky.
- **The Herald**: halfway through, something big comes through near the core, a 300-health ravager. Kill it to seal 30%.
- **The sky changes**: fog and sky take on the other world's colour more and more as it closes in, and lightning crackles across the land around players.
### Added: Christmas pack
- **Presents**: craft or find them, then use one to unwrap it for rings, candy canes, cookies, chili dogs, Chaos Shards, maybe a Prism Shard or a diamond. On **Christmas Eve and Christmas Day** presents fall out of the sky near everyone now and then.
- **Candy canes** (sugar and red dye): a quick snack for Speed II and Jump Boost.
- **The festive season** (December 1st to January 6th): snow drifts down around you, running fast kicks up a snowy trail (`festiveSnow` in the config), and rings jingle when you collect them.
### Added: Sonic pack
- **Drop Dash** (Sonic Mania): arm it in the air and you blast off the moment you land. A longer fall gives more speed.
- **Peel Out** (Sonic CD): burst straight to top speed.
- **Light Dash** (Sonic Adventure): zip along a trail of rings near you, collecting them as you go.
- **Wall Jump** (Sonic Colors): in the air against a wall, kick off it, up and away.
### Added
- **Admins can import a world from their own computer** on a server: in the Universe Forge, "Import a world from this computer..." lists the worlds in your own saves folder. Pick one, pick its land (overworld, nether or end) and a name, and upload. Your game sends its land files to the server in the background with a progress bar (you can keep playing or cancel), and the server turns it into a universe in a free slot and gives you its key. Admins only, up to 2 GB per world.

## [1.9.180]
### Changed
- **Incursions are world-wide.** The other world fills the whole sky everywhere, not just over one spot. Each player is streamed the other world's land (17x17 chunks, or their view distance) and creatures around wherever they are. Its chunks load and generate in the background as you move, closest first, and land left far behind is dropped. It hangs over the whole world, its sea level high in the sky at first and sinking toward the ground as the countdown runs, its mountains hanging lowest.
- **Gravity weakens as the worlds close in**, both pulling at you: down to about 15% by the end, in both worlds. It goes back to normal when the incursion ends.
- **It spreads around everyone**: the bleed and the tearing happen around every player (in both worlds), invaders drop out of the sky near players anywhere in your world, and if it isn't sealed, the collision hits wherever anyone is (and at the core).
- **Fall in anywhere**: reach the other world's ground over your head (where it really is, mountains and all) and you fall into it, coming out where you saw yourself going.
- The crying-obsidian core still anchors it: strike it and kill invaders to seal it. `/chaossuper incursion start` gives its coordinates.
### Removed
- The Immersive Portals hookup (it crashed with modpacks, and the built-in 3D view replaces it).

## [1.9.179]
### Changed
- **Incursions render the other world in full 3D, without Immersive Portals.** The server streams the other world's land (13x13 chunks around the point, about 200 blocks across, the whole sky overhead) and everything living there. Your client builds it into real chunk meshes, the same way the game builds its own terrain: real block models, water, leaves and plants, grass and foliage colours from its biomes, shading, light and fog. It hangs turned over above you, its ground facing yours, sinking as the countdown runs. Its **mobs and players** are drawn live and upside down where they really are, walking about, with player skins.
  - Chunks stream in closest-first and build a few per frame, so the view fills in over a couple of seconds without a hitch. The land refreshes every 30 seconds (the bleed and the tearing show up there too).
  - Crossing works across the whole view: fly or climb up into the other world anywhere under it, and you come out where you saw yourself going (the other world is turned over, so north and south swap), falling onto its ground.
  - Immersive Portals is still used if it's installed, but is no longer needed.

## [1.9.178]
### Fixed
- **The Barren Shard was extremely laggy.** It dried up lakes and seas by filling their top 12 blocks with red sand. Sand falls, and wherever the water was deeper than that (every ocean and deep lake) it fell into the water below. Every new chunk you explored turned into hundreds of falling-block entities. Dried-up water is now solid red sandstone with a supported skin of red sand on top, and the dunes of its future only use loose sand where something holds it up (sandstone otherwise). Already-explored Barren land stops lagging once the sand that was already falling has settled.

## [1.9.177]
### Changed
- **Incursions fill the whole sky** (with Immersive Portals): the portal is now 2048 blocks across, so the other world covers everything overhead instead of a patch above the point. The calls were checked against Immersive Portals 6.0.6 for 1.21.1.
- **Incursions do real, lasting damage** to both worlds:
  - **The bleed is permanent**, and it runs both ways: the other world's ground spreads into yours and yours into theirs, faster as the countdown runs.
  - **Land tears loose**: blocks rip out of the ground and float up into the other world, gone for good. It starts near the point and spreads out to 64 blocks, faster and faster.
  - **If it isn't sealed, the worlds collide**: within 40 blocks of the point, each world's land is smashed into the other's, with explosions and fire on both sides (on top of the blast that hits everyone nearby).
  - Sealing it stops the damage, but the scars stay.
  - Gamerule `chaossuperIncursionDamage` (on by default): turn it off and incursions put every block back when they end, as before.

## [1.9.176]
### Changed
- **Incursions show the actual other world** when **Immersive Portals** is installed. Over the incursion point a real, see-through portal opens into the other world, turned upside down: its real land, with its mobs, players and everything else moving in it, rendered live. It sinks closer as the countdown runs. Fly or climb up into it and you pass straight through, seamlessly. From the other side, your world hangs above them the same way.
- Without Immersive Portals, incursions keep their own stand-in view (and admins starting one get a note suggesting the mod). Portals left behind by a crash are cleared when the server starts.

## [1.9.175]
### Added
- **Make your own universes** at the **Universe Forge** (crying obsidian, amethyst, Prism Shards and a Chaos Shard). Each starts as an alternate take on your Earth (the same land) and is reshaped by your rules as its land is first explored:
  - what the **ground**, **stone**, **water** (lava, ice or none) and **leaves** are made of (16, 14, 4 and 8 choices);
  - a **twist**: craters, towering pillars, a flood, or crystal spires;
  - its own **sky** (top and horizon colours, stars);
  - **gravity** from 0.25x to 2x;
  - **monsters** or none.

  Making one costs a Prism Shard and gives you a **Universe Key**: use it to go there, sneak-use it to come home. The Forge lists every universe, with buttons to visit it, get another key, or unmake it (its maker or an op). There are 8 universe slots per world.
- **Admins can import another world** as an alternate universe: put a world folder in `chaossuper_imports/` (or use a singleplayer save's name), then `/chaossuper universe import <folder> [overworld|nether|end] [name]`. Its land is copied (in the background, never touching the original) into an unused slot, exactly as it was. Older worlds upgrade as they load. `/chaossuper universe list` shows every slot.
- Made and imported universes can take part in **incursions** too.
### Changed
- **Incursions only start when an admin starts one** (they no longer happen on their own).

## [1.9.174]
### Added
- **Custom suit textures** at the Suit Station: wear your suit as any 64x64 picture in player-skin layout, drawn over your whole body (sleeves and jacket layer included) instead of the standard plating. Everyone sees it.
  - Two designs come built in: **White Spartan (amber visor)** and **Cyber Mech (red visor)**.
  - **Import your own**: put PNGs in `config/chaossuper/suits` (the station's "Open folder" button), reopen the station, pick one and save.
  - The fold-on plates and the Nano spread use your texture too.
- **Incursions**: another Earth (one of the Shatterverse shards) collides with yours.
  - **You can see it**: over the incursion point the other world hangs **upside down**, its real blocks (its ground, hills, trees, buildings), facing yours. It sinks closer as the countdown runs, with sparks along the seam and a low rumble.
  - **Fly or climb up into it and you fall into that world**, landing on its ground. From there your own world hangs above you, and going up brings you back.
  - **The bleed**: its ground spreads into yours outward from the point.
  - **Invaders** drop down out of it.
  - **Seal it before they touch**: kill invaders (6% each) and strike the crying-obsidian core (it can't be broken). Seal it for 5 levels and a Prism Shard each. Fail and the worlds collide: a blast that hurts and launches everyone nearby.
  - A countdown boss bar (with a darkened sky) shows time left and how sealed it is.
  - **Nothing is permanent**: every block it changed goes back when it ends, even if the server stops mid-incursion.
  - Admins start and stop them: `/chaossuper incursion start [seconds]` and `/chaossuper incursion stop`.

## [1.9.173]
### Changed
- **Suits fold onto you like mechanical armor**: every piece is a set of plates (in your suit's actual textures and colours) that swing shut onto your body on their hinges, one after another. Boots go on first, then leggings, chest and arms, and finally the helmet closing up over your head. Suiting down, they swing open and fold away, helmet first. You hold still while it happens, and everyone nearby sees it.
- **The Nano suit spreads over you pixel by pixel** from the chest reactor, with a glowing front washing over your body, then pours back into the reactor when you suit down.
- **Suit flight is Super flight**: double-tap jump to fly, with the same smooth steering, hover and climb/sink as Super flight. Sprint for full thrust, at each mark's own top speed. Thrusters, flight sounds and the flat-out flight pose still show. The Mk I keeps its jump jets.
- Boots now only cover the lower leg (they were hiding the leggings).
### Added
- **Suit Station** (iron, glass and a Chaos Shard): design your suit's body and trim colours from a palette or any hex colour, or keep each mark's own, with a live preview of all four pieces. Your design applies to every Suit Core you use and repaints a suit you're wearing straight away.

## [1.9.172]
### Fixed
- **Suit flight looked like flying backwards**: the flat-out flight pose (and the other built-in animations that tilt the whole body: superhero, skydive, swimming, drill and others) tipped you onto your back instead of face-forward. Every built-in animation now tilts the right way.
### Changed
- **Exo Suits have their own textures** instead of dyed leather:
  - Bevelled armor plating with a faceplate and mouth slit, helmet crest and side vents, split chest plates, abs and belt, shoulder pads, gauntlet cuffs, knee plates, shin ridges and soled boots.
  - Glowing eye slits, chest reactor, palm repulsors, wrist and ankle lights, and boot thrusters stay lit whatever the suit colour.
  - Each mark still tints the plating its own colour (the helmet in its trim colour).
  - New item icons for the four pieces, and a reactor-style Suit Core that glows in its mark's colour.

## [1.9.171]
### Added
- **Exo Suits**: powered armor suits. Craft a **Suit Core** (a Chaos Shard ringed with materials) and press **I** (or use the core) to suit up. The suit assembles onto you piece by piece, boots first, with sparks flying in and a "MK III CRIMSON - ONLINE" title card. Your own armor is stored safely and comes back when you press I again. Suit pieces can't be taken off or dropped; die in the suit and your own armor goes back on first.
  - **Flight**: jump in mid-air to take off. Hold jump to climb, sneak to sink, let go to hover, walk forward to fly where you look, and sprint for full thrust (with a flat-out superhero flight pose). Flame thrusters show on your boots (and palms at speed) for everyone. Flying drains suit power, which refills on the ground.
  - **Helmet HUD** (first person): corner brackets, compass heading, altitude, speed, flight state, suit power and health, plus a target lock showing what you're looking at (name, health, distance).
  - Night vision and no fall damage while suited.
  - **6 marks**:
    - Mk I **Forge**: jump jets only, Resistance.
    - Mk II **Argent**: silver, flight.
    - Mk III **Crimson**: red and gold, fast flight.
    - Mk IV **Phantom**: stealth; sneak to cloak and make mobs lose track of you.
    - Mk V **Bastion**: heavy; Resistance II and Strength, slow flight.
    - Mk VI **Nano**: deploys near-instantly, the fastest flight, Regeneration.
- **Suit weapons** for the ability loadout (they need a suit on):
  - **Repulsor**: a palm blast.
  - **Unibeam**: a huge chest beam that LAUNCHES.
  - **Micro Missiles**: 4-8 homing missiles from your shoulders.
  - **Nano Blade**: a dash slash.
- **New powers** for the loadout:
  - **Storm Call**: lightning on up to 4 enemies.
  - **Gravity Well**: a vortex that drags enemies in, then implodes.
  - **Ice Prison**: freezes a target solid (SLOWED).
  - **Shadow Step**: teleport behind a target and strike.
  - **Force Dome**: shoves enemies away, turns projectiles back, and cuts the damage you take.
- All 9 come with built-in animations, plus a new "Suit flight" animation slot.
### Changed
- The ability picker now has pages, so it fits any screen.
### Note
- The suit and cores use placeholder textures (dyed leather armor and firework stars) until the proper sprites.

## [1.9.170]
### Added
- **Dual-wield Swing Lines**:
  - The Swing Line now works in the off hand too. With one in each hand you get **two lines at once**: right mouse fires the main-hand line, left mouse the off-hand one. Swing off one while the other catches, or hang between two buildings.
  - Each line aims a little toward its own side, wraps on blocks separately, and shows from the correct hand.
  - **VR**: each line fires from and aims with its own controller (via Vivecraft's API).
  - Two new bindable keys ("Swing line: main hand / off hand") for custom buttons or controller bindings. `webSwapButtons` in the config swaps the mouse buttons.
  - While holding Swing Lines, the buttons won't open doors or mine blocks by accident.
- **Aura now has a use**:
  - **Aura Charge**: farming fills it (1.5% a second, +3% per player watching). While you have charge you're **Aura'd up**: Speed, Strength (II above 60%) and Resistance, and hostile mobs nearby are **intimidated** (Weakness and Slowness). The charge fades over about 3 minutes, and getting hit while farming halves it.
  - **Aura Release**: press U while moving or in the air with at least 20% charge. It's a shockwave that spends all your charge to hurt, fling and launch everything around you (bigger and stronger the more charge you had), with a cheer animation, a sonic boom and a title card. Launched mobs take the usual combo bonus from your abilities.
  - **Aura ranks** from lifetime points: Aura (1k), Big Aura (10k), Main Character (50k), Final Boss (250k) and Infinite Aura (1M). Each rank makes your aura denser and your releases 8% stronger, and ranking up gets a title card. `/aura` shows ranks.
  - A charge bar above the hotbar shows when you can release.

## [1.9.169]
### Added
- **Swing Line ropes catch on blocks**: if a block gets between you and your anchor, the line snags on its corner and you swing around that corner instead, with the right amount of rope left. Swing back to where you can see the previous corner and it unwraps. Wrap round pillars, swing under overhangs, slingshot around buildings. It handles up to 20 corners, other players see the bent line, and a tap-zip goes to the nearest corner.

## [1.9.168]
### Changed
- **The Grapple Gun is now the Swing Line**: a proper swinging line.
  - **Hold** use to shoot a line and swing on real pendulum physics. The line catches you, you arc through the bottom, and you steer with where you look. It reels in slightly as you go to keep the swing lively.
  - **Aim assist** finds an anchor in a cone ahead of and above you, so you can chain swings without pixel-perfect aim. It still aims from your hand in VR.
  - **Let go** to fling yourself up and forward, **tap** to zip straight to the point (the old grapple), and **sneak** to reel in hard.
  - **No fall damage** for 5 seconds after swinging.
  - Lines show as white ribbons that shoot out with a little sag, and everyone nearby sees yours.
### Added
- **Swinging** and **Swing let-go** animation slots (in the Events tab, and in the gallery), with built-in animations: one arm, both hands, superhero; backflip, corkscrew, starfish.

## [1.9.167]
### Added
- **Aura farming** (key **U**): stand still and strike your aura pose while your aura roars up around you. You get rising columns, twin spirals, flicking sparks, and a heartbeat shockwave every few seconds that chips the ground. The camera slowly orbits you with letterbox bars and a big title card.
- **10 auras**: Golden, Shadow, Thunder, Inferno, Frost, Chaos, Divine, Hurricane, Emerald and Sakura. Sneak + U cycles through them. Everyone nearby sees your aura.
- **Aura score**: you farm aura points every second you hold it, plus 60 a second for every player actually looking at you. A streak bonus builds over a minute, and Super multiplies it by 1.7. "+aura" popups appear as it climbs. Getting hit mid-farm costs aura ("-500 aura"). Moving ends the farm. `/aura` shows your total and the top farmers online.
- **6 aura poses**: arms crossed, hands in pockets, power stance, over the shoulder, levitate, palm raised. There's a new "Aura pose" animation slot, so any custom or gallery animation can be your pose.
- **Aura farming screen** (Look tab): pick the aura and pose, and toggle the orbit camera, letterbox, sounds and the aura counter.

## [1.9.166]
### Added
- **Built-in animations**: 2-3 ready-made animations for every move, event, ability and emote slot (over 130 in total): breathing and looking-around idles, swagger and hands-behind walks, ninja and classic sprints, spin jumps, skydives, freestyle swimming, hero landings, uppercuts, ninja-lean and superman Boosts, cannonball Stomps, flips and corkscrews for Tricks, shield bursts with particles, spear throws, hammer smashes, drills, waves, dances, breakdancing, bows, cheers, claps, flexes, facepalms and more. They use rotation, position, scale, sounds and particles, and show up first in each slot's list (marked with *).
- **Online gallery for every slot**: the gallery filter now cycles All / Super / Moves / Events / Abilities / Emotes, previews any slot's animation on your model, and you can share animations for any slot. The upload checker accepts all new slots, position/scale-only bones and the root bone.
### Changed
- The Animation Slots screen shows names without the slot prefix.

## [1.9.165]

### Added
**Custom animations everywhere.** The custom animation system now covers far more slots and does far more.

**Over 60 new slots** (Menu > Look > Animation slots, or Create > Animation slots)
- **Moves**, which loop while you're doing them: idle, walk, sprint, sneak, jump, fall, swim, climb, ride and sleep.
- **Events**, which play once: hurt, land, attack and use.
- **Every ability:** one slot each, all 40 (`ab_boost`, `ab_grand_slam`, `ab_chaos_spear`...). The animation plays
  when you use the ability, and held abilities (Boost, Cyloop, Slide, Drift, Light Speed Attack, Psychokinesis) loop
  while you hold them.
- **8 emotes:** press **O** to open the emote menu and play one.
- The Super slots (transform, homing, fly, run, revert, victory) are still in the Style screen.
- Ability animations, emotes and events take priority over move animations. Super keeps its own animations. Everyone
  nearby sees whatever you play.

**A much more powerful format**
- **Position and scale keyframes** on every bone, not just rotation.
- **A "root" bone** that moves, turns and scales your whole body, for flips, spins, hovering, growing and shrinking.
- **Keyframe interpolation:** linear, smooth (catmullrom or bezier) or step. Both Blockbench and Bedrock files work.
- **Sound and particle keyframes:** Blockbench effect tracks, or Bedrock `sound_effects` and `particle_effects`, using
  any sound or particle ID.
- **Options:** loop on or off, plus `"chaossuper": {"speed", "blend_in", "blend_out"}` for playback speed and how
  smoothly the animation fades in and out.

**Tools**
- The **Animation slots** screen: tabs for Moves, Events, Abilities and Emotes, click a slot to cycle through your
  animations, a play button to preview, and a live preview of you.
- The animations folder now includes **ANIMATION_SLOTS.txt**, which lists every slot, bone, channel and option.
- Name an animation `slot.anything` (for example `emote1.wave` or `ab_boost.myboost`) to offer it only for that slot.
  Unprefixed animations are offered everywhere.
- The server stores up to 80 slots (512 KB) per player.

## [1.9.164]

### Added
**25 more abilities, built to combo.** There are now 40 to pick 3 from.

**How the combos work**
- **LAUNCHED:** anything knocked into the air takes 50% more from every ability while it's up. Grand Slam and Spin
  Slash do double to it, and Spin Slash holds it up there longer. Launchers: Loop Kick, Wild Rush, Hammer Spin,
  Psychokinesis and Grand Slam, plus Cyloop, Blue Tornado, Stomp and Bounce.
- **MARKED** (glowing): Ring Toss, Sonic Wind, Spin Slash and Sonic Boom mark enemies. Chaos Spear and Chaos Snap hit
  marked enemies for double, then burst the mark on everything nearby.
- **SLOWED:** Time Break slows everything near you, and slowed enemies take 30% more.
- **Phantom Rush:** every ability hits 40% harder for 8 seconds.
- **Shields** (Sonic 3 & Knuckles): each absorbs one hit and changes your other moves. Press the shield's key again in
  midair for its action, like the originals.
  - **Flame:** your ability hits set enemies alight, and you're fire-proof. Midair action: Fire Dash.
  - **Aqua:** Stomp and Bounce splash wider, and you breathe underwater. Midair action: Bubble Bounce.
  - **Thunder:** pulls rings to you and zaps whoever hits you. Midair action: Thunder Jump.
- **Launches:** Spring Jump and Orange Rocket count as launches for Trick Combos.
- **Speed:** Spin Attack and Wild Rush hit harder the faster you're going.
- **Super:** makes every ability stronger.

**The new abilities**
- **Classic:** Spin Attack (Sonic 1), Insta-Shield (S3K), Flame, Aqua and Thunder Shields (S3K).
- **Shadow and friends:** Chaos Spear (Adventure 2), Chaos Snap (Shadow the Hedgehog), Ring Toss and Sonic Wind (Sonic
  Battle), Ring Burst and Hammer Spin (Heroes), and Tail Swipe (Adventure), which also swats projectiles back.
- **Frontiers:** Phantom Rush, Grand Slam, Loop Kick, Spin Slash and Wild Rush.
- **Wisps (Colors):** Spring Jump, Cyan Laser, Orange Rocket, Yellow Drill, Purple Frenzy (kills make it last longer)
  and Pink Spikes (spike aura, and you cling to walls).
- **Sonic '06:** Time Break, and Psychokinesis (hold to lift enemies, let go to hurl them).
- Boost, Homing Attack, Stomp, Bounce, Cyloop, Sonic Boom, Light Speed Attack and Blue Tornado now use these combo
  rules too.
- The loadout screen lays the 40 abilities out in four columns, and there's a new Guide page, "Ability combos", with
  example chains.

## [1.9.163]

### Changed
- **Every move is its own ability now.** Air Boost, Quick Step, Slide, Bounce and Trick Combos no longer come bundled
  with Boost or Stomp, or always on. Each one takes a slot, so there are **15 abilities** to pick 3 from:
  - **Boost:** hold to blast forward at top speed through enemies, whose melee bounces off you. It drains the boost
    gauge, which rings, defeats, tricks, parries and Cyloops refill. Super never runs out.
  - **Air Boost:** one dash forward in midair. It uses the boost gauge if you also have Boost, and is once per jump
    otherwise.
  - **Quick Step:** hop a lane to the side. Hold left or right as you press it (right if neither).
  - **Slide:** hold while moving to slide low along the ground, feet first, without losing speed.
  - **Stomp:** slam down in midair with a shockwave that knocks enemies up. No fall damage.
  - **Bounce:** slam down in midair and spring back up automatically. Press it again in the air to chain up to three
    bounces, each higher.
  - **Trick Combos:** after a spring or launch, press it in midair to flip (TRICK!, GREAT!, AMAZING!). Each trick
    refills the gauge. Tricks have their own key now, so they no longer clash with Clever's flight or Tough's glide,
    and every personality can use them.
  - Plus Homing Attack, Cyloop, Parry, Sonic Boom, Light Speed Attack, Blue Tornado, Drift and Double Jump.
- **The loadout screen** lays the abilities out in three columns. There's a new slide pose, and the Guide page is
  updated.

## [1.9.162]

### Changed
- **Ability loadout: pick 3.** Everyone now has three ability keys, **V**, **B** and **N** by default, and puts any
  ability in each slot (Menu > Abilities > Ability loadout).
  - Click a slot, then an ability. Picking one that's already in another slot swaps them. Hover an ability to see what
    it does and which game it's from.
  - The default loadout is Boost, Homing Attack and Stomp.
  - The slots show next to your hotbar with each key and ability, light up while held, and show their cooldowns.
  - The boost gauge only shows if Boost is in your loadout.
- **The Homing Attack is an ability now**, in slot B by default. Its old dedicated key starts unbound, but you can
  still bind it.
- **The Sonic camera key moved from N to M.** If you'd kept the old defaults, homing and the camera are moved off B
  and N for you automatically.

### Added
- **Five new abilities**, for ten in all:
  - **Sonic Boom** (Frontiers): fire a blue crescent that cuts through up to three enemies.
  - **Light Speed Attack** (Adventure 2): hold to charge, then let go to home through up to five enemies in a row,
    landing beside the last.
  - **Blue Tornado** (Heroes): spin up a cyclone that throws everything around you into the air.
  - **Drift** (Unleashed): hold while running fast to turn hard without losing speed, throwing off sparks.
  - **Double Jump** (Colors, Lost World): jump again in midair, once per jump.
- The rest are Boost (with Air Boost, Quick Step and Slide), Homing Attack, Stomp & Bounce, Cyloop and Parry. Trick
  combos are always on.

## [1.9.161]

### Added
**Boost-era moves from across the series.** Everyone can use them. They're under Menu > Look > Boost moves, and the
keys can be rebound.
- **Boost** (Unleashed, Generations, Forces): hold **V**.
  - You blast forward at top speed and plough through enemies, throwing them aside. Monsters' melee hits bounce off
    you while you boost.
  - It starts with a burst, a flash and a shake, and you get a crackling boost aura that everyone can see.
  - It drains the **boost gauge**, a Rush-style bar next to your hotbar. Rings, defeating enemies, tricks, parries and
    Cyloops refill it. Super never runs out.
- **Air Boost** (Generations): boost in midair for one dash forward.
- **Quick Step** (Unleashed): double-tap left or right while boosting to hop a lane over.
- **Slide** (Generations): crouch while boosting to slide low without losing speed.
- **Stomp** (Unleashed): crouch in midair to slam into the ground with a shockwave that knocks enemies up. No fall
  damage.
- **Bounce** (Adventure 2): hold jump as you land a stomp to bounce back up. You get up to three bounces, each one
  higher.
- **Trick combos** (Rush): after a spring or any big launch, tap jump in midair to flip (TRICK!, GREAT!, AMAZING!).
  Each trick refills the gauge.
- **Cyloop** (Frontiers): hold **U** and run a loop. Close it round enemies and everything inside is thrown up, hurt
  and weakened, and rings spill out of the loop.
- **Parry** (Frontiers): press **X** right as you're hit. The hit turns away, and the attacker is knocked back and
  staggered, with a "PERFECT PARRY" card.
- New poses for tricks and parries, a Boost gauge toggle in the HUD tab, and a Guide page.

## [1.9.160]

### Added
More customization.
- **HUD layout editor** (Menu > HUD > Move & resize HUD).
  - Drag the HUD panel anywhere on screen. It shows live while you move it.
  - Scroll or use the slider to resize it, from 50% to 250%.
  - Give it a dark backdrop, from none to solid.
  - Reset puts it back in its corner.
- **Fine-tune effects** (Menu > Effects > Fine-tune effects).
  - Strength and size sliders: camera shake, speed FOV, letterbox bars, title card size, cinematic shot length, Super
    glow, wind streak amount and length, and the speed that breaks the sound barrier.
  - Wind streak colour: white, your aura colour, or any colour.
  - Title card colour: each moment's own colour, white, or any colour.
  - Impact frames: dark, light or off.
  - Preview a title card, and Reset all.

## [1.9.159]

### Added
**Make it epic.** Wind, speed and cutscenes.
- **Wind streaks:** at speed, thin streaks of air whip past you in 3D. The faster you go, the longer and denser they
  get. In Super flight, two ribbons in your aura colour also spiral round you as you fly.
- **Wind roar:** a rush of wind that rises in volume and pitch with your speed.
- **Sound barrier:** hit top speed and the sound barrier breaks, with a shockwave ring of air, a sonic boom, a flash
  and a shake.
- **Cutscenes**
  - **Chaos Emerald:** picking up a new one gets a close orbiting shot, a flash in its colour, and a "CHAOS EMERALD"
    card with your count (3 / 7).
  - **All seven:** a long rising orbit while all seven emeralds circle you, with the card "THE SEVEN CHAOS EMERALDS"
    and "The power is yours."
  - **Boss arrival:** when anything with a boss bar shows up, the camera dollies from beside you toward it, looking
    up, with its name and "has appeared!".
  - **New places:** arriving in a shard, an era, space or the Void gets an establishing shot. The camera starts high
    above and swoops down to you, with the place's name (and the era: PAST or FUTURE).
  - Emeralds you already have when you log in don't replay their cutscenes.
- **New toggles** under Menu > Effects: Wind streaks, Wind roar, Sound barrier and Cutscenes. Cinematic camera still
  turns off all the camera shots.

## [1.9.158]

### Fixed
- **Sliding and wobbling near a Gravity Core.** A Planet-mode (or Repel) core pulled toward its own block. Placed near
  the surface instead of the planet's centre, it made the pull swing wildly with every small step right beside it:
  you slid toward it and rocked there, with your body and camera sinking into the ground while your hitbox stayed put.
  Round cores now pull toward the middle of the planet they're part of (every block connected to them), wherever the
  core block sits. A core on its own, or one with modifier lines, still pulls toward itself.

## [1.9.157]

### Fixed
- **Jittery Super flight at high framerates.** The flight lean and the flying poses read your speed only once a game
  tick, so your body snapped from angle to angle 20 times a second, which stands out at high FPS. They now ease
  smoothly every frame, for you and for other players.

## [1.9.156]

### Fixed
- **Crash when opening the Trail Editor from the Create tab:** "Cannot invoke Style$Data.trailSpec() because
  StyleClient.editing is null". It now opens through the Style screen the way the Look tab's trail button does, so
  your trail saves when you press Done there.

## [1.9.155]

### Added
- **Sky Projector:** a block that paints its own sky over everyone within its reach. The sky fades in and out as you
  cross the edge, and the fog takes the new horizon colour so the land blends into it. Use the block (creative or op)
  to set it up:
  - Presets: Green Hill, Sunset, Night, Space, Casino, Chemical, Ice Cap and Desert. You can also pick your own top and
    horizon colours with the colour picker.
  - **Stars** can be turned on for any sky. Some presets have them by default.
  - **Picture:** a PNG from `config/chaossuper/skies`, wrapped all the way round you (equirectangular panoramas work
    best). There's an Open skies folder button. Everyone who should see it needs the same file; anyone without it sees
    the colours instead.
  - **Reach:** 4 to 256 blocks.
  - Craft it from glass, light blue dye, a Chaos Shard and iron.
- **Levels built in the 2D editor get a Sky Projector** matched to their theme, covering the whole level.

### Fixed
- **Rings in editor-built levels** are now proper floating ring pickups. Before, they were loose ring items, which
  flew to players even outside the level.
- **Collected floating rings come back after a minute**, so levels can be replayed.
- **Skidding for a strangely long time:** coasting to a stop after a boost (a dash panel, a spring, Super speed) counted
  the whole slide as a skid. Now only the first moments of letting go skid, and speed above your top speed bleeds off
  quickly.

## [1.9.154]

### Changed
**Way more cinematic.** Big moments now get real camera work. The camera leaves your head, frames the shot, then eases
back to where it was. It also keeps itself out of walls.
- **Transformation:** the camera circles you low while the emeralds spin in. As the power bursts out, it snaps to a
  low hero shot from the front with a coloured flash, a screen shake, burst lines and the title card. The camera
  punches back, then slowly pushes in.
- **Superhero landing:** a low-angle shot looking up at you as you hit the ground, slowly pushing in. It comes with a
  flash, an impact frame and a heavy shake. The ground you hit now throws up a crater of its own blocks, and a
  shockwave ring rolls out.
- **Team Finisher:** a slow sweeping orbit around the target as everything goes off, with sonic-boom shockwave rings
  rolling outward.
- **Sovereign Decree:** starts over your shoulder, then cranes up high to look down on the ring of lightning.
- **Giga Comet:** low on the ground, looking up at the giant as the camera pulls back.
- **The Time Wardens:** a vertigo dolly-zoom, where the camera pulls back while the lens tightens, as they step out of
  time. **Pruned:** a spinning drop from high above.
- **Title cards** slam in big and settle, the line under them draws out, and the subtitle types itself out. Every shot
  has letterbox bars and a soft vignette.

### Added
- **New poses that everyone nearby sees:**
  - The superhero landing: you drop to one knee with a fist to the ground and your head bowed, then look up as you rise.
  - The power-up after transforming: arms flung wide and chest up, with a slow float.
  - The finisher strike: a straight punch.
  - The Decree: both arms raised, brought down with the lightning.
  - Getting pruned: flailing and spinning.
- **Create tab** in the Chaos Menu. Level Select, the 2D Level Editor, the Trail Editor, Presets, Animations & themes
  and the Guide are all in one place.
- **L** opens Level Select directly. You can rebind it in Controls.
- **Cinematic camera** toggle under Menu > Effects. Turning it off drops the camera shots but keeps the cards and
  effects.

## [1.9.153]

### Changed
Everything links together.
- **Acts and levels pay out.** An S rank earns a Chaos Shard. An S rank with 50 or more rings also earns a random Chaos
  Drive, as a Special Stage prize. An A rank earns 20 rings.
- **Your Comet Bots count in team-ups.** When you and your bots hit the same enemy, you build TEAM-UP combos and can
  land a Team Finisher, even playing alone.
- **The Shatterverse is full of everything else.**
  - Shard Echoes now also drop Chaos Drives, Hyper-go-ons and Topaz Serum.
  - The Barren Shard's future was wiped out by the Metal Virus, and Zombots roam it.
- **Time Wardens** now also drop Prism Shards and Chaos Shards.
- **Chaos Energy** (a Chaos Generator's reach, or a carried Chaos Emerald) recharges the Sovereign Gauntlet twice as fast.
- **Super on tracks:** Track blocks carry Super players 50% faster.
- **The Guide** has new pages: Levels & tracks, Eggman tech, the Metal Virus, the Shatterverse, Heroes & Wardens, and
  Gems. Each page points to how its system ties into the others.

## [1.9.152]

### Added
**Eggman tech, run on Chaos Energy, with Chaos Emeralds as fuel.**
- **Chaos Generator:** the heart of it.
  - Use a Chaos Emerald (or a Sol Emerald, or the True Emerald) on it to slot it in, up to 7. Emeralds are never used
    up, so they're endless power, but while they're in the generator nobody can use them to go Super.
  - Chaos Shards burn for 2 minutes each.
  - A running generator powers everything within 16 blocks, plus 2 more per emerald. Emeralds orbit inside it while
    it runs.
  - Sneak-use with an empty hand to take the emeralds back out. It also gives a comparator signal.
  - Craft it from iron blocks, redstone blocks, Chaos Shards and a diamond block.
- **Egg Turret:** when powered, it lasers the nearest hostile mob or Zombot it can see within 16 blocks, harder the
  more emeralds the generator holds.
- **Egg Warp Pads:** place two in a row and they link. Sneak on one to warp to the other, if it's powered. Craft 2 from
  ender pearls, iron and a Chaos Shard.
- **Chaos Emeralds as fuel**
  - Robot players and Comet Bots never run out of engine fuel while they're in a generator's reach, or while they
    carry a Chaos Emerald anywhere.
  - Virus Purifiers in a generator's reach clean twice as far.
  - Chaos Shards burn in furnaces (32 items each).

## [1.9.151]

### Added
- **Levels.** Named levels anyone can play. Each one has a start, a goal and best times.
  - Open **Level Select** from the Chaos Menu (the last page) to see every level, its author, whether it's 2D or 3D,
    and its record. Press Play to warp to the start; the act clock starts straight away.
  - Reach the goal to finish with your time, rings and rank. Die mid-level and you restart from the start.
  - Commands: `/chaossuper level create <name>` (the start is where you stand), `goal <name>`, `2d <name> on|off`,
    `play`, `quit` and `delete`. Only a level's author (or an operator) can change it.
- **2D mode.** In a 2D level you're locked to a plane like the classic games, with a side-on camera. A and D run, Space
  jumps, and the mouse doesn't turn you.
- **2D Level Editor** (Level Select > 2D Level Editor). Paint a level on a tile grid: ground, blocks, spikes, yellow and
  red springs, dash panels, updraft fans, rings, ring monitors, Motobugs, a Start and a Goal.
  - Pick a theme: Green Hill, Chemical, Casino, Ice Cap or Desert.
  - Press **Build here** and it's built into the world in front of you, running off to your right and 3 blocks deep,
    then saved as a 2D level. Building needs creative mode (or op), and it clears the space it's built in.
- **Running tracks**, boost-style.
  - **Track** blocks carry you along the way their arrows point and build you up to a fast run.
  - Double-tap left or right while on a track to **quick-step** a lane over.
  - **Track Kerbs** are red-and-white edging.
  - The **Track Paver**: switch it on, then run, and it lays a 5-wide road under you (3 track lanes between 2 kerbs)
    following the way you're heading, bridging gaps as it goes. In survival it uses Track blocks from your inventory.
  - Craft 12 Track from smooth stone, iron and redstone, Kerbs from red and white concrete, and the Paver from Track
    and iron.

## [1.9.150]

### Added
The Metal Virus expansion: a way to fight back, and more for the virus to throw at you.
- **Virus Purifier:** a block that cleans the metal out of the land within 12 blocks, a few blocks at a time. It also
  cures infected creatures that come near, and the virus can't take hold anywhere in its field. Craft it from iron
  blocks, amethyst blocks, a Chaos Shard and a diamond.
- **Topaz Serum:** drink it to cure the Metal Virus at any stage short of turning, then stay immune for 10 minutes.
  Craft 2 from a honey bottle, amethyst shards, a Chaos Shard and a glass bottle.
- **Zombot hordes:** once the virus reaches the Hive generation, packs of Zombots set out across the dark at night and
  come for players. They're bigger in later generations, and they won't start inside a Purifier's field.
- **Virus Cores:** at the Overlord generation, the infection grows hearts. A Core keeps pouring the virus into
  everything around it and is very hard to break. Destroy one and the metal burns back for 24 blocks, and the virus
  drops back a generation. Cores drop a Chaos Shard and a Metal Virus sample.

## [1.9.149]

### Added
Better visuals. Each one can be turned off under Menu > Effects.
- **Speed FOV:** your view smoothly widens the faster you go.
- **Super glow:** a pulsing glow round the edge of your screen in your aura colour while you're Super (first person).
- **Impact frames:** big hits flash a dark frame for an instant, with lines bursting out from the centre in your aura
  colour. This covers hits while Super, homing attacks, Team Finishers and superhero landings.
- **Gem beams:** dropped Chaos Emeralds and other gems shine a column of light in their own colour, so you can spot
  them from far away.

## [1.9.148]

### Added
- **Chaos Drives** (red, green, yellow and purple). Craft 2 from a Chaos Shard, 3 glass and a redstone, sugar, gold
  nugget or chorus fruit.
  - Use one for a 2-minute boost: red gives Strength II, green Speed III, yellow heals you and adds extra hearts, purple
    gives high jumps and slow falling.
  - Use one on your Comet Bot instead to give it 60 experience toward its next rank and a 5-minute boost.
- **Gaia Gems.** These work while they're anywhere in your inventory.
  - The **Light Gaia Gem** gives regeneration and haste in daylight. Craft it from gold blocks, sunflowers and a Chaos
    Shard.
  - The **Dark Gaia Gem** gives strength and night vision at night. Craft it from crying obsidian, echo shards and a
    Chaos Shard.
  - Carry both and the effects get stronger, plus you get Resistance at all hours.
- **Hyper-go-ons**, capsules of alien energy. Use one for a random burst:
  - **Cyan Laser:** blasts you forward through enemies.
  - **Orange Rocket:** launches you straight up, then you float down.
  - **Yellow Drill:** bores a tunnel ahead and gives a long Haste boost.

  Craft 2 from light blue and orange dye, blaze powder, glowstone dust and a Chaos Shard.

## [1.9.147]

### Added
- **Giga Comet.** Look straight up and sneak-use a Bot Remote to combine 3 or more of your Comet Bots (the remote's
  squad, up to 9) into one giant robot. Sparks link every bot to the one in the middle, and you get a "GIGA COMET" title
  card.
  - It grows with every bot inside, has all their health together, and hits harder and has more armor for each one.
  - It stomps the ground when its target gets close: a shockwave that throws monsters into the air.
  - You can pilot it like any other bot.
  - Do the same thing again to split it back apart, with each bot keeping its own health. If the giant is destroyed,
    the bots inside tumble back out at a quarter health; packing it into its core splits it first.
- **Bot ranks.** Comet Bots earn experience from what they defeat and rank up to rank 10, a little tougher and
  stronger with each rank. You get a message when a bot ranks up. Its rank shows in its status (right-click it with an
  empty hand) and is kept in its Bot Core when you pack it up.

## [1.9.146]

### Added
- **Cinematic hero moments.**
  - Finishing a transformation plays a title card: letterbox bars slide in and your form's name (or your custom name
    from the Look tab) appears large, with your name under it.
  - Superhero landings: land after a fall of 12+ blocks while Super, or sneaking, and you hit the ground with a
    shockwave. It throws back anything nearby and damages monsters, and the screen flashes.
- **Hero team-ups.** When two or more players hit the same enemy within a few seconds, each hit builds a TEAM-UP
  combo. The sixth hit sets off a **Team Finisher**: beams from every member meet on the target, and it and anything
  near it take a big burst of damage. The team gets a title card with everyone's names.
- **The Sovereign Gauntlet**, a new power set for an iron-fisted sorcerer-king. Craft it from 4 iron blocks, a book, a
  Chaos Shard and a netherite ingot.
  - Use: **Mystic Bolt**, a green bolt that pierces everything in a line and slows what it hits.
  - Hold 2 seconds: **Sovereign Decree**, a ring of lightning and a shockwave that hits everything around you.
  - Sneak-use: **Arcane Barrier**, a green shield that gives you heavy resistance and pushes everything back.
- **The Time Wardens.** Jumping through time and splitting off branches builds up your *variance*, and you get a
  warning as it nears the limit. Go past it and three Time Wardens step out of thin air to bring you in.
  - A Warden's hit can **prune** you to the Void at the End of Time: a dark island of debris from discarded timelines.
  - The Void lets you go after 90 seconds, or you can leave sooner by using a Pruning Staff there.
  - Wardens can drop their **Pruning Staff**. Hitting a creature with it prunes the creature into the Void.

## [1.9.145]

### Added
- **The Shatterverse is live.** A Prism Shard tears a rift to the next shard: the Neon, Maze, Sea or Barren Shard.
  Sneak-use it inside the Shatterverse to go back to where you came in. Craft your first one from a Chaos Shard, 2 amethyst
  shards and 2 glass; more drop from Shard Echoes and turn up in shard loot.
- **Every shard has its own timeline**: a Past, Present and Future, each its own world. Time Stones jump you along it
  one step at a time, and the Timeline screen and quick time keys show only that shard's timeline while you're there.
  - Neon Shard: in the past the city is still going up (brick, plain glass and scaffolding); in the future it's dark,
    crumbling and overgrown. The Neon Shard is always night.
  - Maze Shard: knee-high young hedges in the past, towering walls in the future.
  - Sea Shard: bigger islands in the past; in the future the sea has risen over them, leaving sunken chests and coral.
  - Barren Shard: still green in the past, with its towers whole; in the future it's dunes and stumps.
- **Shard Echoes** walk every shard: copies of the players on the server, with their skins and names. Some are friendly
  and some aren't, and they chat now and then. In a shard's past they're younger (and smaller); in its future they're
  older.
- `/chaossuper shatter <shard>` and `/chaossuper shatter home` (operators).

## [1.9.144]

- **Cube planets turn smoothly round their edges** (Mario Galaxy style). Gravity used to flip a full 90 degrees the moment you crossed an edge, which left the camera a quarter-turn off from your controls. Faces are still flat, but gravity now sweeps round each edge and corner over about three blocks, the same smooth way it does on round planets.
- **Auto-shaped planets** use the same rounded-box shape: flat faces matching the real block shape, with rounded edges, instead of pulling toward the middle like a sphere.

## [1.9.143]

- **Aim matches your view in gravity fields.** GravityEngine keeps your yaw and pitch relative to your own gravity, but ChaosSuper asked Minecraft for "where is the player looking" as if gravity were always down. The further round a planet you walked, the further off that got, up to pointing backwards on the far side. Everything ChaosSuper aims with now uses a gravity-aware look direction: homing attack, boosts and dashes, shields, gear, gem scans, robots, bot remotes and mining, artifacts, personalities and Vivecraft. Shown by the in-game gravity test: the old look direction drifted up to 177 degrees from the camera.

## [1.9.142]

- Behind the scenes: a hidden gravity debug log (/chaosgravdebug) and a "gravity" scenario for the automatic in-game test, to track down the camera and aim drifting apart in gravity fields. Also fixed the in-game test's launch, which tried to download GravityEngine's dependencies again.

## [1.9.141]

- **Super movement works in any gravity.** GravityEngine keeps your velocity in world directions, but ChaosSuper's own movement (speed boosts, momentum, jumps, wall runs, spin dash, drop dash, shields, boards) assumed "up" was +Y. On walls, ceilings and round planets, moving one way wiped out speed the other way, and jumps shot off along world-up, which made them far too high. That movement now runs in your own gravity frame, so up is your up. Ordinary ground is unchanged.
- **Camera in gravity fields:** the optional Sonic chase camera steps aside inside gravity fields, so it no longer fights the camera turning with you (the cause of the camera and controls drifting apart).

## [1.9.140]

- Fixed another GravityEngine hook that stopped servers from starting (swimming expected NeoForge's version of Minecraft). The automatic check now confirms every server-side GravityEngine hook fits plain Minecraft.

## [1.9.139]

- Fixed 1.9.138 not starting. A few GravityEngine hooks still expected NeoForge's changed version of Minecraft: the jump check, block friction, projectile deflection, and one name look-up. They now match plain Minecraft. A new automatic check boots GravityEngine on a real server and lists any hook that doesn't fit.

## [1.9.138]

- **New gravity engine: Mario Galaxy-style gravity.** ChaosSuper now runs on GravityEngine (ported from NeoForge to Fabric and bundled) instead of Gravity Changer. Gravity can point in any direction, not just the six block directions:
  - **Round planets, cylinders, rings and auto-shaped cores** pull toward their centre (or axis) from every side, so you can walk all the way round a small planet, and your body and view follow the curve.
  - **Cube, flat and zero-G cores** behave as before.
  - **Between planets in space,** there's still a gentle floaty pull.
- Movement, jumping, collisions (with a properly turned body), falling blocks, projectiles, swimming and syncing are all handled by GravityEngine.
- **ChaosSuper is now licensed GPL-3.0**, because it includes GravityEngine (GPL-3.0, https://github.com/The-Stray-Moon/GravityEngine). The port lives in the gravityengine/ folder.
- This is a big change, so expect some rough edges while it settles. Please report anything odd with gravity, movement or the camera.

## [1.9.137]

- **The Sonic camera glides instead of stepping.** It used to jump a little every game tick, because your speed (which sets the look-ahead, distance and height) only updates 20 times a second. Speed and the camera's offset are now eased every frame, so it moves smoothly at any frame rate without trailing behind at high speed.

## [1.9.136]

- Groundwork for the Shatterverse (not switched on yet): four shard worlds, the Prism Shard item, and Shard Echoes, which are fake players wearing real players' skins and names. Only the Prism Shard item shows up in game for now.

## [1.9.135]

- **Sand planets no longer crumble into the void.** Sand, gravel and other falling blocks now stay put in space and inside any Gravity Core field, because the planet's gravity holds them. Sand that was already falling in existing worlds settles back into blocks.
- **Space is much less laggy.** Every entity used to check every gravity core in space each tick, which is very slow with a sky full of planets. Far-away cores are now skipped with a quick distance check. Fewer falling blocks helps too.

## [1.9.134]

- **Fixed the camera going wrong around planets.** The curved view from 1.9.133 tilted the camera after the game had placed it, which in third person could put the camera inside your head and make flying look like tumbling. It has been removed, so the camera is back to normal. The smoother gravity from 1.9.133 stays: no flicker at edges, a short settle before turning, and eased turns.

## [1.9.133]

- **Gravity is smooth now:** no more flicker or snapping back and forth at planet edges. Three causes are fixed:
  - Plain downward gravity had no "stickiness", so standing near an edge could flip you every tick.
  - Gravity was judged at the middle of your body, which moves every time you turn, so one turn could cause another. It's now judged at your feet, which stay put.
  - A new direction now has to win for a quarter of a second before you turn.
- **Turns are eased:** each gravity turn takes about half a second instead of snapping.
- **Curved gravity is back (for your view).** On round planets, cylinders, rings and auto-shaped planets, the camera follows the planet's real curve and glides as you walk, so going round a planet feels curved. Gravity itself still pulls along one of the six block directions (a limit of Gravity Changer), but those turns happen underneath the smooth view. Cube and flat fields keep straight views. Client setting: curvedView. It's off automatically in VR.

## [1.9.132]

- **Fixed "Upload failed (HTTP 413)" when sharing themes.** The free upload relay only takes files up to 2 MB, so themes bigger than that were refused. Themes now go up in pieces under 2 MB and the gallery check joins them back together, so anything up to the 8 MB limit uploads. The upload messages also say plainly when the relay's limits are hit (about 20 MB per 3 hours, or too many uploads at once).

## [1.9.131]

- **Fixed a crash when previewing or playing your own theme** whose file name has capital letters, spaces or other symbols (like "CacoPhony.ogg"). Any file name works now, for previews and while you're Super, and servers accept those names as your theme too.

## [1.9.130]

- **Fixed a server crash when using the homing attack** (NoClassDefFoundError: class_746). The VR compatibility code had a client-only check mixed in with code the server also runs, so the server tried to load a client class. That check now lives in a client-only class.
- **Server safety check on every build.** Each build now scans all the code that runs on servers and fails if any of it touches client-only code, so this kind of server crash can't ship again.

## [1.9.129]

- Uploads (animations, themes and presets) now show up in about 5 minutes instead of 15: the gallery check runs every 5 minutes. GitHub can sometimes start it a few minutes late when it's busy.

## [1.9.128]

- New client commands: /chaosstyle trail (opens the trail editor) and /chaosstyle colour (opens the colour picker). The automatic game test now screenshots both.

## [1.9.127]

- **Colour picker.** Every colour option (aura, trail, spin sparks, and each colour in a custom trail) now has a full picker: a saturation/brightness square, a hue bar, a hex box (#RRGGBB), R/G/B sliders, 16 swatches and your recent colours. On the Look tab it's the ■ button next to Aura colour and Trail colour. The Spin button opens it directly, and "Form's own" goes back to the default.
- **Trail editor** (the ✎ button next to Speed trail). Build your own trail, which becomes your "custom" trail and everyone sees it:
  - **Particle:** 20 kinds, including dust, fading dust, sparks, end rod, flame, soul flame, snow, bubbles, petals, hearts, notes, glow, portal, ash, smoke, totem, witch, crit, enchant and cloud.
  - **Colours:** up to 4, shown as Solid, Gradient, Cycle, Rainbow or Random.
  - **Sliders:** size, spread, density and drift (up or down).
  - **At:** feet, waist, head or whole body.
  - **Shape:** line, helix, double helix, zigzag or scatter.
  - **When:** running fast, any movement, or only while Super.
  - A live preview, and Reset. Custom trails are saved in presets too.
- **Theme gallery:** when you have no theme of your own to share yet, it now shows "Open my themes folder" and Reload in place of Share and Upload.

## [1.9.126]

- The sparkle colour option on the Look tab is now labelled "Colour", so it isn't cut off.

## [1.9.125]

- **Style presets** (Presets button, top right of the Style menu). A preset is your whole look in one: colours, trail, extras, animations, form name, and the Super theme for every form.
  - **Save** as many looks as you like and switch between them with **Apply**.
  - **Copy code** gives a short code (CS1-...) to paste in chat or send to a friend. **Paste code** adds one someone shared with you.
  - **Online:** browse, search and apply presets other players shared, or **Save to mine**. **Upload** shares yours straight from the game under your Minecraft name, like animations and themes.
- **More Look options:**
  - **Sparkles colour:** form's colour, white, gold or rainbow.
  - **Burst:** an extra burst when you transform (ring, pillar, stars or petals).
  - **Hover:** rings, wind or sparks swirling under you while you fly Super.
  - **Spin:** the colour of the sparks you throw off while spin dashing.
- The Look tab is tighter: the Super form name box sits right under the colour options.
- New client commands: /chaosstyle presets (and presets online).

## [1.9.124]

- **More Look options** (Style menu > Look). Everyone sees them:
  - **Trail:** short, normal or long speed trail.
  - **Aura:** off, small, normal or big.
  - **Pulse:** how the aura breathes (calm, normal or wild).
  - **Steps:** footprints while Super (sparks, rings, petals, embers, snow or bubbles).
  - **Sparkle:** sparkles drifting around you while Super (off, some or lots).
- **Works with player-model mods:**
  - **Emotecraft, Better Combat and other Player Animator mods:** their animations win while they play, so emotes and attack swings aren't overridden by Super poses.
  - **Entity Model Features and Fresh Animations:** EMF pauses its own animations on a player while a Super pose plays (transforming, homing, flying, victory...), so the pose shows through.
  - **Figura, 3D Skin Layers, First-person Model, Not Enough Animations:** poses go on the vanilla model parts these read from.

## [1.9.123]

- Music tab: the forms are now paged, 8 at a time with < Forms / Forms >, so they no longer run into Save and Cancel on small windows.
- The theme gallery fits small windows: fewer rows when there's less room, and the share row is no longer cut off. The rights box now reads "It's mine to share".
- Fixed the Metal Sprout item model (it showed as a missing model).

## [1.9.122]

- The animation and theme galleries reload every time you open them, so new uploads show up without restarting the game.
- The animation gallery's messages ("Sent!", "Downloaded!") no longer overlap its buttons.

## [1.9.121]

- **Music tab in the Style menu.** Turn Super themes on or off, hear other players' themes, and pick a theme for every Super form, each with a Listen button.
- **Your own Super themes.** Drop .ogg music files into your themes folder (Music > Folder) and they show up in every form's list with a ♪. They stream straight from the folder, so long tracks are fine.
- **Online theme gallery** (Music > Online). Search, listen and download themes other players shared, all in game. **Upload** sends one of yours straight from the game under your Minecraft name (8 MB max, Ogg Vorbis), after you tick "I made it / may share it". A check every 10 minutes adds good ones for everyone.
- When someone is playing a gallery theme you don't have, it downloads by itself so you hear it too (client setting downloadThemes).
- The gallery starts with an original example theme, "Emerald Rush" (an upbeat chiptune loop, made for the mod).
- New client commands: /chaosstyle 4 (Music tab), /chaosstyle themes.

## [1.9.120]

- Added an in-game upload test to the automatic client test: it presses Upload in the Online gallery, runs the gallery check, and confirms the animation shows up.
- New client command /chaosstyle gallery upload (opens the gallery and uploads your selected animation).

## [1.9.119]

- **Sharing animations happens entirely in game.** Press Upload in the Online gallery and your animation is sent straight from the game, under your Minecraft name. There's no browser, no account, and you never need to visit GitHub. It goes through a free relay (ntfy.sh), and a check that runs every 10 minutes validates it (slot, name, bones, length, size, at most 5 per person per check) and adds it to the gallery. It shows up for everyone in about 10-15 minutes; press Refresh to see it.
- Browsing, previewing and downloading were already all in game.
- The upload relay is a client setting (galleryUploadUrl) if it ever needs to move.

## [1.9.118]

- The mod no longer links to its GitHub repo (the homepage and source links in Mod Menu are gone).
- The GitLab gallery kit is now a single file to paste in (tools/gallery-gitlab/.gitlab-ci.yml): it sets up the gallery itself on its first run.

## [1.9.117]

- The animation gallery's Done button moved to the top right, so it no longer overlaps the Share row.

## [1.9.116]

- **The animation gallery can live on GitLab.** Set galleryRepo to "gitlab:owner/project" (with galleryBranch "main") and Online reads from that GitLab project. Upload then opens a pre-filled GitLab issue.
- A starter kit for hosting it there is in the repo under tools/gallery-gitlab: the gallery files, a scheduled import job that checks uploaded animations and adds them, and SETUP.md with the steps.

## [1.9.115]

- **Switching the gallery** is one setting in the client config (config/chaossuper-client.json):
  - galleryRepo and galleryBranch point it at any public GitHub repo and branch with the same layout.
  - galleryIndexUrl points it at an index.json on any other free host instead (GitLab, Codeberg, GitHub Pages, jsDelivr and so on).
  - galleryShareUrl sets the page Upload opens on such a host.

## [1.9.114]

- **Online animation gallery.** Style & Super forms > Animations > **Online** lets you browse animations other players have shared.
  - Search by name, tag or author, filter by slot, and click one to preview it on yourself.
  - **Download** saves it to your animations folder, ready to pick, star and all.
  - **Share** your own: pick one of your animations and press **Upload**. It opens a pre-filled "Share an animation" form on GitHub in your browser (a free account is needed to post). The animation is also copied to your clipboard. An automated check validates it (slot name, bones, size, that it really is an animation) and adds it to the gallery within a minute or two, then closes the form with a note. If something's wrong, it says what, and checks again when you edit the form.
  - The gallery is the "animations" branch of the ChaosSuper GitHub repo. Browsing and downloading need no account and cost nothing. To switch to approving uploads by hand, set the repository variable ANIMATIONS_MANUAL=true and label submissions "approved".
- The animations row is now: Folder, Template, Reload, Online.

## [1.9.113]

- The animation folder buttons are no longer cut off: they now read "Open folder", "Template" and "Reload".
- The template model is also in the GitHub repo as templates/chaossuper_template.bbmodel, so you can download it without opening the game. It has all 38 built-in animations.

## [1.9.112]

- **Custom animations.** Make your own animations in Blockbench and use them in place of any built-in one.
  - Put a Blockbench project (.bbmodel) or a Bedrock animation file (.animation.json) in config/chaossuper/animations. The "Your animations folder" button in Style > Animations opens it.
  - Name each animation after the slot it's for: transform.*, homing.*, fly.*, run.*, revert.* or victory.* (for example victory.backflip). It then shows up in that list with a star. Animations without a slot name show up in every list.
  - Bones (rotation keyframes, linear between keys): head, body, rightArm, leftArm, rightLeg, leftLeg.
  - Preview them in the menu like any other animation. Once you save, the server stores them (up to 24 KB each) and everyone sees them, including after restarts.
  - Reload re-reads the folder, and its tooltip shows the last problem if a file couldn't be read.
- **Template model.** "Export template" (or /chaosstyle template) saves chaossuper_template.bbmodel: the player model with the right bones and every built-in animation in it (all 38), sampled from the game, as a reference and starting point. Open it in Blockbench, copy one, change it, and rename it to your slot.

## [1.9.111]

- **Style menu tidied up after looking at test screenshots.** Rows are tighter, so the animation list and victory pose no longer collide with Save and Cancel. The preview panel is taller, the Chaos Control button is no longer cut off ("Chaos: Time stop"), and the "Others see it once you save" note sits beside the buttons instead of on top of them.

## [1.9.110]

- **More animations to pick from** (Style & Super forms > Animations, each with a preview):
  - Transform: point to the sky, meditate (legs folded, hands together, rising).
  - Homing attack: axe kick, drill.
  - Flying: dive bomb, swimming through the air.
  - Running: skating, hands behind head.
  - Reverting: drop to a knee, wave goodbye.
  - Victory poses: salute, peace sign, point ahead, wave.
- /chaosstyle [tab] [preview] [variant] opens the Style menu straight to a tab (used by the automated screenshots).

## [1.9.109]

- **Abilities tab in the Style menu.** Every ability and move switch now lives in Style & Super forms > Abilities: Chaos Control mode (time stop, Warp, Time Warp, Phantom) with a "Use it now" button, Sonic flight, Sonic running, run on water, momentum for all, wall run & jump, Drop Dash, peel-out dash and skydiving. The Chaos menu's Abilities tab and Controls tab have buttons that open it. The Controls tab keeps the speed and turn sliders, keybinds and the timeline.
- **Quick time-jump keys.** "[" jumps one era back and "]" one era forward along the natural timeline: Dawn of Time, Primordial, Past, Present, Future. From a side era you step from the era it branches off (Kingdom counts as the Past, the Futures as the Future, and so on). The usual time-travel rules and unlocks still apply. Rebind them under Options > Controls > ChaosSuper.

## [1.9.108]

- **Style & Super forms: a proper menu.** The style screen is now a full menu with a live preview of you on the left, turning slowly and showing your choices as you make them. It has three tabs:
  - **Look:** aura colour, speed trail and trail colour (with an animated sample of the trail under the preview), and your Super form's name.
  - **Animations:** alternate animations for every big action, each with a play button that runs it on your preview:
    - Transform: curl and burst, power-up roar, calm rise, or spin up.
    - Homing attack: spin ball, flying kick, or dive punch.
    - Flying: one arm forward, both arms forward, arms back, or relaxed.
    - Running: arms-out lean, arms back, pumping arms, or normal.
    - Reverting: tired slump, shrug, dust off, or none.
    - Victory pose.
  - **Super forms:** everything about the forms moved here from the Chaos menu: form skins, Super themes, the energy aura, golden skin, Hyper rainbow, emerald orbit, orbit while Super, showing and tinting form skins, and aura opacity.
- Nothing changes for anyone else until you press Save, and everyone sees your animations too.
- The Chaos menu's first tab now opens this with one big "Style & Super forms..." button.

## [1.9.107]

- **Your Style.** A new "Your style..." screen in the Chaos menu lets you make your Sonic your own. Everyone on the server sees it, and it's saved with your character.
  - **Aura colour:** pick your Super aura and glow colour (Speed Blue, Super Gold, Rival Red, Psychic Cyan, Rose Pink, Fox Orange, Guardian Crimson, Emerald Green, Royal Purple, White, Shadow Black) or keep each form's own.
  - **Speed trail:** what you leave behind when you run fast. Choose a classic streak, rainbow, sparkles, flames, lightning, rings or afterimages, or turn it off. It has its own colour, or follows your form's colour while Super.
  - **Super form name:** name your transformation, and it shows instead of the usual "Super" when you transform.
  - **Victory pose:** finger wag, thumbs up, arms crossed, a spin, or a flex, struck right after you transform. Use /chaossuper pose any time.

## [1.9.106]

- Another build fix for the automated in-game test (one more of Gravity Changer's libraries). The mod itself is unchanged from 1.9.104.

## [1.9.105]

- Build fix for the automated in-game test, which couldn't start since Gravity Changer was bundled (its libraries weren't available in development runs). The mod itself is unchanged from 1.9.104.

## [1.9.104]

- **The Metal Virus takes everything else too, slowly.** Blocks it has no metal version of (stone, sand, ores, glass, wool colours and anything from other mods) now get wrapped in a Metal Shell: the block keeps its exact shape, but over about a minute its look drains to monochrome steel, its own light and dark kept but the colour gone.
  - This is much slower than the virus's other spread, and shells keep spreading, just slowly.
  - Breaking a shell gives the original block's drops. Curing (a Super's burn or a Warp Topaz) turns it straight back.
  - Blocks with storage or machinery (chests, furnaces and so on), fluids and unbreakable blocks are left alone.
  - Config: power.virusShells (on by default). Per-dimension switches still apply.
- **Vivecraft (VR) support, first steps.** ChaosSuper detects Vivecraft and works with it without needing it.
  - In VR, abilities aim where your main hand points, not just where your head looks: homing attack targeting, Chaos Spear and blasts, form abilities, the Knight's Blade, the Inhibitor Ring, and the Grapple Gun (its line now leaves from your hand).
  - The 3D-Sonic chase camera and the switching camera turn themselves off in VR, so nothing moves your headset's view.
  - Your keybinds (Chaos Control, transform, abilities) can be bound to controller buttons in Vivecraft's controls menu like any other key.

## [1.9.103]

- **Metal Virus spread per dimension.** A new "virusDimensions" page in the server settings menu (and in the config file) has an on/off switch for every dimension the server has: the Overworld, the Nether, the End, every ChaosSuper era, space, player-made time branches, and any dimension from other mods, including ones created while the game is running (they're added the moment they load). Every dimension starts **off**. While a dimension is off, the virus can't spread there: no blocks turn to metal, no liquid metal, no structures, and no new infections. This replaces 1.9.100's single "metal virus in overworld" setting.

## [1.9.102]

- **Fixed: fully infected players couldn't be cured.** Before 1.9.99, the virus's last stage turned players into plain robots, which nothing undid except an operator's /chaossuper human. A Super player's burn (stand close while Super) or a Warp Topaz now gives those players their bodies back. Only plain, unnamed robot bodies count, so robots people built on purpose are left alone.
- **Fixed: dying cleared the infection but left you looking metal.** The metal skin now clears when you die, as the infection does.
- Metaloids (1.9.99 and later) are cured the same way: by a Super's burn, a Warp Topaz, going Super themselves, or time travel.

## [1.9.101]

- **The metal skin is made from your own skin.** Infection and Metaloids no longer cover you in generic steel plates. Your own skin is turned monochrome and tinted a slight colour of its own (each player's virus is a little different), with a brushed-metal sheen over it.
  - It still spreads pixel by pixel from a few spots until all of you is metal.
  - It works with HD skins and custom form skins, and updates if your skin changes.

## [1.9.100]

- **New config: "metal virus in overworld"** (power.metalVirusInOverworld, default **false**). While it's off, the Metal Virus can't spread in the Overworld: no blocks turn to metal, no liquid metal pours, no structures rise, and nothing new gets infected there. The virus still works everywhere else (the Past, the Futures, space and so on). Turn it on to let the Overworld be infected too.

## [1.9.99]

- **Players become Metaloids, not robots.** When the Metal Virus finishes with a player, they're no longer turned into a robot. They become a Metaloid: still themselves, with their own skin, but fully metal. They're heavy and slow, and they spread the virus to whoever they touch.
  - A Super player's metal burn turns them back (stand close to them while Super), as does a Warp Topaz, going Super yourself, or time travel.
  - Mobs still become Zombots.

## [1.9.98]

- **The Metal Virus shows on your skin.** Once infected, your skin turns to metal pixel by pixel. It starts from a few spots and creeps outward, unevenly, over your skin and its outer layer, until there's nothing of you left showing when the virus finishes. It's brushed steel plates with the odd rivet and seam, and it works with both classic and slim skins and with custom form skins.
  - Everyone sees it on everyone, updated every second.
  - It stays as you are when you log back in, and clears the moment you're cured (Super, a Warp Topaz, or burned off by time travel).

## [1.9.97]

- **Fluid Metal: a real liquid.** When the Metal Virus reaches water, the water source blocks become Fluid Metal, a proper fluid. It flows (more slowly than water), fills and empties with buckets, and you swim in it like water. Leftover flowing water drains away.
  - Wading in infects you, unless you're immune (Super, a machine, creative).
  - It spreads the virus into the blocks it touches.
  - Curing turns it back into water.
  - Water cauldrons are emptied too.
  - The Bucket of Fluid Metal is in the Robots & Villains tab.
  - The thin layer of liquid metal that pours across tops of blocks is unchanged.

## [1.9.96]

- **Fixed: opening the timeline (time jump page) crashed the game.** The new Metal Future era had no name or colour on that screen.
- **Paradox aftertrail.** A Paradox Super leaves a ribbon of shifting prism colours hanging in the air behind them wherever they move. Everyone sees it, and while time is stopped it stays frozen in place.

## [1.9.95]

- **Real time stops, built on Time Control.** The Time Control mod (CC0, by xHyroM) is now bundled inside ChaosSuper, like Gravity Changer, so there's nothing extra to install.
  - **Chaos Control:** the whole world truly freezes for its duration (mobs, projectiles, water, redstone, other players), and only you can move. The duration and ring cost are the same as before.
  - **Paradox:** while you're in the form, time is stopped for everyone but you, and you move at walking speed through the frozen world.
  - Only one person can hold time at once. If someone already is, Chaos Control and Paradox fall back to the old freeze bubble and slow bubble.
  - Config: chaosControl.useTimeControl and forms.paradoxUsesTimeControl switch back to the old effects.
  - Time Control's own items and commands come with it.

## [1.9.94]

- **Creative inventory split into six tabs:** Emeralds & Gems, Gear & Items, Zones & Level Blocks, Space & Gravity, Robots & Villains, and Time & More.
- **All Sonic abilities work in any gravity again:** boost, wall runs, loops, Drop Dash and the rest. (Gravity Changer keeps movement in your own frame, so they work on any face.)
- **Space:**
  - It now starts 15 blocks above the Overworld's build limit (y 335 normally), not y 5000. Falling back out drops you just under the build limit with slow falling.
  - No clouds in space.
  - Low gravity between planets: floaty jumps and slow falls (planets still pull normally).
  - Drifting asteroids between the planets: small rocks of stone, cobblestone, andesite, tuff or ice, studded with iron, copper, gold, diamond and Chaos Ore.
  - Rare abandoned stations: small iron rooms with windows, a light, their own gravity (a Gravity Core in the floor), and a supply chest with rings, Chaos Shards, glass, food, Gravity Modifiers, iron and Star Grass.
  - Arriving in space with nothing under you puts a small glass landing pad under your feet.
- **Metal Virus:**
  - It now infects things people build with: planks, wool, bookshelves, crafting tables, barrels and hay become Metal Plating; cobblestone, stone bricks, bricks and mud bricks become Metal Bricks. Water turns to liquid metal.
  - At high stages (generation 2+, faster at 3) it slowly raises structures of its own, a block at a time: pillars, walls, spires, arches and little houses with doorways and windows.
  - A Super's metal burn reaches further the stronger the form (up to 10 blocks for blocks, 24 for infected creatures).
  - Time travel burns the virus out of you, but a trace slips on ahead in time.
- **New era: the Metal Future.** It opens once someone time-travels while infected. Everything living there, and most of what was built, has turned to metal, with metal towers and pillars rising everywhere. Reach it from the Present like the other Futures.
- **Quality of life:**
  - Changing a Gravity Core's settings shows its reach as an outline of particles (rings, or a box for Auto, or the ring path for Orbit).
  - Ops: /chaossuper space takes you straight to space.

## [1.9.93]

- **Gravity rebuilt on Gravity Changer.** ChaosSuper's own planet-walking code is gone. Gravity Cores now drive the Gravity Changer mod (MIT licence, by Gaider10, Fusion Flux, qouteall and others), which is bundled inside ChaosSuper with what it needs (Cardinal Components, Cloth Config). There's nothing extra to install.
  - Players and mobs turn properly in every field: hitbox, eyes, view, controls, rendering and collisions are all done by Gravity Changer, so no more sinking into walls, flashing views, slidey movement, broken sprinting or lost controls.
  - Gravity is still one axis at a time. Changing direction plays Gravity Changer's smooth rotation.
  - Walking off an edge still swings you round onto the next face.
  - Core strength now scales gravity (strength 4 = normal), and Zero-G really switches gravity off.
  - Springs, dash panels and rings already point the right way on any face.
  - Orbit mode, Gravity Modifiers, Auto mode and every other core mode work as before.

## [1.9.92]

- **Fixed: getting stuck on edges.** Walking off the edge of a face used to switch gravity to the next face while you were still hanging past the edge. The new gravity then pulled you back over the old face, which switched it back, so you flickered at the edge forever (the camera got stuck halfway too). Now when you walk off an edge you swing 90 degrees round it onto the next face, keeping your speed, and gravity stays with the face you're on. A planet can be run all the way round in any direction.
- **Fixed: vision flashing with the block you're standing on** in first person. Vanilla checks "is your head in a block" straight up from your feet, and on a wall that's the wall itself. It now checks along your own up.
- **Mobs and other entities turn with gravity too**: they stand up from whatever face they're on.
- Your body now turns with gravity even if Super poses are turned off.
- **New Gravity Core mode: Orbit.** Mobs, items and other entities (not players) are drawn onto a ring round the core, at half its reach and square to its facing, and swept round it. Use redstone to set the speed (strength 1 to 8), the compass to tilt the ring, and crouch-use for the size.

## [1.9.91]

- **No more sinking into walls.** In a sideways field, your hitbox now really turns with you. Standing on a wall, your body sticks out of it its full height instead of being an upright box half inside it. Your eyes, aim and reach turn too, and other players' bodies stand properly on their surface.
- **Less slidey.** Walking on any face now grips the ground: you stop when you let go of the keys. Only real boosts (dash panels, springs, spin dash) carry momentum, and they ease off faster when you're not holding a direction.
- **Sprinting works in gravity fields.** Vanilla kept cancelling it on walls because it thought you were walking into them. Sprint now follows the sprint key (or double-tap) inside a field.
- **Going from a side back to upright works.** When you walk over an edge and have nothing under you for a moment, gravity lets go of the old direction so the next face can take over, instead of clinging to the wall. Changing faces swings you round the middle of your body rather than shoving you into the new surface.

## [1.9.90]

- **Gravity Modifier.** A block that shapes a Gravity Core's pull. Build modifiers in a line or a platform touching the core (each touching the next, face to face, up to 255), and gravity comes from every block of it equally. You always fall toward the nearest one, straight along an axis.
  - A line makes a beam you can walk along any side of.
  - A platform makes a flat world with gravity on both faces.
  - Any shape works: rings, crosses, letters.
  - The field reaches the core's size setting from every modifier, not just from the core.
  - Works with the Planet, Repel, Cube, Cylinder and Ring modes. (Plane and Zero-G ignore it, and Auto reads the whole build anyway.)
  - Crafted from iron, Chaos Shards and an ender pearl (makes 8).

## [1.9.89]

- **Gravity is now axis-only.** Gravity Cores only ever pull straight down, up, north, south, east or west, never at an angle, so every surface is flat ground. A planet is walked face by face, like a cube. At edges, gravity sticks with your current direction until you're clearly over the next face, so it doesn't flicker.
- **Fixed: Gravity Cores permanently messing up your movement.** The view's tilt could get left slightly twisted after leaving a field, which made your controls and camera disagree forever. The tilt is now worked out fresh every tick and snaps exactly back to normal when you leave. Flying also turns the tilt off.
- **New Gravity Core mode: Auto.** It reads the blocks built round the core (everything connected to it) to work out the world's size and shape, and pulls you onto whichever surface is nearest along an axis. Build any shape, even an L, a tower or a bridge, and walk on every side of it. The field reaches (size setting) blocks past the build. It rereads the build every 10 seconds.
- **Star Grass.** Grass that grows on whichever side is up: on a planet it faces away from the pull, and elsewhere it faces the side you placed it on. It spreads over nearby dirt the same way and dies back to dirt if covered. Grassy planets in space use it. Crafted from 4 grass blocks and a Chaos Shard (makes 4).
- **Space lag fixes:**
  - The gravity pass now goes over the world's entities once per tick, not once per planet per tick, which was the big slowdown with many planets loaded.
  - Space no longer has sky light, which removes most of the lighting work when planets are built (it's lit evenly instead).
  - Planet building takes at most 4 ms per tick (was 8).

## [1.9.88]

- **1.9.87 rolled back for now.** Insta-Shield, the Super Peel Out dash, the Burst and Hover guns, Soul Parry, Excalibur, themed rifts and rift jumping are removed.
- **Quality of life:**
  - **Item info:** hold Shift over ChaosSuper items and blocks (springs, dash panels, monitors, rail posts, the Gravity Core and more) to see what they do and how to use them.
  - **Recipes:** every ChaosSuper recipe is unlocked in the recipe book when you join.
  - **Ring magnet:** loose rings drift to you from 3 blocks away. Rings knocked loose by a hit still fly first, as before.
  - **Low-ring warning:** while you're Super, a warning sound and message when you're down to 10 rings or fewer.
  - **Safe revert:** dropping out of a form in mid-air gives you 6 seconds of slow falling, so running out of rings mid-flight no longer kills you.
  - **Death point:** when you die, chat tells you where (click the coordinates to copy them).
  - **Lives reminder:** your extra lives are shown when you join.
  - **/chaossuper help:** lists the main commands. Click one to type it.
  - Each can be turned off in the server config (sonic section): ringMagnet, lowRingWarning, safeRevert, deathPoint, unlockRecipes.

## [1.9.86]

- **Drop Dash.** Jump, then press and hold jump again while you're in the air. Sparks mean it's revved. Land still holding jump and you rocket off the way you're facing, faster when Super, keeping any speed you already had. Toggle: dropDash in the client config.
- **Grapple Gun.** Use it on any block up to 40 blocks away to get yanked there, keeping your momentum, so you can swing from point to point. Crafted from string, iron, a Chaos Shard and a tripwire hook.
- **Knight's Blade.** A Chaos-tier sword with a Soul gauge: every kill with it adds a soul (up to 10).
  - Use: Soul Dash, a lunge that cuts through everything in front of you. It's stronger while you have souls (costs 1).
  - Crouch + use with a full gauge: Soul Surge, a huge slash all around you that knocks everything back.
  - Crafted from an iron sword, two Chaos Shards and two gold.
- **Shatter Rifts.** Every few in-game days (about 4), a crack into another world may open near you in the Overworld. For 45 seconds, mobs from elsewhere come through (blazes, endermen, wither skeletons, piglin brutes, vexes and more). Then it seals and leaves Chaos Shards and rings. Ops can open one with /chaossuper rift. Config: shatterRifts, riftDays.

## [1.9.85]

- **Extra lives.** Every 100 rings you hold earns a 1UP, up to 9 (banking 200 rings earns two). When you'd die, a life is spent instead: you get back up with half health and a few seconds of protection. Dropping rings and picking them up again doesn't earn more; you have to reach a new hundred. /chaossuper lives shows your count.
- **Homing combos.** Chain homing attacks without landing to build a combo ("Homing x5"). When you land or the chain ends you get a rank (Nice, Great, Awesome, Outstanding, CHAOS!) and rings: the number of hits squared, up to 100.
- **Chaos Storms.** Every few in-game days (about 3, on average), a storm may roll in over a player who's outdoors in the Overworld. For a minute, rings rain down around everyone nearby, with sparkles and harmless lightning, and now and then a glowing Chaos Shard. Ops can start one with /chaossuper storm.
- Config (sonic section): extraLives, maxLives, homingCombos, chaosStorms, stormDays.

## [1.9.84]

- Small fixes.

## [1.9.83]

- Small fixes.

## [1.9.82]

- **Everything works on planets:**
  - Dash panels, launch rings, boost pads, bumpers and fans push along the planet's ground and away from its core, not along the world's axes.
  - Speed is kept on planets: a dash panel, spring or spin dash carries you, easing off slowly instead of stopping dead.
  - New: spin dash on planets. Crouch to rev up, then let go.
  - Grind rails and homing attacks now take over from planet gravity while they run, so they don't fight it.

## [1.9.81]

- **The view works on planets.** Inside a Gravity Core field your whole view turns with your "up", so walking round a planet you see the ground under your feet and the sky above, all the way round.
  - The view rolls smoothly as you go (it never snaps or flips), then rights itself when you leave the field. It works in third person too.
  - Your aim and crosshair turn with it, so you can mine, place and fight on any side of a planet.
  - Your body turns too, so other players see you standing on the side or underside of a planet.
- **Sonic stuff works with gravity:**
  - Super forms run much faster round planets (more with power), jump higher, and steer better in mid-air. Speedy runs faster too.
  - Springs launch you away from the planet's core instead of straight up.
  - Flight still works normally in a field.
  - The flat-world Sonic physics (running, wall runs, loops) steps aside on planets so they don't fight the field.

## [1.9.80]

- **Wall runs and loops are synced:** other players now see you lean round loops and run up walls, not just you.
- **Gravity Core** (new block): its own gravity, Mario Galaxy style. Build a planet round one and walk all the way round it.
  - Your keys move you across the ground whichever way up it is, jump pushes you off it, and there's no fall damage inside a field.
  - Mobs, items and arrows fall toward it too.
  - **Modes** (use the core to cycle them):
    - Planet: toward the core.
    - Cylinder: toward a line.
    - Ring: toward a circle (a donut world).
    - Cube: toward the nearest face.
    - Plane: one direction, any way up, for walking on walls and ceilings.
    - Repel: pushes away.
    - Zero-G: no gravity at all.
  - **Settings:** sneak-use changes the reach (8 to 64), use it with redstone to change strength (1 to 8), and use it with a compass to turn its direction.
  - Craft it from crying obsidian, ender pearls and a Chaos Shard.
- **Space:** fly above y 5000 in the Overworld to leave the atmosphere.
  - It's a starry void full of planets in eight shapes: spheres, hollow shells (with a core inside), cubes, donuts, columns, capsules, crescents and ringed planets.
  - Planets come in nine themes: grassland, desert, ice, magma, crystal, moon rock, End, mushroom and checkered Sonic zones. Their cores hold Chaos Ore.
  - Every planet has a Gravity Core at its heart, set to suit its shape.
  - **There's no air.** You suffocate unless you're Super, a machine, or wearing a glass block on your head.
  - Fall out of the bottom and you drop back to the Overworld with slow falling.
- **Glass blocks are wearable:** put any glass block in your helmet slot. It's your space helmet.

## [1.9.79]

- **Full loops.** Wall running now follows the surface wherever it goes: up a wall, along the ceiling upside down, down the far side, and back out onto the floor, as long as you keep your speed.
  - It feels out the surface with two rays each tick, so built loops, curves, quarter-pipes and stair-stepped walls all work. Corners ahead turn you into them smoothly.
  - Gravity acts along the track: you slow going up and speed up coming down. Super forms holding forward keep their speed all the way round.
  - Over the top of a plain wall you vault onto the ledge. Off the end of a ceiling you fly off. Too slow and you fall away. Jump to kick off at any point.
  - Your body tilts with the surface, upside down at the top of a loop (your own view for now).

## [1.9.78]

- **Sprint up walls.** Run head-on into a wall fast enough while sprinting (any Super form, or just a quick run) and you run straight up it.
  - You keep your speed and slowly lose it; Super forms barely slow down at all.
  - At the top you vault over the edge onto the ledge.
  - Press jump to kick off backwards, or slide off when you run out of momentum.
- **Super forms burn the Metal Virus away around you:**
  - Infected creatures within 6 blocks are cured, and Zombots are scorched.
  - Metal blocks and liquid metal within 3 blocks revert as you pass.
  - Going Super also cures and protects you, as before.
- **The Metal Virus evolves.** Every creature it turns and every block it takes count toward the next generation, saved with the world, and the whole server is told when it evolves:
  1. **Prototype:** as it starts.
  2. **Adaptive** (15 creatures or 2,000 blocks): stages 25% faster, metal creeps faster, it can now infect the undead, and new Zombots are fast.
  3. **Hive** (40 creatures or 8,000 blocks): stages twice as fast, it catches over a wider reach, Zombots hit harder and leave metal and liquid metal wherever they walk.
  4. **Overlord** (100 creatures or 25,000 blocks): stages nearly 3x as fast, metal ground builds Zombots of its own (up to 4 nearby), and Zombots are armoured and tough.
  - `/chaossuper virus status` shows the generation; `/chaossuper virus reset` sets it back (ops only).
  - The config option `power.virusEvolution` turns evolution off.

## [1.9.77]

- **Liquid metal:** where the Metal Virus meets ground it can't infect (stone, sand, planks...), it flows across the top as a thin, faintly glowing silver film.
  - It runs up to 7 blocks out from the nearest metal, down and up single steps.
  - It infects any living blocks it reaches, and anything wading through it.
  - A Warp Topaz clears it away.
- Machine players were already immune to the virus, and still are.

## [1.9.76]

- **Infected blocks turn into metal versions of themselves:**
  - grass (and podzol, mycelium, moss) → **Metal Grass Block**
  - dirt, mud, farmland and paths → **Metal Dirt**
  - logs → **Metal Log** (keeping their direction)
  - leaves → **Metal Leaves**
  - flowers, grass, crops and saplings → **Metal Sprouts** (tall plants wither)
  - pumpkins, melons, hay, mushroom blocks and the like → **Metal Virus Mass**
- **The virus spreads much faster:**
  - Every metal block infects the living blocks around it every 2 to 4 seconds. It stops ticking once there's nothing left nearby, so a finished patch costs nothing.
  - Infected creatures turn the ground under and around them to metal every second.
  - Catching it from touch or hits is about twice as likely, and the stages move along every 60 seconds instead of 90.
  - Config option: `power.virusSpreadTicks`.
- **A Warp Topaz turns every metal block back** within 8 blocks: grass to grass, dirt to dirt, logs to oak logs, leaves to oak leaves, sprouts to grass.

## [1.9.75]

- **Fleetway** (all seven Chaos Emeralds plus all seven Dark Chaos Emeralds): a hugely powerful form (x12) with a red-flickering gold aura, but you can't fully trust it.
  - Every 20 to 45 seconds the rage takes over: "YOU'VE LOST CONTROL".
  - For 5 seconds you hunt down the nearest living thing and tear through everything around you, pets and friends included.
  - Its ability, **Fleetway Fury** (25 s), is the same destruction on purpose: 25 damage to everything within 10 blocks.
  - Config options: `forms.fleetwayEnabled`, `fleetwayPower` and `fleetwayRageTicks`.
- **The Metal Virus** (from the comics). Creative-only: it starts from a Metal Virus Sample.
  - Infected creatures go through four stages, 90 s each: slower, then weaker and heavier, then barely able to move. At the end, players become robots and mobs become **Zombots**.
  - It spreads by touch and by hits from the infected and from Zombots. Milk doesn't cure it.
  - **Living blocks catch it too.** Grass, dirt, logs, leaves, moss, mushrooms and crops near the infected turn into creeping **Metal Virus Mass**, which spreads into the living blocks next to it (small plants just wither). Walking on it can infect you.
  - Going Super burns the virus out of you. Machines, the undead and golems can't catch it.
  - Config options: `power.metalVirus`, `virusStageSeconds` and `virusBlockSpread`.
- **New artifacts, using the Topaz and Heart Crystal models** (shown as 3D models everywhere, inventory included):
  - **Warp Topaz:** use it to cure the Metal Virus in everything within 8 blocks and turn the metal back to dirt; sneak-use it to warp up to 16 blocks. Craftable, and found in Badnik Factories.
  - **Heart Crystal:** use it to heal fully, gain extra hearts and regeneration (2-minute cooldown). Craftable, and found in Ring Caves.
- **Mimics can pick a made-up identity.** Sneak and press Chaos Control to open the picker.
  - Choose from 252 skins (from DeltaSkin's `skins_generic`), with slim or wide arms detected automatically.
  - Type a name or roll a random one.
  - You go by that name everywhere, with the usual glitches.
- **Three new personalities:**
  - **Treasure Hunter:** +2 luck, faster digging underground, and nearby diamond, emerald and gold ores sparkle for you.
  - **Windy:** sprinting speeds you up, sprint-jumps carry you further, and you take less fall damage.
  - **Guardian:** hold still for a second and you take far less damage; harder to knock back.
  - The Personality Quiz has a new 11th question, and existing answers now lean toward the new personalities too.

## [1.9.74]

- **Paradox Super reworked: moving at the speed of light.**
  - You move at an ordinary walking pace, with no Super running or flight boosts. Everything else within 14 blocks slows almost to a stop:
    - mobs and other players (creative players excepted) are frozen in place and can't hurt anyone;
    - arrows and other projectiles hang in the air;
    - falling blocks and items drift.
  - The edge of the slowed bubble shimmers in prism colours.
  - The Shatter Rift ability still works, and the radius can be changed in the config (`forms.paradoxRadius`).
- **Paradox Prisms are now creative-only.**
  - There are no recipes for them or their Fractured Prism, and no loot drops them.
  - They're never required for anything: a full Omega (and so TRUE Super) needs the other nine sets' Fractured Emeralds. A Fractured Prism still counts as a bonus toward Omega if you have one.

## [1.9.73]

- **Every Super form has its own ability**, on the new **Super form ability** key (` by default).
  - Each ability has its own cooldown, and the action bar says when it's ready. A fused form uses its first form's ability.
  - Abilities never hit your own pets, and only hit players when PvP is on.
  - **Super: Super Boost** (4 s): a burst of speed that bowls over everything in your path.
  - **Hyper: Hyper Flash** (12 s): a blinding flash that hits everything within 12 blocks.
  - **Master: Emerald Barrier** (20 s): Resistance IV for 5 seconds, and everything nearby is thrown back.
  - **Burning: Flame Burst** (8 s): a ring of fire that burns everything within 6 blocks.
  - **Omega: Omega Nova** (30 s): a huge blast for 20 damage within 10 blocks (no block damage).
  - **Dark: Dark Lance** (6 s): a beam of darkness that pierces everything in a line and withers it.
  - **Neo: Data Pulse** (10 s): everything within 16 blocks is weakened and lit up.
  - **TRUE: True Chaos** (45 s): 40 damage to everything within 24 blocks.
  - **Mirror: Mirror Swap** (8 s): trade places with whatever you're looking at.
  - **Cyber: Glitch Jump** (5 s): teleport straight to where you're looking.
  - **Shard: Shard Storm** (10 s): a burst of shards that cuts and slows everything within 8 blocks.
  - **Paradox: Shatter Rift** (8 s), in the style of Sonic Prime's Paradox Prism: tear a rainbow prism rift 14 blocks through space and travel along it. Everything caught in the rift is damaged and frozen in time for 3 seconds.
  - **Void: Black Hole** (15 s): everything within 16 blocks is dragged into a point ahead of you.
  - **Darkspine: Time Break** (20 s): everything within 20 blocks slows to a crawl while you speed up.
  - **Wisp: Color Laser** (8 s): a long piercing beam of light.
  - **Crystal: Crystal Prison** (15 s): everything within 8 blocks is encased and can't move or jump.

## [1.9.72]

- **Gem models are symmetric now** (at least two-fold, like the hand-made ones). The Cluster is the one exception, on purpose.
  - **Shard:** two alternating side widths, with the top snapped into a V on both sides and the point centred.
  - **Flame:** the tip is centred, and its bands twist as they rise instead of the tip curling off to one side.

## [1.9.71]

- **The gem burst when you revert** now shows the gems you actually had: mixed-set Hyper and plain Super show their real emeralds, from whatever sets they came from. (This was meant to be in 1.9.70 but didn't make it in.)

## [1.9.70]

- **Fused Super forms show both forms' gems:** seven of each, alternating around the circle (e.g. Dark + Cyber shows Dark and Cyber emeralds).
- **Lower-poly gem models:**
  - Orb: 120 → 32 faces, now eight-sided.
  - Flame: 144 → 40 faces, now eight-sided.
  - Shard: 32 → 24 faces.
  - Same shapes, cleaner facets, closer to the hand-made models.

## [1.9.69]

- **Fixed: newer Super forms showed a raw `message.chaossuper.<form>` key when you transformed.** Mirror, Cyber, Shard, Paradox, Void, Darkspine, Wisp and Crystal now announce themselves properly.
- **Hyper and Super with mismatched emeralds now show the right gems.**
  - The emeralds orbiting you are the ones you actually carry, from whichever sets they come from (Chaos first, then the others in set order).
  - Hyper only shows the colours you have, instead of always the first few.

## [1.9.68]

- **Omega reworked for all ten gem sets.**
  - It still opens with 2 Fractured Emeralds (any sets), but now grows with each set's Fractured Emerald you carry.
  - It reaches full power (x10) only with all ten: Chaos, Dark, Inverted, Cyber, Shards, Paradox, Void, World Rings, Wisp and Crystal. With 2 it's about x4.4.
  - The orbit around you shows every set's Fractured Emerald.
- **TRUE Super reworked:** it now needs Super, Burning and a full Omega (every set's Fractured Emerald) instead of Omega plus Dark, so every set feeds into it.
  - The config option `forms.trueNeedsEverySet` can relax this.
- The guide, advancements and config notes are updated to match.

## [1.9.67]

- **Every gem set now has its own 3D model.** Five new ones were made in the same low-poly, flat-shaded style as the hand-made models, and saved as real `.bbmodel` files in `tools/gem_models/` so they can be opened and edited in Blockbench:
  - **Chaos Shards → Shard:** a broken-off piece with eight uneven sides, the top snapped off at a slant and the point off-centre.
  - **Paradox Prisms → Prism:** a long six-sided crystal, pointed at both ends.
  - **Void Emeralds → Orb:** a faceted orb of staggered 12-sided bands.
  - **Wisp Cores → Flame:** a round base drawing up into a flame-like tip that curls to one side.
  - **Chaos Crystals → Cluster:** a tall hex crystal with two smaller ones leaning out of its base.
- The hand-made models: Dark → Twisted, Inverted → Fancy, Cyber → Flattened, World Rings → Ringed (now standing up on its edge, so it reads as a ring). Chaos Emeralds keep the brilliant cut.

## [1.9.66]

- **Custom 3D gem shapes from Blockbench models:** Fancy, Twisted, Flattened and Ringed.
  - Each gem set now has its own cut:
    - Dark and Shards: Twisted.
    - Inverted and Paradox: Fancy.
    - Cyber, Void and Wisp: Flattened.
    - World Rings: Ringed.
    - Chaos Emeralds keep the brilliant cut.
  - New models just go in `tools/gem_models/` and become available automatically.
- **Gems show as their 3D models in inventories too** (Chaos Menu → "3D gems in inventory"; on by default).
- **Three more gem sets from across Sonic:**
  - **World Rings** (Secret Rings) → **Darkspine** (x5): constant Strength and Haste, with purple soul-fire. Craft from a Chaos Emerald with gold and rings, or find them on Rail Courses.
  - **Wisp Cores** (Colors) → **Wisp Super** (x3): a random Color Power every 10 seconds (speed, jump, slow fall or regeneration), with a glow that cycles colours. Craft with glowstone and glow ink sacs, or find them on Sky Islands.
  - **Chaos Crystals** (Boom) → **Crystal Super** (x3): a crystal shield of absorption hearts that keeps regrowing. Craft with quartz and amethyst blocks, or find them in Fan Towers.
  - Each comes with its own textures, aura, HUD and form-wheel entries, form-skin and theme slots, a command, an advancement and a config option for its power.
- **Emerald Pouch:** the checklist now has a row for every gem set, plus Sol Emeralds and Time Stones, in two columns, and every set's Fractured Emerald. Every gem except True Emeralds fits in the pouch.

## [1.9.65]

- **Four new gem sets, each with its own form.** Collect all seven of a set to unlock its form; each set also has a Fractured version.
  - **Cyber Emeralds → Cyber Super** (power x2.5). Each gem keeps its colour behind scanlines and a pixel grid. Craft one from a Chaos Emerald with redstone and copper, or find them in Badnik Factories.
    - Ability: glitch out of 30% of hits. You sidestep the blow in a burst of sparks.
  - **Chaos Shards → Shard Super** (x2.0). Cracked, snapped-off pieces of the emeralds. Craft from a Chaos Emerald with Chaos Shards and amethyst, or find them in Ring Caves.
    - Ability: every time you're hit, shards burst out and hurt everything within 4 blocks.
  - **Paradox Prisms → Paradox Super** (x3.5). Each colour split through a rainbow. Craft from a Chaos Emerald with prismarine crystals and clocks, or find them in Clockwork Ruins.
    - Ability: time slows around you, so hostile mobs within 10 blocks crawl.
  - **Void Emeralds → Void Super** (x4.5). Each colour sunk into dark purple with starlight specks. Craft from a Chaos Emerald with crying obsidian and eyes of ender, or find them in Mirror Shrines.
    - Ability: a gravity well drags hostile mobs within 9 blocks toward you, and you get night vision.
- Each form has its own aura colour (Paradox cycles through the rainbow), particles, HUD label and form-wheel entry.
- Each form also gets its own form-skin and theme slot, a `/chaossuper form` command, a challenge advancement, and a config option for its power. `forms.extraFormsEnabled` switches all four off.
- All four sets count as Chaos Emeralds of their colour for regular Super.

## [1.9.64]

- **Fixed: Mimic mob disguises drawing wrong.** Disguised as a Zombie or Husk you were missing your left arm and leg, and as a Drowned you were missing its outer layer.
  - Zombie textures don't have their own left limbs (the zombie model mirrors the right ones), and the Drowned's outer layer is a separate file.
  - The disguise now builds a proper player-style skin from them: left limbs mirrored in, and the Drowned's outer layer moved into the skin's second layer.

## [1.9.63]

- **Ring Bag portals are switched off for now.** Using the bag no longer throws a portal ring, and any portal already open closes right away.
- The bag still stores rings.
- Server owners can turn portals back on with `sonic.ringBagPortals = true`.

## [1.9.62]

- **Mimics can copy zombies** (handy for testing without a second player). Scanning a Zombie, Husk or Drowned turns you into it: its skin, its name and a Tough personality, with the usual glitches. Press the key again to drop it.

## [1.9.61]

- **Fixed: hopping to a neighbouring grind rail crashed the game.** Starting a hop let go of the current rail, but the rest of that tick still read it.
- Grinding can no longer crash the game at all. If anything in it goes wrong, you simply drop off the rail and the error goes to the log.
- Rail drawing is guarded the same way.
- Hops ignore rails that share a post with the one you're on (that's the same rail continuing, not a neighbour).
- A hop that somehow never lands lets you go.

## [1.9.60]

- **New personality: Mimic.**
  - Like Copycat, a Mimic has no Chaos Control.
  - Instead the key turns you into the player you're looking at: their skin, their name (over your head, in chat, in death messages and in the player list), their personality perks, and their Super form skins and themes.
  - It lasts until you press the key again.
  - The only giveaway: every 6 to 10 seconds you glitch for a moment. You flicker through other skins (including your real one), your name scrambles and sparks fly.
  - Scanning a disguised Mimic copies their disguise.
  - Mimic shows up in the Personality Quiz, and there's a new "Who Are You?" advancement.
- **Mirror Super is now earned: the Mirror Double.**
  - Try to go Super while carrying all seven Inverted Emeralds and your reflection steps out of them as a boss.
  - It has your skin (mirrored left to right), your armour and weapon, about 3x your health, your attack damage, and extra strength and speed from whatever Super form you're in. It leaps at you from range and bounces most projectiles back.
  - Beat it to unlock Mirror Super for good, along with the "Face Yourself" advancement.
  - It comes back at most once a minute, and fades away if you leave, log out or die.
  - Server owners can turn the requirement off with `forms.mirrorNeedsDouble`.
- The client-test failure on 1.9.59 was the CI machine failing to install ffmpeg, not the mod.

## [1.9.59]

- **Fixed: Ring Bag portals crashing the server when the destination was far away** (over about 100 blocks).
  - The portal used to load or generate the far chunk on the server thread at the moment someone stepped through.
  - Now the far side starts loading in the background as soon as the portal opens, and people and items go through only once it's ready.
  - If it takes a moment you're told it's still loading. After 15 seconds the warp gives up instead of hanging.
- **New safety layer for all long-distance warps** (Ring Bag portals and Warp Rings):
  - Destinations are checked: no broken coordinates, nothing outside the world border or build height.
  - Each entity can warp at most once a second, which stops ping-pong loops between two portals.
  - Mobs carrying riders, and entities riding something, are skipped.
  - The warp queue is capped and moves only a few entities per tick, so item floods can't stall the server.
  - Every warp runs inside a guard: if one fails it's logged and skipped instead of crashing.
- **Ring Bag portals:**
  - Each player can have at most 3 open at once; opening a 4th closes the oldest.
  - Portal lifetime is capped at 2 minutes, and each portal sends at most 4 things per tick.
  - A ring that somehow never opens disappears after 10 seconds, and a portal that errors simply closes.
- **Warp Rings:** a linked ring keeps its partner's chunk loading while players are nearby, so stepping through is instant.
- **Warp Ring preview** and the **Warp Linker** no longer force-load a far chunk; they wait for it to load in the background. For a far ring, the linker asks you to click again in a moment.

## [1.9.58]

- **Time strain now reaches into Emerald Pouches:** an early jump picks a random gem from every Chaos Emerald and Time Stone you carry, loose or pouched.
- **Prison Capsule** (block): the end-of-act capsule. Use it to pop it open and free 3 to 5 animals with fireworks and hearts. It also finishes your act like a Goal Sign, and closes again after 30 seconds.
- **Act records:** every Goal Sign and Prison Capsule remembers its best time and who set it, saved with the world. Beat it for "NEW RECORD!"; otherwise you're shown the record to beat.
- **New structures:**
  - **Sky Islands:** an updraft fan blows you up a shaft onto a floating island. From there a spline rail climbs across the gap to a second island with a Prison Capsule, a goal and a chest.
  - **Badnik Factory:** a red-and-iron robot plant with smokestacks, a dash-panel assembly line, Motobug spawners, a base alarm, spikes and a Prison Capsule. Its chest has villain loot.
  - **Ring Cave:** a grassy mound with a hidden ring hoard inside, lit by glowstone, with a chest full of rings.

## [1.9.57]

- **Time strain** (to stop time-travel duping): after every time jump you have to wait before the next one, and the wait grows each time.
  - The waits go 5 minutes, then 10, then 15, and so on, up to an hour.
  - Jump before the wait is over and a random Chaos Emerald or Time Stone in your inventory **shatters for good**.
  - Stay in one time for twice your current wait and it resets to 5 minutes.
  - After each jump, chat tells you how long the next wait is.
  - It counts Time Stone jumps, branch jumps and riding a Time Machine. Being pulled back when your time runs out doesn't count.
  - It's saved on the player, so relogging or restarting the server doesn't reset it. Creative players are exempt.
  - The step length is set by the config option `power.timeStrainMinutes` (default 5; 0 turns it off).

## [1.9.56]

- **Spline grind rails:** place **Rail Posts** and a curved rail runs between linked posts.
  - Rails turn, bend, slope and loop smoothly through every post, like a Catmull-Rom spline. They bank into turns automatically.
  - Posts link up to 24 blocks apart, and each post can have up to 4 links, so rails can branch.
  - Linking: a post placed within 20 blocks of the last one you placed links to it automatically (sneak while placing to start a new rail). Or use the new **Rail Wrench**: click one post, then another, to link or unlink them.
  - Tilt: sneak-click a post with the wrench to tilt the rail there, from -60° to 60°, for banked turns and twists.
  - The rails render as steel tubes with support ties and a glowing guide stripe that pulses along them.
- **Grinding:**
  - Land on or run onto a rail to lock on, and ride it through every bend, slope and post. Going downhill speeds you up, uphill slows you down, and if you stall you roll back. Hold forward to push and back to brake.
  - At a junction you take the branch that's most straight ahead.
  - Press **left or right** to hop to a neighbouring rail on that side (up to about 6 blocks away), with a spinning hop.
  - **Jump** launches you off the rail; **sneak** drops off. No fall damage while grinding.
- **Grinding animations:** a side-on balancing stance with arms out and a wobble, leaning with the rail's bank. Hops have a full spin. Sparks fly from your feet (plus flames at high speed), with a grinding sound. Other players see your pose too.
- The **Rail Course** structure now uses two weaving, dipping, banked spline rails side by side, so you can hop between them.
- The old straight Grind Rail block still works as before.

## [1.9.55]

- **Level-building blocks:**
  - **Grind Rail:** stand on it to grind along it, keeping your speed and slowly building more, with sparks. Sneak to step off. Lay rails in a line to make a track.
  - **Spikes:** hurt and knock back anything that steps on them. Super forms and shields protect you as usual.
  - **Updraft Fan:** blows anything above it upward, up to 10 blocks or until something solid is in the way. A redstone signal turns it off; sneak to drop through.
- **Acts (timed runs):** using a Star Post starts the clock if you aren't already in an act. A timer and ring count show on the action bar. Use a Goal Sign to finish and get your time, the rings you gained and a rank from S to D.
- **New structures:**
  - **Rail Course:** spring up onto two long grind rails (one high, one low, swapping halfway) with ring lines and a Dash Ring, ending at a goal platform.
  - **Fan Tower:** three stages of updraft fans carry you up through the floors to a goal and a chest at the top.
  - **Spike Labyrinth:** a randomly carved maze with spikes and rings, a star post at the entrance and a goal sign at the exit.
  - All three chests can drop the new blocks, a Chaos Emerald or a zone compass.

## [1.9.54]

- **Sonic camera** (toggle with **N**, or in the Chaos Menu effects page): a 3D-Sonic-style chase camera. It sits low behind you, swings after your turns with a little lag, pulls further back the faster you run, looks slightly ahead of where you're going, and dips and rises with jumps and falls. It doesn't clip through walls. Off by default.
- **Dash Ring:** an upright hoop that fires you straight ahead at high speed.
- **Rainbow Ring:** launches you up and forward and gives you 5 rings, with a cooldown per player.
- **New structures:**
  - **Speed Track:** a raised checkered run with a star post, dash panels, ring lines, a spring, a Rainbow Ring and a goal sign with a chest.
  - **Loop Arch:** a giant checkered loop with rings inside, dash panels into it and a Dash Ring.
  - **Coastal Ruins:** sandstone pillars on beaches, with a circle of rings, a spring, a Rainbow Ring and a chest.
  - All three can drop zone compasses, and the track and ruins can hold a Chaos Emerald.

## [1.9.53]

- **Inverted Emeralds:** a new set of seven, the Chaos Emeralds in negative colours, plus a Fractured Inverted Emerald.
  - Craft one by surrounding a Chaos Emerald with amethyst shards and popped chorus fruit, or find them in Mirror Shrines.
  - They count as Chaos Emeralds for regular Super, and there's a new row for them in the Emerald Pouch.
- **Mirror Super** (all seven Inverted Emeralds): power x3. That's stronger than Dark or Master Super, but far below TRUE.
  - Projectiles bounce straight back off you, and anyone who hits you takes 40% of the damage back.
  - It has a cold blue/white aura with a reflected afterimage and a glass-shatter transformation.
  - It's in the form wheel, the HUD, themes and form skins, plus `/chaossuper form mirror`, a "Through the Looking Glass" advancement, and config options `mirrorEnabled`, `mirrorPower` and `mirrorReflect`.
- **New structures:**
  - **Mirror Shrine:** a black-and-white temple in deserts, badlands, snowfields and dark forests. It can hold an Inverted Emerald.
  - **Badnik Scrapyard:** a fenced robot dump with scrap heaps and a Motobug spawner. Its loot includes Badnik Kits and Animal Capsules.
  - **Clockwork Ruin:** a crumbling clock tower in forests and plains, with two chests that can hold a Time Stone.

## [1.9.52]

- **For mad-scientist villains:**
  - **Badnik Kit:** right-click the ground to build a Motobug loyal to you. It attacks other players and monsters near you, never you or your other badniks, and it doesn't despawn.
  - **Animal Capsule:** right-click an animal to trap it inside, then right-click the ground to let it out (it keeps its name, health and so on).
  - **Base Alarm** (block): when anyone but you (or players you trust) comes within 16 blocks, you get an intruder alert with a bell, and the alarm puts out a redstone signal for your traps.
  - **Emerald Vault** (block): a blast-proof strongbox only you and players you trust can open. Anyone else breaks it 20x slower.
- **Time travel quality of life:**
  - The name of the time you're in shows at the top of the screen whenever you're away from the Present, branches included.
  - Opening a Time Capsule tells you where (when) closing it will send the contents.
  - The Timeline page shows how many Time Stones you carry and what that means (minutes per trip, or no limit).

## [1.9.51]

- **Engine flight for robot players:** while your engine burns fuel, you can fly (double-tap jump) with Super-style flight: the same smooth steering, Super flight poses and lean, just slower (sprint to speed up). When the fuel runs out you glide down with slow falling. While Super, Super's own flight takes over.
- **Quality of life:**
  - **Fuel gauge:** robot players with an engine get a gauge above the hotbar showing the engine, seconds of burn left and spare fuel.
  - **Engines idle:** standing still burns no fuel, for bots and players alike.
  - **Self-repair:** bots patch themselves up with iron ingots from their own inventory when under half health.
  - **Damage alerts:** you're warned (with a sound) when one of your bots drops below 25% health, and told when a bot's engine runs dry.
  - **New chat command "store it" / "stash" / "deposit":** your bots put everything they've gathered into the nearest chest or container within 16 blocks of you.

## [1.9.50]

- **Engines let bots fly:** while its engine is burning fuel, a bot can fly like one with a jetpack (following you up, crossing gaps, flying to work spots).
- **Bot inventories:** every bot has its own 27-slot inventory. Right-click one of your bots with an empty hand to open it (its status still shows too).
  - Bots now use their own supplies instead of yours: engine fuel, bridge blocks and torches all come from the bot's inventory. Fuel they dig up while mining is burned first.
  - Packing a bot back into its core hands you its inventory; a destroyed bot drops it.

## [1.9.49]

- **Power sources for machines:** every bot and robot player runs on a battery (normal speed) unless you fit an engine. An engine burns fuel for extra speed (walking and flying):
  - **Coal Engine:** +20%, burns coal, charcoal or coal blocks.
  - **Redstone Engine:** +35%, burns redstone dust or blocks.
  - **Blaze Engine:** +50%, burns blaze powder or rods, and keeps you fireproof.
  - **Chaos Engine:** +75%, burns Chaos Shards.
  - **Master Engine:** +110%, burns Chaos Shards, or a Nether Star for a very long time.
- **Fitting an engine:** use it on one of your bots, or use it yourself while you're a machine. The old engine comes back to you.
- **Fuel:** bots burn fuel they've gathered (miner bots keep themselves topped up with coal), then fuel from your inventory when you're within 32 blocks. Robot players burn fuel from their own inventory. Out of fuel, a machine drops back to battery speed.
- **Engines show:** exhaust smoke, redstone dust, flames, sparkles and so on while running. Each engine is crafted from the one before it, and a broken core stops the engine. The "status" chat report shows each bot's engine.

## [1.9.48]

- **Lots more bot commands in chat** (robot players; bots within 48 blocks; numbers optional):
  - **"build a bridge 30":** a bridge where you're facing, from the plain blocks in your inventory.
  - **"dig a tunnel 20":** a 2-high tunnel where you're facing. Look down or up and it becomes a staircase.
  - **"light up the area":** torches (yours) on dark spots around you.
  - **"harvest the farm":** ripe crops picked and replanted.
  - **"fetch the items":** dropped items gathered up.
  - **"clear the area 4":** blocks around you dug out.
  - **Orders:** "follow me", "stay", "guard", and "attack" (whatever you're looking at).
  - **Info:** "status" reports each bot's health, task and load; "scout" counts nearby hostiles and ores.
  - **Fun:** "dance".
  - Anything dug or gathered comes back to you. When a job's done, the bots tell you and go back to following you. "Stop"/"cancel"/"come back" calls them off anytime.
- Machine players no longer get the Emerald Radar as action-bar text, only the on-screen panel.

## [1.9.47]

- **Emerald Radar readout:** the radar now shows a proper panel in the top-right corner (what it's picking up, plus a signal bar from green to red) instead of the action-bar text.
- **Built-in radar for machines:** robot players have an Emerald Radar built into their head (while it works), and theirs adds an arrow pointing toward the signal.
- **Gem scanner (machines):** look at a player within 48 blocks who's in line of sight, and a readout next to your crosshair lists every gem they carry, with icons and counts. That includes Chaos Emeralds, Time Stones and everything in their pouches.
- **Bots that mine for you:** as a robot player, just say it in chat: "bots, mine iron", "go dig diamonds", "chop some wood", "mine chaos ore".
  - **What they do:** your bots within 48 blocks find the nearest matching block within 16 blocks, walk to it (or tunnel through when stuck), mine it, and bring the haul back to you every 24 items or when they run out of targets. They stay within 40 blocks of where you gave the order.
  - **Understood words:** chaos ore, diamond, emerald, iron, gold, copper, coal, redstone, lapis, quartz, ancient debris, amethyst, logs/wood/trees, stone, sand, gravel, clay and dirt, or just "ore".
  - **Calling them back:** "stop mining" or "come back" hands over what they're carrying.

## [1.9.46]

- **Rings are your health while Super.**
  - Every hit destroys as many rings as the damage it would have dealt, with a burst of ring shards and a "-N rings" readout. A short grace period after each hit stops one blow from draining you twice.
  - When a hit takes your last rings, you drop out of Super and the rest of the hit lands.
  - Fall damage, and fire if you're fire-immune, still cost nothing.
  - It can be turned off with power.ringHealth in the config.
- **Low-ring warning:** under 20 rings while Super, a warning beep plays every second with a count on screen.
- **Soulbound Turnbattle:**
  - Turn-based and live battles use the same ring health: hits eat your rings before your battle HP, and running out drops you out of Super.
  - Being downed in a battle now always drops you out of Super.

## [1.9.45]

- Fixed a crash when Holomap tables were placed in a shape that isn't a full rectangle (an L or T, say). Only full rectangles join into one map; any other layout shows each table as its own map.

## [1.9.44]

- **Bigger branches:** branches can be anything from 3x3 up to 25x25 chunks (48 to 400 blocks across). The snapshot is copied over a few seconds, nearest first, instead of freezing the server.
- **Branch templates:** a Template button on the setup screen fills in everything at once:
  - **Base templates:** Cozy base, Build plot, Sky island, Void studio, Spooky hideout, Winter lodge, Jungle camp.
  - **Themed:** Volcano lair, Mushroom retreat, Cherry garden, Nether outpost, Robot workshop, Crystal sanctum, Drowned ruins.
  - **New twists:** Floating islands, Nether-touched, Mushroom fields (with giant mushrooms), Cherry grove (with cherry trees), Flat build plot (levelled lawn at the branch point's height) and Void with a platform.
- **Coming back out:** leaving a branch for the time you entered it from puts you exactly where you were when you went in, even if you had to arrive at the branch's centre because you were outside its area (caves included).
- **Merging branches:** /chaossuper branch merge INTO FROM combines two branches into one space.
  - The merged branch's land moves over at the same coordinates, with containers and their contents. Where the two overlap, the branch you merge into wins.
  - The border grows to hold both areas, and anyone (and anything) inside comes along.
  - Branches that split from the old one now split from the merged one, and the old branch is removed.
  - Only the branches' creator (or an admin) can merge them. /chaossuper branch list shows every branch's number.

## [1.9.43]

- **Branches are pockets of time:** a branch is now only as big as its snapshot, a private space for a base.
  - A world border keeps it to 48x48, 112x112 or 176x176 blocks.
  - Nothing outside the snapshot is copied.
  - Jumping in from outside that area lands you at its centre.
- **Branches and time machines:** branches are closed to time machines (in and out) unless the creator allows them with the new "Time machines" option in the setup screen. When allowed, the Time Core can target that branch from its parent, as long as the machine fits inside the branch's area.
- **Three new built-in times** (fourteen in all):
  - **Dawn of Time:** before even the Primordial Era, the world only just cooled. Bare stone, basalt and deepslate, magma seas, no life, an endless night and a lightning storm. It unlocks after 3 visits to the Primordial Era and sits one step before it.
  - **Shattered Present** (alternate Present): Chaos energy broke the world into floating islands over a deep chasm, some chunks fell away entirely, and the water spilled out. It unlocks once someone visits the Crystal Future.
  - **Nightfall Present** (alternate Present): the Present as it is, but the sun never came back up. It unlocks once 10 nights have passed in the Present.
  - Alternate Presents are one step sideways from the Present.
- **Timeline page:** the timeline is re-laid out across the whole screen width, with the Dawn of Time at the start and the alternate Presents above and below the Present.

## [1.9.42]

- **One step at a time:** you can only jump to a time right next to the one you're in.
  - Primordial Era ↔ the three Pasts ↔ the Present ↔ the five Futures, and the Frozen Future ↔ the Flooded Future.
  - A branch ↔ the time it split from (and its own sub-branches).
  - This applies to Time Stone jumps, the Time Core and branch blocks. The Timeline page greys out times that are too far, and the Time Core only cycles through neighbouring times.
- **Branches on the timeline:** branches now sit where they belong on the Timeline page, in the same column as the time they split from (an alternate Past under the Pasts, an alternate Present under the Present, and so on). Each has a dotted line back to its parent, and sub-branches tie back to their branch.
- **Branch setup:** right-clicking a Time Branch now opens a setup screen before the split:
  - **Name**
  - **Snapshot size:** 3x3, 7x7 or 11x11 chunks copied exactly.
  - **Weather:** as normal, always clear, or always storming.
  - **Daylight:** day and night, always day, or always night.
  - **Mobs:** spawn or don't spawn.
  - **Twist:** the copied land as it is, or reshaped as Overgrown, Frozen, Ruined desert, Machine, Crystal, Flooded or Volcanic.

## [1.9.41]

- **Time branches:** the new **Time Branch** block splits the timeline wherever you place it, in any time (or in another branch).
  - **Splitting:** right-click it with a Time Stone on you. A new world forks off: the land around the block (7x7 chunks) is copied exactly as it is at that moment, and the rest of the branch copies its parent the first time each place is visited.
  - **Containers** come over empty, so nothing gets duplicated.
  - **Travel:** right-click the block again to travel into the branch. The copy of the block inside the branch takes you back.
  - **Naming:** name the block in an anvil to name the branch.
  - **Timeline page:** branches appear in a row along the bottom, with dotted lines back to the time they split from. Click to jump there.
  - **Limits:** up to 32 branches. The normal time limits and stranding rules apply.
- **Holomap:** now an exact scaled-down 3D copy of the world, with every column of every chunk (1 block = 1/256 of a block, vertically too). The tops are coloured like a map and the walls are shaded.
  - The copy updates whenever a chunk loads or unloads, so new builds show up.
  - A single table shows full detail; bigger table clusters draw a little coarser.
  - The model is built once on the GPU, so it stays smooth.
  - Old (pixel-per-chunk) holomap data is replaced; chunks reappear as they're loaded again.

## [1.9.40]

- **Body switching:** jumping into a body from the Machine menu now plays a switch camera. The view climbs out of your body into the sky in three quick zooms, hangs high above looking down, then swoops down into the new body. The HUD hides while it plays.
- **Holomap Table** (new block, 2 per craft): a hologram above the table of every chunk anyone has discovered, one chunk per pixel. Each chunk is a little glowing column, as tall as its land and in its colours, with a blinking marker where you are.
  - One table covers 16x16 chunks (256x256 blocks) centred on itself.
  - Tables placed side by side in a rectangle (up to 8x8) join into one bigger map automatically.
  - It updates live and works in every dimension and time.
- **Time travel quality of life:**
  - A title card when you arrive in a time, in its colour, with how long you can stay.
  - Warnings with a bell at 60, 30 and 10 seconds before you're pulled back.
  - You never land in lava or fire: a time jump looks for safe ground nearby.
  - New Timeline key (Y) opens the time-jump page from anywhere.
  - /chaossuper era shows where (when) you are, your time left and your Time Stones.

## [1.9.39]

Four more times, eleven in all.

- **Flooded Future:** the ice melted and the sea rose 24 blocks over everything. Only hills and towers break the surface, sunken builds lose their lights, and seagrass and sea pickles grow on the drowned land. It branches off the Frozen Future and opens once someone has visited the Frozen Future.
- **Crystal Future:** so much Chaos energy was spent that it crystallised over the world. The ground is crusted with amethyst and calcite, leaves have turned to stained glass, crystals sprout everywhere, and glowing crystal spires rise up. It opens after 20 Super transformations.
- **Volcanic Past** (alternate Past): the world on fire. Ash, blackstone and basalt ground, magma cracks, frozen seas of obsidian, petrified trunks, lava pools and smoking cones. It opens once 10 buckets of lava have been poured in the Primordial Era or the Past.
- **Golden Age Past** (alternate Past): plains, savanna, taiga and meadow full of villages in their prime (structures are allowed there). It opens after 20 villager trades in the Past. The Past has no villages, so bring villagers along on a lead or in a time machine.
- **Timeline page:** the Primordial Era now branches into three Pasts that all lead to the Present, the Present branches into five Futures, and the Flooded Future branches off the Frozen one.
- Time Capsules from the alternate Pasts send to the Present.

## [1.9.38]

- **Timeline page:** time jumping now has its own page, opened from "Time jump" on the form wheel or "Timeline / time jump..." in the ChaosSuper menu (Movement page).
  - It draws the timeline as a map: Primordial Era, then the Past, then the Present, then the line branches into the four Futures.
  - The lines are labelled with what flows along them: capsules from the Primordial Era; trees, crops, ruins, ore, herds and fossils from the Past; builds, trees, graves and capsules from the Present.
  - Locked times are greyed out, with their progress and what opens them (hover for details), and your current time is highlighted.
  - Click any open time to jump there.

## [1.9.37]

- **Booster Mod:** you now run like a Speedy (momentum running, the Speedy look, spin dash) while your personality stays Copycat.
- **Three new times to unlock** (seven in all):
  - **Primordial Era:** the deep past, wild jungle, bamboo, mangrove and old-growth taiga with no structures. Unlocks once 30 creatures have died in the Past. Time Capsules there send to the Past.
  - **Machine Future:** the robots won. The land is paved in grey plates crossed by dark roads, trees are steel pylons, towers of girders and glass rise up, there are street lamps, and Motobugs patrol. Unlocks once 6 robot bodies have been built.
  - **Frozen Future:** an ice age. Seas are frozen solid, everything is buried under snow, and trees are bare. Unlocks once 64 ice or snow blocks have been sealed into Time Capsules in the Present.
  - Each time has its own colour when you jump and its own air (spores and ash, smoke and sparks, snowflakes).
  - The form wheel lists every time, and the Time Core cycles through the unlocked ones.
  - /chaossuper timeline shows progress toward each unlock; /chaossuper timeline unlock ERA (admins) opens one.

## [1.9.36]

- **Machine mods:** six new chips you install into yourself as a machine (use the chip), with up to 4 at once:
  - **Booster:** the boost key (R) fires a rocket dash where you're looking, twice in the air. You also run faster.
  - **Overdrive:** sneak + boost key gives 10 s of speed, strength and haste, then you overheat. 1-minute recharge.
  - **Plating:** +6 armour and +3 toughness.
  - **Shockwave:** no fall damage. A big landing sends out a shockwave that hurts and flings everything nearby.
  - **Nanites:** constant self-repair.
  - **Sonar:** every 5 s, pings creatures within 24 blocks so they glow.
- **Trusted maintenance:**
  - /chaossuper trust add NAME (and /chaossuper trust remove NAME) lets a player you trust sneak + right-click you empty-handed to shut you down.
  - While you're shut down, they can fit a mod (right-click with it) or pull your last one out (right-click empty-handed). Sneak + right-click boots you back up.
  - /chaossuper mods lists your mods, and /chaossuper mods remove takes one out.
- **Super themes:** each form's theme is now picked from a searchable list (type to filter, scroll, click), not a cycle button.

## [1.9.35]

- **Alternate futures:** a new **Overgrown Future** (a jungle world where nature took everything back) alongside the Ruined one.
  - **Unlocking it:** everyone shares one timeline. Each tree grown from a sapling planted in the Past, and each pair of animals bred there, pushes the timeline toward the good Future. At 10 points it opens for everyone.
  - **What's there:** your builds and the land copy over, then green over. Ground turns to grass and moss, stone goes mossy, vines hang off walls, leaves sprout on rooftops, glass cracks, and jungle trees grow in the gaps. Ruins are fewer, and the water stays.
  - **Getting there:** the form wheel lists both Futures. The Time Core cycles through all four times once the Overgrown Future is unlocked, and Time Capsules in the Present send to it once it's restored.
  - **Commands:** /chaossuper timeline shows progress. /chaossuper timeline set N (admins) changes it.
- **Stone theft (admins):**
  - /chaossuper stonetheft enable NAME: only that player can snatch a Chaos Emerald, Time Stone or other gem from players they hit (3-second cooldown).
  - /chaossuper stonetheft disable NAME and /chaossuper stonetheft list manage it.
- **Satellite Uplink** (new block; needs open sky). Within 160 blocks of one of your own:
  - your projection's tether holds as if you were at your Data Core;
  - you can jump into your bots from any distance;
  - machine bodies repair twice as fast.
  - Right-click it for an orbital scan that makes every creature within 96 blocks glow for 15 seconds (30-second recharge).
- **Robot gameplay:**
  - **Optics:** night vision while your head part works.
  - **Magnet:** your chassis pulls in nearby items; sneak to switch it off.
  - **Docking:** standing within 6 blocks of your own Data Core repairs you quickly.

## [1.9.34]

- **Time machines!** Build a closed box of any shape and size (up to about 32x32x32 inside) out of **Chaos Plating** and **Chaos Plating Doors**, with a **Time Core** anywhere inside.
  - Right-click the core to pick a destination.
  - Sneak + right-click, or give it a redstone pulse, to launch.
  - After a two-second warp, the whole box lands at the same spot in the Past, Present or Future. Everything inside comes along: blocks, chests with their contents, mobs, items and players.
  - It needs no Time Stones to fly, so it's also a way home for the stranded.
- **New blocks:**
  - **Chaos Plating:** 8 from iron ingots and a Chaos Shard.
  - **Chaos Plating Door:** 3 from 6 plating. Opens by hand.
  - **Time Core:** plating, clocks, Chaos Shards and a Time Stone.

## [1.9.33]

- **JEI integration** (optional): a new "Aging (Time Capsule)" category shows what time does to every item, including the chance-based outcomes. Look up an item's uses or recipes, or click the Time Capsule.
- **30+ new aging recipes**, now 75+ in all:
  - Fish and axolotls in buckets leave bone meal, turtle eggs hatch into scutes, and berries, cocoa and nether wart spread.
  - Pumpkins and melons rot down to seeds, and hay composts.
  - Sand presses into sandstone, mud dries to packed mud, clay bakes into terracotta, and dirt turns coarse.
  - Soul sand becomes soul soil, netherrack crumbles to gravel, and end stone to sand.
  - Wet sponges dry, cacti die, and leaves fall to sticks.
  - Magma cream cools to slime, blaze rods crumble, and rabbit hide cures into leather.
  - Books, maps, arrows, paintings and item frames fall apart, and candles burn down.
  - Amethyst and dripstone grow, iron bars can rust through, and experience bottles lose their magic.
  - Ender pearls sometimes stir into eyes of ender.
- **New time changes:**
  - Creatures that die in the Past become fossils, bone blocks buried under that spot in the Present.
  - Ore veins in the Past run richer: 30% chance of a second drop.
  - A death in the Past leaves a grave in the Present, and on into the Future.
  - Trees grown from Past saplings still stand in the Future as oases.
  - Copper builds have turned fully green in the Future (waxed copper keeps its shine).

## [1.9.32]

Time travel gets much deeper.

- **Time Capsule** (new block: a metal barrel; iron, a clock and a barrel). Close the lid and what's inside travels to the same spot one time later (Past to Present, Present to Future), aged on the way. If something stands in that spot, the capsule won't send.
- **Aging**, with over 45 recipes:
  - Food rots. Potatoes turn poisonous, spider eyes ferment, honey crystallises into sugar, and rotten flesh dries to bone.
  - Seeds grow into wheat, beetroot, pumpkins and melons. Saplings become logs. Flowers wither.
  - Stone weathers: cobblestone goes mossy, bricks crack, gravel erodes to sand, logs lose their bark.
  - Copper fully oxidises. Obsidian becomes crying obsidian. Water and milk dry up, lava cools to obsidian, and snow and ice melt away.
  - Wool gets eaten by moths, TNT decays, and torches burn down.
  - Potions mature into their long versions. A coal block sometimes becomes a diamond, and a golden apple sometimes becomes an enchanted one.
  - Gear ages too:
    - **Aged iron** and chainmail: weaker and slower, but far more durable.
    - **Timeless gold:** 3x durability.
    - **Vintage diamond:** sturdier.
    - **Weathered stone:** slower, sturdier.
    - **Cracked leather:** less durable.
    - Wooden tools rot into sticks, and netherite is untouched.
- **Stranding:** die in the Past or Future and your Time Stones are flung into the Present at that spot. Lose all your stones any other way and the same happens. Either way you're stranded: no timer, no pull-back, and you respawn in that time. Ways out: Time Stones hidden in Past emerald ore, Time Stones in Future ruin barrels, or a friend bringing you one.
- **The Past changes the Present:**
  - Saplings become full trees.
  - Crops are ripe in a patch of farmland.
  - Buildings stand as ruins.
  - Ore mined in the Past is missing in the Present.
  - Animals bred in the Past leave a herd of descendants.
  - A mob you name in the Past has a descendant in the Present, such as "Bessie LXXIV".
- **The Present marks the Future:** trees you plant survive as green oases in the dust, and every death in the Present leaves a grave.
- **Companions:** animals on your lead and your pets (unless sitting) travel through time with you.

## [1.9.31]

- Machine menu (K): as a machine or projection, see every body you own, wherever it is (any dimension, even far away and unloaded), with its health. Click one to jump straight into it. Far bodies are woken up for the jump.
- Body hops now work across dimensions.
- Past: plant a sapling in the Past and it has grown into a full tree at the same spot in the Present.
- Future: gutted buildings sometimes hide a time capsule, a barrel sunk into the floor with old loot (now and then ancient-city loot).
- Each era has its own air: dust and ash blowing through the Future, spores drifting through the Past.

## [1.9.30]

- The Future has no flowing water left: water that tries to flow there (springs, nearby unaged chunks, buckets) dries up.
- Time jumps have a proper animation: two seconds of era-coloured light spiralling round you as you lift off, rings and streaks closing in on screen, a white flash, then a fade-in on arrival. Others nearby see the spiral.
- Carrying a Time Stone opens the form wheel in the overworld, Past and Future even with no Super form or only one, so you can always reach the Time jump buttons.

## [1.9.29] - 2026-12-16

### Changed
- **The Future is all desert.** It's one desert biome with the overworld's landforms, and the ground is sand. There's
  no water, ice or snow: oceans, rivers, lakes and underground water have all dried up into empty basins.
- **The Future copies what's already there.** When a Future chunk is first made and that spot already exists in the
  overworld, the overworld's blocks are copied in first, so builds from before time travel existed come along too.
  - Grass and snow become sand, and water and ice dry up.
  - Spots where players spent time don't get random ruins dropped on their builds.
  - The overworld is never generated just for this.
- Future chunks are aged in a small time budget each tick, so heavy chunks (like drying out a sea) don't lag the
  server.

Already-visited Future chunks keep how they were; the changes apply to newly made ones.

## [1.9.28] - 2026-12-16

### Fixed
- **The Future froze the server when you jumped there.** Chunks were aged while still loading, which made the server
  wait on itself. Ageing now happens just after a chunk loads (a few chunks per tick), and the chunk you land in is
  aged before you arrive.
- The form wheel's **Time jump** buttons moved to the top-right corner, out from under the hints at the bottom.

## [1.9.27] - 2026-12-16

### Changed
- **Time travel no longer needs all seven Time Stones.** One is enough to jump, but your stay is limited: 3 minutes
  per stone you carry (up to 18 minutes with six). A countdown shows above your hotbar, and when it runs out you're
  pulled back to the Present. All seven Time Stones remove the limit.

## [1.9.26] - 2026-12-16

### Added
- **Time travel with the Time Stones.** With all seven, the form wheel has **Time jump** buttons (Past, Present,
  Future). You arrive at the same spot in another time.
  - **The Past**: the same land as today (it grows from the overworld's seed) but with no structures at all, from
    before anyone came.
  - **The Future**: the same land, long dead. Trees are bare trunks, grass has gone to dirt, and plants have
    withered under a dusty grey sky. Ruins (gutted buildings, tower skeletons, rubble) stand in about every other
    chunk, on top of the usual villages and temples.
  - **Your builds in the Future**: everything players build in the overworld turns up there too, weathered: missing
    blocks, broken glass, cracked and mossy stone, rotted wool. New building shows up the next time those Future
    chunks load.
  - It works on servers: the dimensions are part of the mod's data, and the jump runs on the server.

### Fixed
- **Wall jumping:**
  - You can't climb a single wall anymore. You can't jump off the same wall twice before landing, but bouncing
    between two walls still works.
  - It no longer fires by accident: you have to be touching the wall, pushing toward it, and falling or at the top
    of a jump.
  - It no longer causes fall damage: a wall jump resets your fall on the server.
- **Skydiving:**
  - It's steered with the mouse now. Look down to dive and look ahead to glide; forward flies toward where you look,
    back arches to brake.
  - Holding sprint no longer sets you spinning.

## [1.9.25] - 2026-12-16

### Added
- **Wall running** (outside Super): sprint-jump alongside a wall while holding forward and you run along it for up to
  2 seconds, leaning in toward it, then slowly sink. Other players see it.
- **Wall jumping** (outside Super): press jump in mid-air next to a wall to kick off it, up and away. Chain them to
  climb between two walls.
- A wall run doesn't count toward fall damage. A wall jump doesn't either until you start falling again.
- Both can be turned off with **Wall run & jump** in the Chaos menu.

## [1.9.24] - 2026-12-16

### Added
- **Peel out dash**: a Chaos menu toggle that turns your spin dash into a peel out. You lean forward with your arms
  swept back and your legs whirling in a figure-8 that speeds up as you rev. It plays the same way, only the animation
  changes, and other players see it too.
- **Slope physics**: running downhill speeds you up (past your normal top speed) and uphill slows you down. Coasting
  downhill keeps picking up speed. This works for every kind of running with momentum.

## [1.9.23] - 2026-12-16

### Changed
- **Skydiving softens your landing the slower you fall.** Fall damage is capped by your fall speed while skydiving:
  - arched out flat (S): a couple of hearts at most;
  - a normal skydive: about half of what a long fall would do;
  - a full-speed dive (W or sneak): still hits hard.

## [1.9.22] - 2026-12-16

### Added
- **Skydiving.** A long freefall becomes a skydive.
  - **Pose:** you tip face-down, spread-eagle, with your head up to look where you're falling.
  - **Steering:** your movement keys steer you, and your body banks into turns.
  - **W** tucks into a head-down dive (faster fall), **S** arches you flat (slower fall), and sneak tucks hardest.
  - Other players see the pose. Fall damage still applies.
  - Off while flying, gliding, swimming, riding or in Super. Toggle: **Skydiving** in the Chaos menu.

## [1.9.21] - 2026-12-16

### Fixed
- The build failed when `bundled_sounds/` or `bundled_themes/` held a .wav or .mp3, because the build machine had no
  ffmpeg to convert it. The workflows now install ffmpeg, and a file that can't be converted is skipped with a warning
  instead of failing the build.

## [1.9.20] - 2026-12-16

### Added
- **Super themes.** Music in the repo's `bundled_themes/` folder is packed into the mod. Pick a theme for each form,
  or Off, in **Chaos menu → Super themes...**.
  - Your theme plays while you're transformed, and players near you hear it coming from you.
  - A theme named `default` plays for anyone who hasn't picked one.
  - Toggles: themes on/off, and whether you hear other players' themes.
  - Themes use the Jukebox/Note Blocks volume slider.

## [1.9.19] - 2026-12-15

### Fixed
- **Turning no longer triggers a skid.** You only skid when you let go at speed or reverse hard. Very sharp cuts at
  speed still bleed a little speed, but without the skid.

### Added
- **Your own sound effects**: the repo's `bundled_sounds/` folder is packed into the mod at build time. Name a file
  after its slot and it replaces that sound; `.wav` and `.mp3` files are converted automatically. The slots are
  spin dash charge and release, ring loss, ring pickup, badnik destroyed, spring, dash panel, monitor break,
  transform, revert and skid. Empty slots keep their vanilla sound. See `bundled_sounds/README.md`.

## [1.9.18] - 2026-12-15

### Added
- **Skid animation.** You lean back on your heels with your lead foot planted, back knee bent and arms flung out,
  while dust and a scraping sound come off the ground. Everyone nearby sees it, robot bodies included.
- **Momentum for everyone.** Ordinary running handles like a Sonic game too: sprint and let go and you slide to a
  stop, and turns at speed are a little wider.
  - Your top speed doesn't change. It's still what vanilla gives you, so sprinting, Speed and Slowness all count.
  - It's off in water, on ladders, while flying, riding, crawling, sneaking or using an item.
  - Soul sand and honey slow you as usual.
  - Turn it off with "Momentum for all" in the Chaos menu's movement page.

## [1.9.17] - 2026-12-15

### Changed
- **Momentum overhaul** (Super running, and Speedy's run):
  - **Letting go:** your speed carries on and you skid to a stop, kicking up dust from the ground. Sneak to brake
    harder.
  - **Turning:** the faster you go, the wider you turn. Cornering harder than you can grip turns into a drift that
    bleeds speed.
  - **Reversing at speed:** you dig in and skid before you can turn around.
  - **Jumps and boosts:** jumps carry your speed, and springs, dash panels and hits add to it instead of being
    overwritten. Ice makes it slipperier.

## [1.9.16] - 2026-12-15

### Added
- **Hijacking.** A machine (in a body or projected) can press **G** at someone else's bot within 8 blocks to hack it.
  The bot freezes, and a quick-time event starts: type the arrow sequence with your movement keys before time runs
  out.
  - Success: the bot is yours.
  - Failure: you get shocked and the bot attacks you.
  - Tougher bots (armoured core, hood) have longer sequences. Damaged or stunned ones have shorter sequences.
  - The owner is warned either way.
- **EMP Grenade** (crafts 4): thrown, it bursts into a 7-block pulse.
  - Comet bots: knocked out for 10 seconds, with any pilot link cut.
  - Robot bodies: blaster, jetpack and shield jammed, plus a stagger.
  - Projections: flicker.
  - Badniks, drones, golems and the Chrome Comet: heavy damage.
- Advancement: Hostile Takeover.

## [1.9.15] - 2026-12-15

### Fixed
- **Custom part textures map correctly** when the texture's size doesn't match the project resolution. The importer
  now reads each texture's own UV size, which Blockbench 4.9 and later save per texture. Box UV cubes that store only
  a UV offset are also laid out properly.
- Semi-transparent pixels in a custom part's texture now blend, as in Blockbench, instead of being cut out.
- Groups hidden in Blockbench (eye icon off) are left out, as hidden cubes already were.
- **Blockbench 5 files**: group rotations, pivots and visibility (kept in a separate list in that format) are now
  read, so rotated groups come out the way they look in Blockbench.

## [1.9.14] - 2026-12-15

### Fixed
- Custom parts on a robot body now take the Super tint, the energy aura and Dark Super's smoke, like the rest of the
  robot.

## [1.9.13] - 2026-12-15

### Changed
- **Robot bodies move like players.** A player's robot body is now posed from their player model, so it does every
  player animation: walking, sneaking, swimming, swinging, Super flight and boosts, snowboard tricks. The snowboard,
  held items and the emerald swirl draw on robots too.
- **The Super aura works on robot bodies**: the form's tint, the energy aura and Dark Super's smoky shell all wrap
  the robot.
- **Machine minds are Copycats.** Uploading at a Data Core switches you to the Copycat personality, and it stays
  that way while you're a machine.
- A robot design that wears a Minecraft skin now shows that skin on the player who's in it.
- Armour and capes aren't drawn on robot bodies (armour still protects).

### Fixed
- Custom parts (imported or bundled) now show as holograms on projections. Before, they didn't draw at all.

## [1.9.12] - 2026-12-15

### Added
- **Data Core**: a new block where you upload yourself into a robot. Right-click it holding a Bot Core. It's your
  anchor from then on, and right-clicking another one moves the anchor.
- **Projections**: without a body you're a flickering hologram of your last robot.
  - You can't be hurt (mobs ignore you) and you can fly.
  - You can't fight, mine, build or use items, apart from Data Cores, workshops, Bot Cores and the Bot Remote.
- **Waking at the core**: when your body is destroyed, its core drops and you respawn at your Data Core as a
  projection.
- **The tether**: a projection that strays more than 96 blocks from its Data Core (or into another dimension) has
  49 minutes before it's torn back. The timer recharges while you're back in range, and the HUD shows the distance and
  the time left.
- `/chaossuper human <player>` (operators): the only way back to human. A body you were in is handed back as a core.
- Settings: `robots.dataCoreRange`, `robots.projectionMinutes`.

### Changed
- **Becoming a machine is permanent.** Sneak-using a Bot Core no longer turns a human into a robot; that needs a Data
  Core. Sneak + G now **ejects** you into a projection (the body stays behind) instead of making you human.
- Dying as a machine no longer turns you human.

### Fixed
- The Robot Workshop now drops when mined with a pickaxe.

## [1.9.11] - 2026-12-15

### Added
- **Become your robot.** Sneak-use a Bot Core to move into that body.
  - You look like your robot, and its parts set your armour, strength, speed and jumping.
  - Machines don't eat, breathe or get poisoned. A jetpack makes falls a glide; a blaster arm fires with the new
    **Machine key (G)**.
- **Hop bodies.** Look at any of your bots and press **G** to transfer into it; your old body stays behind as a bot.
  **Sneak + G** steps out and leaves the body standing. Sneak-using another core swaps bodies.
- **Remote piloting.** Sneak-use the Bot Remote at one of your bots to see through it and drive it with your own
  controls (punch, blaster, jetpack flight), while your body stays put. **G** disconnects; getting hurt snaps you back.
- **Separate arms and legs.** Each arm and each leg takes its own part (and its own custom part) in the workshop.
  Existing robots keep their look: the left side copies the right.
- **Parts that break.** Hits land on a part depending on where they come from (head, each arm, each leg, back, core).
  Worn parts look scorched; broken ones go dark, spark, and stop working (weak arm, limp, offline jetpack or shield,
  failing sensors). **Repair** at a Robot Workshop replaces them (iron, plus redstone per broken part).
- **Refit yourself** at a Robot Workshop while you're a machine.
- Bot Core tooltips list each part's condition. Advancements: Ghost in the Machine, Remote Possibility.
- Settings: `robots.machineForm`, `robots.piloting`.

### Changed
- The workshop's build cost moved into the Build button's tooltip, to make room for the extra part rows.

## [1.9.10] - 2026-12-15

### Added
- **Name your robot in the workshop**: a name field under the preview. The name goes on the Bot Core and over the
  robot's head, and stays with it when you pack it up.
- **Command an army**:
  - You can now have up to 24 bots out (was 4), and the remote reaches 128 blocks (was 64).
  - **Squads**: right-click a bot with the remote to move it to the next squad (1 to 5). Sneak-use the remote at
    nothing to pick which squad it commands, or All bots. Every order goes to the squad you've picked.
  - **Formations**: bots stand in rings around and behind you when following, spread around the spot when guarding
    or sent somewhere, instead of piling up. Guard now holds the spot where you are when you give the order.
  - Messages say how many bots took the order.
- **One-click build in the repo**: Actions > **Build the mod (no release)** > Run workflow builds a jar from any branch,
  tag or commit and attaches it to the run for download, without publishing anything.

## [1.9.9] - 2026-12-15

### Added
- **Templates of every built-in robot part, in game.** In the Robot Workshop's **Import part...** screen,
  **Get templates** saves a Blockbench model of each built-in part into `chaossuper_parts/templates`.
  - That's all four heads, three arms, three legs, three backs and the body.
  - Each one is laid out exactly the way the importer expects (joint at 0,0,0, greyscale texture embedded).
  - Open one in Blockbench, change it, save, and it shows up in the import list. Templates and your own files in
    subfolders are listed too.
  - The same templates are in the repo under `docs/robot_part_templates/`.
- **Bundled parts**: `.bbmodel` files placed in the repo's `bundled_parts/<slot>/` folder are packed into the built
  mod as ready-made robot parts.
  - They load on every server and can't be deleted or overwritten in game.
  - A part with an all-grey texture takes the robot's paint colours automatically.
  - See `bundled_parts/README.md`.

## [1.9.8] - 2026-12-15

### Added
- **Custom robot parts.** In the Robot Workshop, **Import part...** uploads a Blockbench `.bbmodel` from your
  `chaossuper_parts` folder as a part for a slot: head, arms, legs, back or the new **body** slot.
  - The server stores it in `config/chaossuper/robot_parts/<slot>/` and sends it to everyone there who needs to see it.
  - In the workshop, every slot cycles through its built-in parts and then the imported ones.
  - An imported part replaces that slot's built-in pieces and moves with the robot's animations. It can take the
    robot's paint colours for that slot, and any texture named "glow" glows.
  - Model around 0,0,0 at the joint: the neck, right shoulder, right hip, mid-back or waist. Model the right arm or
    leg; the left is mirrored.
  - Server owners can drop `.bbmodel` files into those folders too, then run `/chaossuper parts reload`.
    `/chaossuper parts list` and `/chaossuper parts delete <id>` are there as well.
  - Settings: `robots.customParts`, `importPermissionLevel`, `maxPartKilobytes`, `maxParts` and `maxPartsPerPlayer`.
- **Elemental shields**: Flame, Bubble and Lightning Shield monitors, each made from a Shield Monitor. A shield takes
  one hit for you, then pops. Press jump in mid-air for its move:
  - **Flame** dashes forward and makes you immune to fire.
  - **Bubble** slams down and bounces you high, and lets you breathe underwater.
  - **Lightning** double-jumps.
- **Bumper** block: touch it and you're flung away with a "boing". Sneak to stand on it safely.
- **Four new personalities**: **Acrobatic** (a flipping double jump, half fall damage), **Noble** (+2 hearts, and
  players near you take less damage), **Reckless** (Strength and Speed below half health, harder hits) and
  **Cheerful** (Jump Boost, +1 luck, a happy jump). The quiz has two new questions, and Copycats can scan new mobs for
  them.

### Fixed
- **Personality moves have their own animations instead of the walk cycle:**
  - Clever's flight (arms out, legs paddling, a forward tilt)
  - Tough's glide (body flat, arms straight ahead)
  - Psychic's float down
  - Acrobatic's flip
  - Cheerful's jump
- **Running on water uses the running animation**, both Speedy's run and Super's, instead of walking or flying.

## [1.9.7] - 2026-12-15

### Added
- **Comet robots: design and build your own robot.**
  - **Robot Workshop**: a block with a designer screen. It has a live 3D preview you can drag to turn, five part
    slots, eight colour channels (head, body, arms, legs, back, trim, joints, glow) that take a palette swatch or any
    hex colour, Random and Reset buttons, and an optional Minecraft skin by player name.
  - **Pre-made parts**, all of them recolourable:
    - Head: Dome, Crest, Horned or Hood
    - Arms: Claws, Heavy Fists or Blaster (shoots from range)
    - Legs: Standard, Thrusters or Springs
    - Back: none, Jetpack (flies after you), Shield Gen or Fins
    - Core: Standard, Overcharged, Armored or Repair
    Each part changes the bot's stats.
  - **Bot Core**: holds a design. Build one at the workshop (8 iron, 4 redstone, a Chaos Shard), use it on the ground
    to deploy the bot, and sneak-right-click the bot to pack it back up. Edit a core's design for free by holding it
    at the workshop. A destroyed bot drops its core.
  - **Bot Remote**: use it to switch your bots between Follow, Stay and Guard. Sneak-use at a creature to make them
    attack it, or on a block to send them there.
  - Bots defend you like wolves, repair with iron ingots, glow in their glow colour, and power down when told to stay.
  - New advancements, and a `robots` settings section.

### Changed
- **The robot boss is now the original Chrome Comet**, built from the same Comet robot model in chrome, black and red.
  It fights the same way. The old boss, its remote item and its spawn egg were renamed, so any already summoned are
  gone.

## [1.9.6] - 2026-12-15

### Changed
- **True Chaos Emeralds are 10× as good as normal ones.** Super, Hyper and TRUE Super power scale with the share of
  your Chaos Emeralds that are True, and so does how long your rings last. All seven True gives 10× the power and
  rings that last 10× as long; three True and four normal gives about 4.9×. They never burn out. The multiplier is
  `forms.trueEmeraldMultiplier`.

### Added
- A robot boss called down with Eggman's Remote (replaced in 1.9.7 by the original Chrome Comet).

### Tested
- A Ring Bag portal into the Nether (and back) while Super now runs in the automated test on a dedicated server and
  works there.

## [1.9.5] - 2026-12-15

### Fixed
- **Ring Bag portals no longer crash the game when they lead somewhere unloaded.** The destination chunk is loaded
  first and held open with a portal ticket (as Nether portals do). The trip happens just after the world tick
  instead of in the middle of it. If anything still goes wrong, it's logged and the trip is skipped instead of taking
  the server down.

### Changed
- **The Emerald Pouch has its own screen**: use it to open six rows of gem slots (gems only) above your inventory.
  - Beside the slots is a checklist of every set (Chaos, Dark Chaos, Sol, Time Stones, Fractured, Master Emerald,
    Phantom Ruby), so you can see exactly what's inside.
  - Gems you have are lit, missing ones are dimmed, spent ones show a power bar and burned-out ones are tinted red.
  - The pouch is locked in its slot while it's open.
  - Sneak-use still sweeps all your gems in.
  - Its capacity is now 54. A pouch holding more gives the extras back when you open it.

## [1.9.4] - 2026-12-14

### Added
- **Emerald power**: Chaos, Sol and Fractured Emeralds now spend their power while they keep you transformed.
  - A full gem lasts about 20 minutes of transformation, and TRUE Super burns them twice as fast.
  - A gem with nothing left **burns out** and stops counting until it has recharged to a quarter, so you'll drop to
    Hyper or revert.
  - Recharging: slowly in your inventory while you're not transformed, in about 3 minutes on an Emerald Pedestal,
    and 6× faster near a placed Master Emerald.
  - Gems show their power on an item bar and in their tooltip, and the HUD's emerald row shows a little power bar.
  - `/chaossuper charge <players> <percent>` sets it. Everything is configurable, and it can be turned off.
- **Hyper abilities**: in Hyper each Chaos Emerald colour you carry gives an ability. Green heals and grows plants,
  red gives strength and burning hits, blue gives water powers, yellow speed and haste, cyan high jumps, purple
  night vision and makes hostile mobs glow, and white gives resistance. Go Hyper with just one emerald and you still
  get its ability. Each emerald's tooltip says which it gives.
- **The Ring Bag holds your rings**: up to 2,147,483,647 of them in one slot.
  - It sweeps up rings from your main inventory (your hotbar is left alone).
  - Rings in it count for transforming, the drain and abilities.
  - Right-click it in your inventory to take out a stack, or click it with rings to put them in.
  - Its name and item bar show the count, and so does the HUD.
  - `/chaossuper rings <players> <amount>` bags rings directly.

### Changed
- **Thrown rings use the Warp Ring model**: a small spinning golden ring in flight that swells into a full-size ring
  with the glowing portal inside when it opens.
- Getting hit spills loose rings before any from the bag.

## [1.9.3] - 2026-12-14

### Added
- **TRUE Super has its own transformation**: all 23 emeralds that power it swirl around you. The seven Chaos, seven
  Sol and seven Dark Chaos Emeralds form three tilted rings spinning different ways like an atom, and the two
  Fractured Emeralds loop through the middle. Each gem leaves a trail in its set's colour. The swirl speeds up and
  closes in, then every gem dives into you in a burst of fireworks. When you revert, all 23 scatter into the sky.
- **Things from the Sonic movies**:
  - **Ring Bag**: sneak-use to remember a spot, then throw a ring to open a golden portal back to it for 10 seconds.
    It works across dimensions.
  - **Sonic's Quill**: a burst of blue lightning that strikes every hostile mob nearby and wrecks Badniks.
  - **Eggman Drones**: Robotnik's hovering drones. They circle you and fire a red laser after a charge-up you can see.
    They spawn in open country and from a new spawner in the Eggman Badnik Base.
  - **Donut**: a snack that gives a short Speed boost.
  - Three new advancements, and the new items are in the Eggman Base, Green Hill Outpost and Sky Sanctuary chests.

### Fixed
- **The snowboard no longer gets you killed by fall damage.** You take no fall damage while riding it, or for a moment
  after stepping off (`gear.snowboardNoFallDamage`).

## [1.9.2] - 2026-12-14

### Added
- **TRUE Super**: when Super, Burning, Omega and Dark are all available to you at once, you can become all four at
  the same time. That means carrying the seven Chaos, seven Sol and seven Dark Chaos Emeralds and both Fractured
  Emeralds. It's the strongest form in the mod (2000% power) and has every one of their powers: Burning's fire,
  Dark's aura and black lightning, and Omega's Chaos Control without Time Stones. Its aura and HUD cycle through all
  four forms' colours, and it has its own long transformation with a burst of colour. It needs 200 rings to start and
  burns about 3.3 a second. Pick it on the form wheel, or use `/chaossuper true <player>`. It has a hidden advancement
  and a Figura amplifier (7), and it can have its own form skin.
  Settings: `forms.trueEnabled`, `forms.truePower`, `rings.minRingsTrue`, `rings.drainTicksTrue`.

## [1.9.1] - 2026-12-14

### Changed
- **The snowboard is now held, not placed.** Hold it in your main hand and you're riding: steer by looking, hold
  forward to push off, back or sneak to brake, and switch items to step off. It picks up speed downhill (fastest on
  snow and ice), carries it through jumps and hops up 1-block bumps. It throws up snow spray and swishes as you carve.
- **Snowboard animations**: a sideways crouched stance that sinks lower the faster you go, leaning into turns with
  the arms out for balance, a board grab when you catch air, a 360 spin on big air, and a squash on landing.
  The board is drawn under your feet instead of in your hand.
- The "Gotta Board Fast" advancement is now for getting a snowboard. Snowboards placed in old worlds still work.
- Versions now go up in small steps (1.9.1, 1.9.2, ...).

### Added
- **Three new structures** (the Zone Compass and `/chaossuper zone` find them too):
  - **Sky Sanctuary**: a giant floating island high in the sky with a white-and-gold temple, a ring of pillars, four
    bridges lined with rings, and the altar of the seven Sol Emeralds; one is still on its pedestal. Its chest
    has the best loot in the mod (a Sol or Chaos Emerald every time). Rare; anywhere in the Overworld.
  - **Eggman Badnik Base**: a steel factory with two Motobug spawners, a Ring Monitor and a chest of Eggman tech
    (Dummy Ring Bombs, Fake Emeralds, iron and redstone). Plains, savanna, badlands, desert and windswept hills.
  - **Giant Ring**: a huge golden ring on a checkered platform with rings and Star Posts. Its chest has a one in
    four chance of a Chaos Emerald, as if you'd cleared a Special Stage. Plains, meadows, flower fields and savanna.

## [1.9.0] - 2026-12-14

### Added
- **Standing on a placed Master Emerald** powers you up: you transform straight away (Master Super, or better if your
  own gems allow it) and it costs no rings. The power lasts 30 seconds after you step off; then, unless you carry
  emeralds of your own, you revert. Settings: `forms.masterEmeraldStandEnabled` and
  `forms.masterEmeraldStandSeconds`.

### Testing
- Investigating the report that the game stops responding after tabbing out. The automated test now loses focus,
  minimizes and comes back while Super and moving.

## [1.8.0] - 2026-12-14

### Changed
- **Chaos Shard tools and armor are now recoloured netherite**: netherite's own shapes and armor, in chaos-teal.
  The textures are made from the game's netherite textures when the mod is built, so none are stored in the repo.
- Motobugs hit a little softer (2 damage instead of 3).
- Releases are now numbered (`v1.8.0`, ...). Each release's notes show its changes and the jar's SHA-256
  fingerprint, so you can check your download.

### Added
- **Four emerald structures**:
  - **Hidden Palace Altar**: a round shrine with seven pedestals, one still holding a random Chaos Emerald.
  - **Chaos Crystal Geode**: a hollow geode deep underground, with chaos ore, a pedestal and a chest.
  - **Ruined Emerald Tower**: climb to the emerald on top. It's a Fake two times in three.
  - **Angel Island Altar**: a very rare stepped temple with the **Master Emerald** on top.
- The Zone Compass knows all seven zones. Taking a pedestal's emerald or mining a Master Emerald now counts as
  looting a zone.

## [1.7.0] - 2026-12-14

### Added
- **Sonic gear**:
  - **Piko Piko Hammer**: knockback hits, a charged ground-slam shockwave and a Hammer Jump.
  - **Shovel Claws**: dig, climb walls and glide.
  - **Air Shoes**: speed, an air dash and a hover, with no fall damage.
  - **Inhibitor Ring**: throws a Chaos Spear.
  - **Dummy Ring Bomb**: a ring that explodes.
- **Chaos Shard tools and armor**: they mend themselves while you're Super. The full armor set halves ring drain,
  keeps your rings when you're hit and adds a little speed.
- **Zone Compass** and `/chaossuper zone`: point to the nearest structure that hasn't been looted yet.
- **Emerald Pouch**: holds every gem in one slot, and they still count.
- **Ring magnet**.
- **Keep your gems when you die** (on by default).
- **ChaosSuper Field Guide**: an in-game guide book.

## [1.6.0] - 2026-12-14

### Added
- **Speed effects**, with an Effects tab in the menu:
  - Wind streaks and a rising wind sound.
  - Anime speed lines.
  - Sonic booms.
  - Landing impacts with camera shake.
  - Water blown aside when you race across or just above it: walls of spray, a rooster tail, mist, wakes and
    rushing-water sounds.

## [1.5.0] - 2026-12-14

### Added
- **Custom skins for every form**: upload a 64x64 PNG per form, and everyone sees it when you transform.
- **Spin Dash**: crouch, tap jump to rev, then release.
- **Motobug Badniks**: wreck one to free an animal.
- **Emerald Radar**: beeps faster near Chaos Emeralds.
- **Chili dogs**.

## [1.4.0] - 2026-12-14

### Added
- **Warp Rings**: link two rings, pass through one to come out of the other, and see a hologram of the other side.
- **Snowboard**.
- **Item monitors**: Speed Shoes, Shield, Invincibility and 1-Up.
- **Star Posts** and **ring pickups**.
- **Classic ring loss** (toggleable).
- **Fake Chaos Emeralds**.
- **Speedy's own run animation** and spin jump.
- Three rare structures: **Emerald Shrine**, **Green Hill Outpost** and **Snowy Lodge**.

## [1.3.0] - 2026-12-14

### Added
- **Team Super**: a full set of emeralds shared between nearby players.
- **True Chaos Emeralds**, with chat announcements.
- **Dark Super's own aura**.
- **Neo**: unlocked by a Copycat who biocopies a Super.
- Copycat alerts.
- **Form wheel**: pick a form, or merge two.

## [1.2.0] - 2026-12-14

### Added
- Every Chaos Emerald and the Master Emerald use the brilliant-cut gem model.
- The Dark Chaos Emerald set.
- **Revert animation**: the emeralds fly off into the sky.
- **Personalities**, chosen with the Personality Quiz book (Copycat included).
- A Figura avatar starter.

## [1.1.0] - 2026-12-14

### Added
- Master Super, Burning Super and Omega.
- Fractured Emeralds, Sol Emeralds, Time Stones and the Phantom Ruby.
- Super animations.
- 3D gems.
- Stronger stats in Soulbound Turnbattle battles while Super.
- Figura triggers.

## [1.0.0] - 2026-12-14

### Added
- The seven Chaos Emeralds, the Master Emerald, Chaos ore and shards, and rings (from gold nuggets).
- Super and Hyper forms with Sonic-style flight and running, Chaos Control and the homing attack.
- The in-game menu and config, and the deco blocks.
