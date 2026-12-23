#!/usr/bin/env bash
# Slope check: stand on the side of a sphere planet (a staircase of blocks under sideways gravity) and watch whether the
# hitbox (F3+B) keeps up with the player. GRAVDEBUG lines log box centre vs position.
set -u
say() { echo "$1" >> srv/cmds.txt; }
shot() { sleep "${2:-1}"; import -window root "shots/$1.png" && echo "shot $1"; }
key() { xdotool search --name "Minecraft" windowactivate --sync key --clearmodifiers "$@" 2>/dev/null || xdotool key "$@"; }
ccmd() { key t; sleep 0.6; xdotool type --delay 30 "$1"; sleep 0.3; key Return; sleep 0.3; xdotool mousemove 2 2; }
mkdir -p shots
say "op Tester"; say "difficulty peaceful"; say "gamerule doImmediateRespawn true"; say "kill @e[type=!minecraft:player]"
xdotool mousemove 638 402 click 1; sleep 3
say "gamerule doDaylightCycle false"; say "time set noon"; say "weather clear"; say "gamerule doMobSpawning false"
say "effect give Tester resistance infinite 255 true"; say "gamemode survival Tester"
say "forceload add 0 0 48 48"; sleep 2
say "fill 10 85 10 38 125 38 air"
# a sphere of stone, radius 8, round (24,104,24)
for dy in $(seq -8 8); do
  r=$(python3 -c "import math;print(int(math.sqrt(max(0,72-$dy*$dy))))")
  for dz in $(seq -$r $r); do
    dx=$(python3 -c "import math;print(int(math.sqrt(max(0,$r*$r-$dz*$dz))))")
    say "fill $((24-dx)) $((104+dy)) $((24+dz)) $((24+dx)) $((104+dy)) $((24+dz)) stone"
  done
done
sleep 3
say "setblock 24 104 24 chaossuper:gravity_core{Mode:0}"
sleep 1
# on the side, about 45 degrees down from the top
say "tp Tester 24.5 111.5 31.5 180 30"
sleep 8
ccmd "/chaosgravdebug"; sleep 1; xdotool mousemove 640 360
key F3+b; sleep 0.5
shot s00_standing 1.5
# walk around on the slope (this is when the hitbox fell behind): forward, sideways, back
xdotool keydown w; sleep 0.6; shot s01_walk_fwd 0; sleep 0.6; xdotool keyup w; shot s02_stopped 0.3
xdotool keydown d; sleep 0.6; shot s03_walk_side 0; sleep 0.6; xdotool keyup d; shot s04_stopped 0.3
xdotool keydown s; sleep 0.6; shot s05_walk_back 0; sleep 0.6; xdotool keyup s; shot s06_stopped 0.3
xdotool keydown a; sleep 0.6; shot s07_walk_side 0; sleep 0.6; xdotool keyup a; shot s08_stopped 0.3
shot s09_later 2
