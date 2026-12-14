# ChaosSuper Figura avatar

A base [Figura](https://modrinth.com/mod/figura) avatar that reacts to ChaosSuper.

**Setup:** copy the `ChaosSuperAvatar` folder into `.minecraft/figura/avatars/`. In Figura's wardrobe, pick it and
upload it so other players see it too.

## What it does out of the box (no model needed)

- **Nameplate:** shows your form (SUPER, HYPER, MASTER, BURNING, OMEGA, DARK, NEO in its colour) and your personality.
- **Particles:** each form has its own trail: end rods for Super, glow for Hyper, green sparks for Master, flames for
  Burning, portal swirls for Omega, smoke for Dark, glow for Neo.

## Adding your own model

Drop a `model.bbmodel` into the folder. Any of these optional bones and animations are switched automatically:

- **Bones:** `SuperQuills`, `HyperQuills`, `DarkQuills`, `NeoVisor`, `MasterAura`, `BurningFlames`, `OmegaWings`,
  `PersonalityBadge`
- **Animations:** `transform`, `super_idle`, `revert`

Edit `ON_FORM`, `ON_REVERT` and `ON_PERSONALITY` in `script.lua` to do anything else.

## How it reads ChaosSuper

The script reads three status effects ChaosSuper puts on you:

- **`chaossuper:super_form`:** your form while transformed.
- **`chaossuper:transforming`:** set during the transformation animation.
- **`chaossuper:personality`:** hidden, always on, tells your personality.

Their amplifiers say which form or personality you have; the lists are at the top of `script.lua`. Only you can see
your own effects, so the script reads them on your client and pings the result to everyone.
