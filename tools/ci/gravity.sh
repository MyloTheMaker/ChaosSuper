#!/usr/bin/env bash
# Gravity check for the client test: a small planet with a Gravity Core, walk across it and over the edge,
# screenshots along the way and GRAVDEBUG lines (camera vs aim) in the client log.
set -u
say() { echo "$1" >> srv/cmds.txt; }
shot() { sleep "${2:-1}"; import -window root "shots/$1.png" && echo "shot $1"; }
key() { xdotool search --name "Minecraft" windowactivate --sync key --clearmodifiers "$@" 2>/dev/null || xdotool key "$@"; }
ccmd() { key t; sleep 0.6; xdotool type --delay 30 "$1"; sleep 0.3; key Return; sleep 0.3; xdotool mousemove 2 2; }
mkdir -p shots
say "op Tester"; say "difficulty peaceful"; say "gamerule doImmediateRespawn true"; say "kill @e[type=!minecraft:player]"
# the player may have died while the world loaded: press Respawn
xdotool mousemove 638 402 click 1; sleep 3
say "gamerule doDaylightCycle false"; say "time set noon"; say "weather clear"; say "gamerule doMobSpawning false"
say "effect give Tester resistance infinite 255 true"; say "gamemode survival Tester"
say "forceload add 0 0 48 48"; sleep 2
say "fill 10 90 10 38 130 38 air"
say "fill 20 100 20 28 108 28 stone"; say "fill 20 108 20 28 108 28 grass_block"
say "setblock 24 104 24 chaossuper:gravity_core{Mode:${GRAVITY_MODE:-3}}"
say "tp Tester 24.5 109.1 24.5 -90 20"
sleep 8
ccmd "/chaosgravdebug"; sleep 1; xdotool mousemove 640 360
shot g00_on_top 2
for i in 1 2 3 4 5 6; do
  xdotool keydown w; sleep 1.2; xdotool keyup w
  shot g0${i}_walk 1.5
done
# turn a little with the mouse and keep walking round
xdotool mousemove_relative --sync 120 0; sleep 0.5
for i in 7 8 9; do
  xdotool keydown w; sleep 1.2; xdotool keyup w
  shot g0${i}_walk 1.5
done
