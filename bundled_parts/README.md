# Bundled robot parts

Put your own Blockbench models here and they're packed into the built mod as ready-made Comet robot parts. They
load on every server and appear in the Robot Workshop alongside the built-in parts and anything imported in game.

```
bundled_parts/
  head/   neck joint at 0,0,0
  arms/   right shoulder at 0,0,0 (model the right arm; the left is mirrored)
  legs/   right hip at 0,0,0 (model the right leg; the left is mirrored)
  back/   mid-back at 0,0,0
  body/   waist at 0,0,0
```

- Files must be `.bbmodel`, saved from Blockbench with the texture embedded. The file name becomes the part's name
  (lowercase letters, digits and underscores; `My Head.bbmodel` becomes `my_head`).
- If a part's texture is all greys, it takes the robot's paint colours for that slot. A coloured texture is drawn
  as it is. Any texture whose name contains "glow" glows.
- Bundled parts can't be deleted or overwritten in game. To change one, change the file here and rebuild.
- The templates in `docs/robot_part_templates/` (also saved in game by **Get templates**) are a good starting point.

This folder is yours: the mod's build only copies what's in it.
