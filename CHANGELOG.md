# Changelog

Every release of ChaosSuper (Minecraft 1.21.1, Fabric). The newest is at the top. Earlier builds were all published
as `1.0.0`; the versions below 1.8.0 are those builds, numbered afterwards.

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
