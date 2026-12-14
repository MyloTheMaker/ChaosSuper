#!/usr/bin/env bash
# Drives the client-test workflow: a local server (commands via srv/cmds.txt) and a real client (Xvfb :99).
set -u
cmd() { echo "$*" >> srv/cmds.txt; sleep "${2:-0}"; }
say() { echo "$1" >> srv/cmds.txt; }
shot() { sleep "${2:-1}"; import -window root "shots/$1.png" && echo "shot $1"; }
key() { xdotool search --name "Minecraft" windowactivate --sync key --clearmodifiers "$@" 2>/dev/null || xdotool key "$@"; }
mkdir -p shots

GEMS=(green_chaos_emerald red_chaos_emerald blue_chaos_emerald yellow_chaos_emerald dark_cyan_chaos_emerald
      dark_purple_chaos_emerald white_chaos_emerald chaos_fractured_emerald master_emerald)
say "op Tester"; say "gamerule doDaylightCycle false"; say "time set noon"; say "weather clear"; say "gamerule doMobSpawning false"
say "gamemode survival Tester"
say "fill -8 99 -8 8 99 12 chaossuper:checkered_soil"; say "fill -8 100 -8 8 110 12 air"; say "fill -8 99 6 8 99 12 chaossuper:shrine_tiles"
x=-4
for g in "${GEMS[@]}"; do
  say "setblock $x 100 3 chaossuper:emerald_pedestal[lit=true]{Gem:{id:\"chaossuper:$g\",count:1}}"; x=$((x+1))
done
say "setblock 0 100 7 chaossuper:master_emerald"
say "setblock -2 100 7 chaossuper:yellow_spring"; say "setblock 2 100 7 chaossuper:red_spring"; say "setblock 4 100 6 chaossuper:dash_panel[facing=north]"
say "setblock -4 100 7 chaossuper:ring_monitor"; say "setblock 5 100 7 chaossuper:goal_sign[face=1]"
x=-3
for g in dark_green_chaos_emerald cyan_chaos_emerald dark_red_chaos_emerald purple_chaos_emerald red_sol_emerald; do
  say "summon item $x 100.2 5 {Item:{id:\"chaossuper:$g\",count:1},PickupDelay:32767,Age:-32768}"; x=$((x+1))
done
say "clear Tester"
i=0
for g in red_chaos_emerald dark_blue_chaos_emerald yellow_chaos_emerald dark_white_chaos_emerald cyan_chaos_emerald dark_fractured_emerald blue_sol_emerald phantom_ruby ring; do
  say "item replace entity Tester hotbar.$i with chaossuper:$g"; i=$((i+1))
done
say "chaossuper emeralds Tester chaos"; say "chaossuper emeralds Tester dark"; say "give Tester chaossuper:ring 99"
say "tp Tester 0.5 100 -1.5 0 25"
sleep 12
shot 01_pedestals_and_hand 2
say "tp Tester 0.5 100.3 1.2 0 18"; shot 01b_pedestal_closeup 2
say "tp Tester 0.5 100 -1.5 0 25"; sleep 1
key e; shot 02_inventory_flat_sprites 2; key Escape; sleep 1
# third-person front view
key F5; sleep 0.5; key F5
say "tp Tester 0.5 103 -1.5 180 10"; sleep 2
say "chaossuper super Tester"; shot 03_transform_curl 1.2; shot 04_transform_burst 1.0; shot 05_super_hover 2
say "chaossuper revert Tester"; shot 05b_revert_burst 0.4; shot 05c_revert_sky 0.9; sleep 3
say "chaossuper super Tester"; sleep 3
# fly forward with a repeating command block so the cruise/boost poses and lean show
# move sideways (relative to where Tester faces) so the front camera sees the flight pose and lean side-on
say "tp Tester -20 104 30 180 10"; sleep 1
say "setblock 6 95 -6 repeating_command_block{auto:1b,Command:\"execute as Tester at @s run tp @s ~0.45 ~ ~\"}"; shot 06_super_cruise 2.5
say "setblock 6 95 -6 repeating_command_block{auto:1b,Command:\"execute as Tester at @s run tp @s ~1.5 ~ ~\"}"; shot 07_super_boost 1.5
say "setblock 6 95 -6 air"; say "tp Tester 0.5 103 -1.5 180 10"; sleep 1
say "chaossuper revert Tester"; sleep 3
say "chaossuper master Tester"; sleep 3.5; shot 08_master 0.5
say "chaossuper revert Tester"; sleep 3
say "chaossuper burning Tester"; sleep 3.5; shot 09_burning 0.5
say "chaossuper revert Tester"; sleep 3
say "chaossuper dark Tester"; sleep 3.5; shot 09b_dark 0.5
say "chaossuper revert Tester"; sleep 3
say "chaossuper omega Tester"; shot 10_omega_transform 2.5; sleep 3; shot 11_omega 0.5
say "chaossuper revert Tester"; sleep 2
key F5; sleep 0.5
say "tp Tester 0.5 100 -1.5 0 40"; shot 12_pedestals_close 2
say "tp Tester 0.5 100.5 4.6 0 28"; shot 12b_master_emerald_block 2
say "chaossuper personality set Tester clever"; sleep 1
say "item replace entity Tester weapon.mainhand with chaossuper:personality_quiz"; sleep 1
xdotool search --name "Minecraft" windowactivate --sync 2>/dev/null; xdotool click 3; shot 13_quiz 1.5
xdotool click --repeat 1 1; sleep 0.5; key Escape; shot 14_personality_hud 1
say "chaossuper emeralds Tester true"; sleep 2
say "clear Tester"; say "chaossuper emeralds Tester chaos"; say "chaossuper emeralds Tester dark"; say "chaossuper emeralds Tester sol"
say "give Tester chaossuper:ring 99"; sleep 1
key h; shot 15_form_wheel 1.5; key Escape; sleep 0.5
say "chaossuper status Tester"
echo done
