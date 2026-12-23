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
say "op Tester"; say "gamerule doDaylightCycle false"; say "time set noon"; say "weather clear"; say "gamerule doMobSpawning false"; say "kill @e[type=chaossuper:motobug]"
say "effect give Tester resistance infinite 255 true"; say "effect give Tester regeneration infinite 255 true"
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
# the Style & Super forms menu (client command /chaosstyle tab preview variant)
ccmd() { key t; sleep 0.6; xdotool type --delay 30 "$1"; sleep 0.3; key Return; sleep 0.3; xdotool mousemove 2 2; }
ccmd "/chaosstyle 0 0 2"; shot 02a_style_look_rainbow_trail 2.5; key Escape; sleep 0.8
ccmd "/chaosstyle 0 0 4"; shot 02b_style_look_flame_trail 2.0; key Escape; sleep 0.8
ccmd "/chaosstyle 1 1 1"; shot 02c_style_anim_transform_roar 1.6; key Escape; sleep 0.8
ccmd "/chaosstyle 1 1 5"; shot 02d_style_anim_transform_meditate 1.8; key Escape; sleep 0.8
ccmd "/chaosstyle 1 2 1"; shot 02e_style_anim_homing_kick 0.9; key Escape; sleep 0.8
ccmd "/chaosstyle 1 3 3"; shot 02f_style_anim_fly_relaxed 1.5; key Escape; sleep 0.8
ccmd "/chaosstyle 1 3 5"; shot 02g_style_anim_fly_swimming 1.5; key Escape; sleep 0.8
ccmd "/chaosstyle 1 4 4"; shot 02h_style_anim_run_skating 1.5; key Escape; sleep 0.8
ccmd "/chaosstyle 1 5 4"; shot 02i_style_anim_revert_knee 1.6; key Escape; sleep 0.8
ccmd "/chaosstyle 1 6 6"; shot 02j_style_anim_victory_salute 1.6; key Escape; sleep 0.8
ccmd "/chaosstyle 1 6 7"; shot 02k_style_anim_victory_peace 1.6; key Escape; sleep 0.8
ccmd "/chaosstyle 1 6 99"; shot 02k2_style_custom_backflip_a 1.0; shot 02k3_style_custom_backflip_b 0.6; key Escape; sleep 0.8
ccmd "/chaosstyle template"; sleep 1.5
ccmd "/chaosstyle gallery"; shot 02k4_style_online_gallery 3.5; shot 02k5_style_online_gallery_b 0.8
key Escape; sleep 0.5; key Escape; sleep 0.8
# in-game upload test: press Upload, then run the gallery check and look for it
ccmd "/chaosstyle gallery upload"; shot 02k6_upload_sending 0.3; shot 02k7_upload_sent 4
key Escape; sleep 0.5; key Escape; sleep 0.8
# Music tab, theme gallery (listen) and an in-game theme upload
ccmd "/chaosstyle 4"; shot 02o_style_music_tab 1.5; key Escape; sleep 0.8
ccmd "/chaosstyle themes listen"; shot 02o2_theme_gallery_listen 5
key Escape; sleep 0.5; key Escape; sleep 0.8
ccmd "/chaosstyle trail"; shot 02q_trail_editor 1.5; key Escape; sleep 0.5; key Escape; sleep 0.8
ccmd "/chaosstyle colour"; shot 02q2_colour_picker 1.2; key Escape; sleep 0.5; key Escape; sleep 0.8
ccmd "/chaosstyle presets save"; shot 02p_presets_mine 1.5; key Escape; sleep 0.5; key Escape; sleep 0.8
ccmd "/chaosstyle presets upload"; shot 02p2_preset_upload_sent 4; key Escape; sleep 0.5; key Escape; sleep 0.8
ccmd "/chaosstyle themes upload"; shot 02o3_theme_upload_sending 0.4; shot 02o4_theme_upload_sent 6
key Escape; sleep 0.5; key Escape; sleep 0.8
if [ -n "$GH_TOKEN" ]; then
  gh workflow run animation-relay.yml -R "$GITHUB_REPOSITORY" --ref main && echo "relay started"
  sleep 15
  for i in $(seq 1 30); do
    st=$(gh api "repos/$GITHUB_REPOSITORY/actions/workflows/animation-relay.yml/runs?per_page=1" --jq '.workflow_runs[0].status')
    [ "$st" = completed ] && break; sleep 5
  done
  echo "relay: $st"; sleep 8
  curl -s "https://raw.githubusercontent.com/$GITHUB_REPOSITORY/animations/index.json?x=$RANDOM" | grep -o '"author": *"Tester"' && echo "UPLOAD LANDED"
  curl -s "https://raw.githubusercontent.com/$GITHUB_REPOSITORY/animations/themes.json?x=$RANDOM" | grep -o '"author": *"Tester"' && echo "THEME UPLOAD LANDED"
fi
ccmd "/chaosstyle gallery"; shot 02k8_gallery_after_upload 4
key Escape; sleep 0.5; key Escape; sleep 0.8
ccmd "/chaosstyle themes"; shot 02o5_theme_gallery_after_upload 4
key Escape; sleep 0.5; key Escape; sleep 0.8
ccmd "/chaosstyle presets online"; shot 02p3_presets_online 4
key Escape; sleep 0.5; key Escape; sleep 0.8
[ -n "$GH_TOKEN" ] && bash tools/ci/clean_test_uploads.sh || true
ccmd "/chaosstyle 2"; shot 02l_style_super_forms_tab 1.5; key Escape; sleep 0.8
ccmd "/chaosstyle 3"; shot 02m_style_abilities_tab 1.5; key Escape; sleep 0.8
key j; shot 02n_chaos_menu 1.5; key Escape; sleep 0.8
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
say "chaossuper revert Tester"; sleep 3
say "chaossuper true Tester"; shot 11b_true_swirl 1.5; shot 11b2_true_swirl 2; shot 11b3_true_swirl 1.9; sleep 3.6; shot 11c_true_super 0.5; shot 11d_true_super_b 0.4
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
# ---------------------------------------------------------------- Sonic world: warp rings, monitors, snowboard, speedy run, fakes
say "clear Tester"; say "effect clear Tester"; say "gamemode survival Tester"; say "gamerule sendCommandFeedback false"
say "effect give Tester resistance infinite 255 true"
say "fill -8 99 -14 8 99 -1 chaossuper:checkered_soil"; say "fill -8 100 -14 8 106 -1 air"
# the far ring's surroundings: something easy to recognise through the portal
say "forceload add 30 -10 50 10"
say "fill 33 99 -6 47 99 8 minecraft:gold_block"; say "fill 33 100 -6 47 108 8 air"
say "fill 36 100 3 37 103 3 minecraft:red_wool"; say "fill 43 100 3 44 103 3 minecraft:blue_wool"; say "fill 38 100 5 42 101 5 minecraft:emerald_block"
say "setblock 40 100 2 minecraft:diamond_block"; say "setblock 39 100 1 minecraft:oak_log"; say "setblock 41 100 1 minecraft:oak_log"
say "setblock 0 100 -6 chaossuper:warp_ring[facing=north]{TargetWorld:\"minecraft:overworld\",TargetPos:10995116277860L}"
say "setblock 40 100 0 chaossuper:warp_ring[facing=north]{TargetWorld:\"minecraft:overworld\",TargetPos:274877882468L}"
say "tp Tester 0.5 100 -12.5 0 2"; shot 16_warp_ring_projection 6
say "tp Tester 2.8 100.5 -9.5 30 8"; shot 16b_warp_ring_angle 3
say "tp Tester 6.5 101 -5.5 90 5"; shot 16c_warp_ring_side 2
# walk through it
say "tp Tester 0.5 100 -8.5 0 0"; sleep 1
say "setblock 6 95 -12 repeating_command_block{auto:1b,Command:\"execute as Tester at @s run tp @s ~ ~ ~0.35\"}"; sleep 2.5
say "setblock 6 95 -12 air"; shot 17_after_warp 1
# monitors, star post and floating rings
say "setblock -5 100 -10 chaossuper:speed_monitor"; say "setblock -4 100 -10 chaossuper:shield_monitor"
say "setblock -3 100 -10 chaossuper:invincibility_monitor"; say "setblock -2 100 -10 chaossuper:life_monitor"
say "setblock 3 100 -10 chaossuper:star_post"; say "setblock 4 100 -10 chaossuper:star_post[active=true]"
for z in -12 -11 -10 -9; do say "setblock 6 101 $z chaossuper:ring_pickup"; done
say "tp Tester 0.5 101.5 -13.5 0 25"; shot 18_monitors_starpost_rings 4
# ring loss: rings scatter when hit
say "give Tester chaossuper:ring 30"; say "tp Tester 0.5 100 -12.5 0 30"; sleep 1
key F5; sleep 0.3; key F5
say "damage Tester 4 minecraft:mob_attack"; shot 19_ring_loss 0.6
say "clear Tester chaossuper:ring"
# Speedy's own run (and spin jump), seen from the front
say "chaossuper personality set Tester speedy"; say "effect give Tester speed 60 4 true"
say "fill -110 99 -16 -9 99 -12 chaossuper:checkered_soil"; say "fill -110 100 -16 -9 104 -12 air"
say "tp Tester -10.5 100 -13.5 90 5"; sleep 1.5
xdotool search --name "Minecraft" windowactivate --sync 2>/dev/null
xdotool keydown ctrl keydown w; sleep 0.8; shot 20_speedy_run 0.4
xdotool keydown space; shot 21_speedy_spin_jump 0.35; xdotool keyup space; sleep 0.4
xdotool keyup w keyup ctrl; sleep 0.5
# 1.9.17: momentum: build up speed, let go, and skid to a stop (positions logged to measure the slide)
xdotool keydown ctrl keydown w; sleep 1.6; xdotool keyup w keyup ctrl; say "data get entity Tester Pos"
shot 21b_skid 0.25; sleep 1.5; say "data get entity Tester Pos"; shot 21c_skid_stopped 0.2
# 1.9.18: an ordinary player's sprint has momentum too: a short skid, with the skid pose
say "chaossuper personality clear Tester"; say "tp Tester -10.5 100 -13.5 90 5"; sleep 1.5
xdotool keydown ctrl keydown w; sleep 1.5; xdotool keyup w keyup ctrl; say "data get entity Tester Pos"
shot 21f_normal_skid_pose 0.15; sleep 1.2; say "data get entity Tester Pos"
say "chaossuper personality set Tester speedy"
# the same in Super, from full speed
say "item replace entity Tester inventory.0 with chaossuper:ring 99"; say "tp Tester -10.5 100 -13.5 90 5"; say "chaossuper super Tester"; sleep 5
xdotool keydown ctrl keydown w; sleep 2.2; xdotool keyup w keyup ctrl; say "data get entity Tester Pos"
shot 21d_super_skid 0.3; sleep 2; say "data get entity Tester Pos"; shot 21e_super_skid_stopped 0.2
say "chaossuper revert Tester"; sleep 3; say "clear Tester chaossuper:ring"
say "effect clear Tester"; say "tp Tester 0.5 100 -12.5 0 10"; sleep 1
# a snowy slope and the snowboard
say "fill -8 99 20 8 99 90 minecraft:snow_block"; say "fill -8 100 20 8 115 90 air"
say "effect give Tester minecraft:resistance 30 255 true"
for i in $(seq 0 12); do say "fill -3 $((112 - i)) $((22 + i)) 3 $((112 - i)) $((22 + i)) minecraft:snow_block"; done
say "tp Tester 0.5 113 22.5 0 20"; sleep 0.5
say "item replace entity Tester weapon.mainhand with chaossuper:snowboard"; sleep 0.5
key F5; sleep 0.3; key F5; shot 22_snowboard 1.5
xdotool search --name "Minecraft" windowactivate --sync 2>/dev/null; xdotool keydown w; shot 22b_snowboard_downhill 1.6
xdotool keydown space; shot 22c_snowboard_grab 0.25; xdotool keyup space; shot 22d_snowboard_spin 0.2; xdotool keyup w
# step off before the board carries Tester off the edge of the test platform
say "item replace entity Tester weapon.mainhand with air"; say "tp Tester 0.5 100 -12.5 0 10"; key F5; sleep 0.5
# Fake Chaos Emerald: six real ones and one fake, then try to transform
say "clear Tester"; say "chaossuper personality clear Tester"
for c in red blue yellow cyan purple white; do say "give Tester chaossuper:${c}_chaos_emerald"; done
say "give Tester chaossuper:fake_green_chaos_emerald"; say "give Tester chaossuper:ring 99"
say "tp Tester 0.5 100 -12.5 0 10"; sleep 1.5
key h; shot 23_fake_emerald 0.6
# a custom form skin (pre-seeded for Neo), seen from the front
say "clear Tester"; say "give Tester chaossuper:ring 99"; say "gamemode creative Tester"
say "tp Tester 0.5 101 -12.5 0 10"; sleep 1
say "chaossuper neo Tester"; shot 27_form_skin_neo 4.5
say "chaossuper revert Tester"; shot 27b_normal_skin_again 3
say "gamemode survival Tester"
# a Motobug, the Emerald Radar and a Spin Dash
say "summon chaossuper:motobug 2.5 100 -11.5 {NoAI:1b,Rotation:[150f,0f]}"; shot 28_motobug 2
say "kill @e[type=chaossuper:motobug]"; shot 28b_motobug_freed 1
say "give Tester chaossuper:emerald_radar"; say "item replace entity Tester weapon.mainhand with chaossuper:emerald_radar"
say "summon item 0.5 100.5 25.5 {Item:{id:\"chaossuper:green_chaos_emerald\",count:1},PickupDelay:32767}"; sleep 1
key F5; sleep 0.3
say "tp Tester 0.5 100 -12.5 0 10"; shot 29_emerald_radar_far 2
say "tp Tester 4.5 100 25.5 90 20"; shot 29b_emerald_radar_near 2
key F5; sleep 0.3; key F5; sleep 0.3
say "chaossuper personality set Tester speedy"; say "tp Tester -10.5 100 -13.5 90 5"; sleep 1.5
xdotool search --name "Minecraft" windowactivate --sync 2>/dev/null
xdotool keydown shift; sleep 0.3
for i in 1 2 3 4; do xdotool key space; sleep 0.15; done
shot 30_spin_dash_charge 0.1
xdotool keyup shift; shot 30b_spin_dash 0.35
sleep 2
say "chaossuper personality clear Tester"
key F5; sleep 0.3
# the structures
say "forceload add 0 40 190 111"; sleep 8; say "kill @e[type=chaossuper:motobug]"
say "place structure chaossuper:emerald_shrine 20 100 50"; say "place structure chaossuper:green_hill_outpost 50 100 50"
say "place structure chaossuper:snowy_lodge 85 100 50"
say "place structure chaossuper:emerald_altar 125 100 50"; say "place structure chaossuper:emerald_tower 160 100 50"
say "place structure chaossuper:master_emerald_altar 125 100 85"; sleep 4
say "forceload add 0 112 190 175"; sleep 6
say "place template chaossuper:sky_sanctuary_cyan 30 200 120"; say "place template chaossuper:eggman_base 100 -61 120"
say "place template chaossuper:giant_ring 140 -61 120"; sleep 4
for s in emerald_shrine green_hill_outpost snowy_lodge; do say "locate structure chaossuper:$s"; done
say "kill @e[type=chaossuper:motobug]"; say "gamemode spectator Tester"; key F5; sleep 0.5
# (the test world is superflat: structures sit on its surface at y -60)
say "tp Tester 25.5 -50 43.5 0 45"; shot 24_emerald_shrine 7
say "tp Tester 57.5 -50 42.5 0 45"; shot 25_green_hill_outpost 5
say "tp Tester 88.5 -53 44.5 10 30"; shot 26_snowy_lodge 5
say "tp Tester 132.5 -48 45.5 0 50"; shot 26b_emerald_altar 5
say "tp Tester 164.5 -48 41.5 0 30"; shot 26c_emerald_tower 5
say "tp Tester 135.5 -42 74.5 0 35"; shot 26d_master_emerald_altar 5
say "kill @e[type=chaossuper:motobug]"
say "tp Tester 52.5 240 82 0 22"; shot 26e_sky_sanctuary 8
say "tp Tester 52.5 219 131 0 12"; shot 26f_sky_sanctuary_altar 4
say "tp Tester 108.5 -50 146 180 30"; shot 26g_eggman_base 5
say "tp Tester 148.5 -54 140 180 8"; shot 26h_giant_ring 4
say "kill @e[type=chaossuper:motobug]"
# ---------------------------------------------------------------- effects: water blast, sonic boom, speed lines, landing impact
say "gamemode creative Tester"; say "kill @e[type=chaossuper:motobug]"
say "fill 0 97 45 60 97 75 minecraft:stone"; say "fill 0 98 45 60 98 75 minecraft:water"; say "fill 0 99 45 60 104 75 air"
say "tp Tester 2 99.4 60 -90 20"; sleep 2
key F5; sleep 0.4
say "setblock 6 95 -6 repeating_command_block{auto:1b,Command:\"execute as Tester at @s run tp @s ~1.0 99.4 ~\"}"
shot 31_water_blast 1.2; shot 31b_water_blast 0.5
say "setblock 6 95 -6 air"; sleep 0.5
say "tp Tester 2 100.6 60 -90 20"; sleep 1
say "setblock 6 95 -6 repeating_command_block{auto:1b,Command:\"execute as Tester at @s run tp @s ~2.4 100.6 ~\"}"
shot 32_sonic_boom 0.15; shot 32b_sonic_boom 0.25
say "setblock 6 95 -6 air"; key F5; sleep 0.4
say "tp Tester 2 100.6 60 -90 0"; sleep 1
# (now in first person)
say "setblock 6 95 -6 repeating_command_block{auto:1b,Command:\"execute as Tester at @s run tp @s ~1.6 100.6 ~\"}"
shot 33_speed_lines 1
say "setblock 6 95 -6 air"; key F5; sleep 0.4
say "gamemode survival Tester"; say "effect give Tester resistance 20 4 true"
say "tp Tester 0.5 100 -12.5 0 40"; sleep 1.5
say "tp Tester 0.5 128 -12.5 0 40"
shot 34_landing_a 2.3; shot 34b_landing_b 0.25; shot 34c_landing_c 0.25; shot 34d_landing_d 0.25
key F5; sleep 0.3; key F5; sleep 0.3
# particle check: our streak and ring particles straight in front of the camera
say "tp Tester 0.5 100 -12.5 0 0"; sleep 1
say "setblock 6 95 -6 repeating_command_block{auto:1b,Command:\"particle chaossuper:shockwave 0.5 101.6 -8.5 0 0 -2.5 1 0 force\"}"
say "setblock 7 95 -6 repeating_command_block{auto:1b,Command:\"particle chaossuper:wind -0.5 101.2 -9.5 0.8 0.2 0 1 0 force\"}"
say "setblock 8 95 -6 repeating_command_block{auto:1b,Command:\"particle chaossuper:spray 1.5 101.6 -9.5 0 0.4 0 1 0 force\"}"
shot 35_particle_check 1.5
say "fill 6 95 -6 8 95 -6 air"
# Sonic gear: Chaos Shard armor and the Piko Piko Hammer, then the new items in the inventory
say "kill @e[type=chaossuper:motobug]"; say "clear Tester"; say "gamemode survival Tester"; say "effect give Tester resistance 30 4 true"
for pc in head:helmet chest:chestplate legs:leggings feet:boots; do say "item replace entity Tester armor.${pc%%:*} with chaossuper:chaos_shard_${pc##*:}"; done
say "item replace entity Tester weapon.mainhand with chaossuper:piko_piko_hammer"
say "tp Tester 0.5 100 -12.5 0 10"; sleep 1
key F5; sleep 0.3; key F5; sleep 0.5
shot 36_chaos_armor_hammer 1
xdotool search --name "Minecraft" windowactivate --sync 2>/dev/null; xdotool mousedown 3; sleep 1.4; xdotool mouseup 3
shot 36b_hammer_slam 0.15
key F5; sleep 0.4
for it in shovel_claws air_shoes inhibitor_ring dummy_ring_bomb emerald_pouch zone_compass chaossuper_guide chaos_shard_sword chaos_shard_pickaxe chaos_shard_axe chaos_shard_shovel chaos_shard_hoe; do say "give Tester chaossuper:$it"; done
sleep 1; key e; shot 37_gear_inventory 1.2; key Escape; sleep 0.5
# Master Emerald: stand on one to go Super for a while
say "gamemode survival Tester"; say "clear Tester"; say "chaossuper revert Tester"
say "setblock 0 100 -9 chaossuper:master_emerald"; say "tp Tester 0.5 101.2 -8.5 180 10"; sleep 1
key F5; sleep 0.3; key F5; sleep 0.3
shot 39_master_emerald_stand 4
key F5; sleep 0.3
say "setblock 0 100 -9 air"; say "chaossuper status"
# ---------------------------------------------------------------- the movies: Ring Bag portal, Sonic's Quill, Eggman drones
say "gamemode creative Tester"; say "clear Tester"; say "kill @e[type=chaossuper:motobug]"
say "fill -6 99 -40 6 99 -17 minecraft:smooth_stone"; say "fill -6 100 -40 6 106 -17 air"
say "tp Tester 0.5 100 -18.5 180 0"; sleep 1
say "item replace entity Tester weapon.mainhand with chaossuper:ring_bag"; say "give Tester chaossuper:ring 10"; sleep 1
xdotool search --name "Minecraft" windowactivate --sync 2>/dev/null; xdotool keydown shift; sleep 0.3; xdotool click 3; sleep 0.3; xdotool keyup shift
shot 41_ring_bag_set 0.5
say "tp Tester 0.5 100 -38.5 0 -5"; sleep 1.2
xdotool search --name "Minecraft" windowactivate --sync 2>/dev/null; xdotool click 3
shot 41b_ring_portal_open 1.6
xdotool keydown w; sleep 3.5; xdotool keyup w
shot 41c_through_the_portal 0.5
# a portal to somewhere far away, whose chunks have long unloaded (this used to crash)
say "tp Tester 30000 100 30000"; sleep 2
xdotool search --name "Minecraft" windowactivate --sync 2>/dev/null; xdotool keydown shift; sleep 0.3; xdotool click 3; sleep 0.3; xdotool keyup shift
say "tp Tester 0.5 100 -38.5 0 -5"; sleep 20
xdotool search --name "Minecraft" windowactivate --sync 2>/dev/null; xdotool click 3; sleep 1.6
xdotool keydown w; sleep 3.5; xdotool keyup w
shot 41d_far_portal 3
# across dimensions, while Super (this took the server down)
say "chaossuper super Tester"; sleep 5
say "execute in minecraft:the_nether run tp Tester 0.5 120 0.5"; sleep 4
xdotool search --name "Minecraft" windowactivate --sync 2>/dev/null; xdotool keydown shift; sleep 0.3; xdotool click 3; sleep 0.3; xdotool keyup shift
say "execute in minecraft:overworld run tp Tester 0.5 100 -38.5 0 -5"; sleep 4
say "summon minecraft:pig 0.5 100 -30.5"
xdotool search --name "Minecraft" windowactivate --sync 2>/dev/null; xdotool click 3; sleep 1.6
xdotool keydown w; sleep 3.5; xdotool keyup w
shot 41e_nether_via_ring 4
say "chaossuper revert Tester"; sleep 2
say "execute in minecraft:overworld run tp Tester 0.5 100 -28.5 0 25"; sleep 3; shot 41f_back_home 1
say "tp Tester 0.5 100 -28.5 0 25"; sleep 1
# Sonic's Quill: blue lightning on a crowd
say "gamemode survival Tester"; say "effect give Tester resistance 60 4 true"; say "time set night"
say "tp Tester 0.5 100 -28.5 0 25"; sleep 1
for xz in "4 -26" "-3 -24" "0 -22" "3 -31"; do say "summon zombie ${xz% *} 100 ${xz#* } {NoAI:1b}"; done
say "summon chaossuper:motobug -4 100 -30 {NoAI:1b}"
say "item replace entity Tester weapon.mainhand with chaossuper:sonic_quill"; sleep 1.5
key F5; sleep 0.3; key F5; sleep 0.5
xdotool search --name "Minecraft" windowactivate --sync 2>/dev/null; xdotool click 3
shot 42_quill_lightning 0.15; shot 42b_quill_after 0.5
say "kill @e[type=zombie]"; say "time set day"; key F5; sleep 0.3
# Eggman drones: they circle you and fire after a charge-up
say "item replace entity Tester weapon.mainhand with air"; say "tp Tester 0.5 100 -28.5 0 -10"
say "summon chaossuper:eggman_drone 2 104 -22"; say "summon chaossuper:eggman_drone -3 103 -24"; sleep 2
shot 43_drones 0.5; shot 43b_drones_laser 1.2; shot 43c_drones_laser 1.0
key F5; sleep 0.3; key F5; shot 43d_drones_front 1.5; key F5; sleep 0.3
say "kill @e[type=chaossuper:eggman_drone]"
# Comet robots: the workshop screen, a few custom builds side by side, orders, and the Chrome Comet boss
say "gamemode creative Tester"; say "clear Tester"; say "kill @e[type=!player]"
say "setblock 0 100 -24 chaossuper:robot_workshop"; say "tp Tester 0.5 100 -26 0 18"; sleep 1.5
xdotool search --name "Minecraft" windowactivate --sync 2>/dev/null; xdotool click 3; sleep 1.5
shot 48_workshop_screen 0.5
key Escape; sleep 0.5
say "setblock 0 100 -24 air"
BOT='chaossuper:comet_bot'
say "summon $BOT -3 100 -22 {NoAI:1b,Rotation:[180f,0f],Design:{Parts:[I;0,0,0,0,0],Colors:[I;15234090,3817290,15234090,3817290,3817290,15909424,11054260,4187903]}}"
say "summon $BOT -1 100 -22 {NoAI:1b,Rotation:[180f,0f],Design:{Parts:[I;1,1,1,1,1],Colors:[I;13226710,2303275,13226710,2303275,2303275,14688288,9277083,16722474]}}"
say "summon $BOT 1 100 -22 {NoAI:1b,Rotation:[180f,0f],Design:{Parts:[I;2,2,2,2,2],Colors:[I;3042278,15790320,3042278,15790320,3042278,15909424,11054260,3530570]}}"
say "summon $BOT 3 100 -22 {NoAI:1b,Rotation:[180f,0f],Design:{Parts:[I;3,0,0,3,3],Colors:[I;9060305,1118484,9060305,1118484,9060305,16740277,11054260,16740277]}}"
say "summon $BOT 5 100 -22 {NoAI:1b,Rotation:[180f,0f],Design:{Parts:[I;0,0,0,0,0],Colors:[I;15234090,3817290,15234090,3817290,3817290,15909424,11054260,4187903],Skin:\"Tester\",UseSkin:1b}}"
say "tp Tester 1 101 -27 0 8"; sleep 2; shot 48b_bot_lineup 0.5
say "tp Tester 5 101 -18 160 15"; shot 48c_bot_lineup_back 1.5
say "kill @e[type=chaossuper:comet_bot]"
# a working bot: deploy from a core, give orders
say "gamemode survival Tester"; say "effect give Tester resistance 120 4 true"
say "gamerule doMobSpawning false"; say "kill @e[type=chaossuper:motobug]"; say "effect give Tester resistance 200 4 true"
say "tp Tester 0.5 100 -28.5 0 50"; sleep 1
say "give Tester chaossuper:bot_core[custom_data={Design:{Parts:[I;1,2,1,1,1],Colors:[I;15234090,3817290,15234090,3817290,3817290,15909424,11054260,4187903]}}]"
say "item replace entity Tester hotbar.1 with chaossuper:bot_remote"; sleep 1; key 1; sleep 0.3
xdotool search --name "Minecraft" windowactivate --sync 2>/dev/null; xdotool click 3; sleep 1.5
key 2; sleep 0.3; say "tp Tester 0.5 100 -28.5 0 10"; shot 48c2_bot_deployed 1
for xz in "4 -20" "-3 -19"; do say "summon husk ${xz% *} 100 ${xz#* }"; done
xdotool search --name "Minecraft" windowactivate --sync 2>/dev/null; xdotool click 3; sleep 0.3; xdotool click 3; sleep 0.3
say "tp Tester 0.5 100 -28.5 0 10"; sleep 1
shot 48d_bot_fights 1.5; shot 48e_bot_fights 1.5
key F5; sleep 0.3; key F5; shot 48f_bot_front 1.5; key F5; sleep 0.3
say "kill @e[type=husk]"; say "gamerule doMobSpawning false"
xdotool click 3; sleep 0.5; xdotool click 3; sleep 0.5; shot 48g_bot_stay 1
say "kill @e[type=chaossuper:comet_bot]"; sleep 0.5
# the Chrome Comet boss
say "summon chaossuper:chrome_comet 0.5 100 -24 {NoAI:1b,Rotation:[180f,0f]}"; say "tp Tester 0.5 101 -28.5 0 5"; sleep 2
shot 48h_chrome_comet 0.5
say "kill @e[type=chaossuper:chrome_comet]"; say "summon chaossuper:chrome_comet 0.5 103 -20"; sleep 3
shot 48i_comet_fight 1; shot 48j_comet_fight 1.5
key F5; sleep 0.3; key F5; shot 48k_comet_front 2; key F5; sleep 0.3
say "kill @e[type=chaossuper:chrome_comet]"; say "gamemode creative Tester"; say "clear Tester"
# 1.9.8: an imported custom part (a test top hat from the server's robot_parts folder) on a bot
say "tp Tester 0.5 101 -27 0 8"
say "summon chaossuper:comet_bot 0.5 100 -23 {NoAI:1b,Rotation:[180f,0f],Design:{Parts:[I;0,1,0,0,0],Custom:[\"head/test_top_hat\",\"\",\"\",\"\",\"\"]}}"
sleep 3; shot 49_custom_part 1
say "tp Tester 3.5 101.5 -21 120 15"; shot 49b_custom_part_side 1.5
say "kill @e[type=chaossuper:comet_bot]"
# elemental shields and the bumper
say "gamemode survival Tester"; say "effect give Tester resistance 200 4 true"; say "tp Tester 0.5 100 -30.5 0 0"
say "setblock 0 100 -24 chaossuper:flame_shield_monitor"; say "setblock 2 100 -24 chaossuper:bubble_shield_monitor"
say "setblock -2 100 -24 chaossuper:lightning_shield_monitor"; say "setblock 4 100 -24 chaossuper:bumper"; sleep 1
shot 50_shield_monitors 0.5
say "setblock 0 100 -24 air"; say "setblock 2 100 -24 air"; say "setblock -2 100 -24 air"
say "effect give Tester chaossuper:lightning_shield 120 0"; sleep 0.5
key F5; sleep 0.3; key F5; sleep 0.5
xdotool search --name "Minecraft" windowactivate --sync 2>/dev/null; xdotool key space; sleep 0.35; xdotool key space; shot 50b_lightning_jump 0.3; sleep 1.5
say "effect clear Tester chaossuper:lightning_shield"; say "effect give Tester chaossuper:flame_shield 120 0"; sleep 0.5
xdotool key space; sleep 0.35; xdotool key space; shot 50c_flame_dash 0.2; sleep 1.5
say "effect clear Tester chaossuper:flame_shield"; key F5; sleep 0.3
say "setblock 4 100 -24 air"
# personality moves: Clever flight, Tough glide, Acrobatic flip, and running on water
say "gamemode creative Tester"; say "chaossuper personality set Tester clever"; say "tp Tester 0.5 100 -30.5 0 0"; sleep 1
key F5; sleep 0.3; key F5; sleep 0.3
xdotool search --name "Minecraft" windowactivate --sync 2>/dev/null; xdotool key space; sleep 0.3; xdotool keydown space; sleep 0.9; shot 51_clever_flight 0.3; xdotool keyup space; sleep 2
say "chaossuper personality set Tester tough"; say "tp Tester 0.5 108 -30.5 0 0"; sleep 1.5
xdotool keydown w; sleep 0.4; xdotool keydown space; sleep 0.8; shot 51b_tough_glide 0.3; xdotool keyup space; xdotool keyup w; sleep 2
say "chaossuper personality set Tester acrobatic"; say "tp Tester 0.5 100 -30.5 0 0"; sleep 1
xdotool key space; sleep 0.3; xdotool key space; shot 51c_acrobatic_flip 0.25; shot 51d_acrobatic_flip 0.2; sleep 1.5
say "fill -6 99 -45 6 99 -20 minecraft:water"; say "chaossuper personality set Tester speedy"; say "effect give Tester speed 30 6 true"
say "tp Tester 0.5 100.2 -46.5 0 10"; sleep 1
xdotool keydown ctrl; xdotool keydown w; sleep 1.2; shot 51e_water_run 0.4; shot 51f_water_run 0.3; xdotool keyup w; xdotool keyup ctrl; sleep 1
key F5; sleep 0.3
say "fill -6 99 -45 6 99 -20 minecraft:smooth_stone"; say "chaossuper personality clear Tester"; say "effect clear Tester"; say "clear Tester"
# 1.9.10: an army of named bots following in formation
say "gamemode creative Tester"; say "kill @e[type=chaossuper:comet_bot]"; say "tp Tester 0.5 100 -30.5 0 55"; sleep 1
for n in Alpha Bravo Charlie Delta Echo; do
  say "give Tester chaossuper:bot_core[custom_name='\"$n\"',custom_data={Design:{Parts:[I;1,0,1,0,0],Name:\"$n\"}}]"
done
say "item replace entity Tester hotbar.8 with chaossuper:bot_remote"; sleep 1
xdotool search --name "Minecraft" windowactivate --sync 2>/dev/null
for k in 1 2 3 4 5; do key $k; sleep 0.2; xdotool click 3; sleep 0.4; done
key 9; sleep 0.3; say "tp Tester 0.5 100 -30.5 0 10"; sleep 1
xdotool keydown w; sleep 2.5; xdotool keyup w; sleep 2.5
key F5; sleep 0.3; key F5; shot 52_bot_army 1.5
key F5; sleep 0.3; say "tp Tester 0.5 112 -20 0 70"; shot 52b_bot_army_top 2
# 1.9.11/1.9.12: upload into a robot at a Data Core (mismatched arms and legs), break its legs, eject into a
# projection, hop back in, pilot, die and wake at the core as a projection, stray out of range, then revert by command
say "kill @e[type=chaossuper:comet_bot]"; say "clear Tester"; say "gamemode survival Tester"; say "gamerule doImmediateRespawn true"
say "chaossuper config robots.dataCoreRange 16"; say "chaossuper config robots.projectionMinutes 1"
say "setblock 0 100 -33 chaossuper:data_core"
say "effect give Tester resistance 120 4 true"; say "tp Tester 0.5 100 -30.5 180 40"; sleep 1
say "give Tester chaossuper:bot_core[custom_data={Design:{Parts:[I;1,2,1,1,0,1,2],Name:\"Mecha Me\",Custom:[\"head/test_top_hat\",\"\",\"\",\"\",\"\",\"\",\"\"]}}]"; sleep 1
key 1; sleep 0.3
xdotool search --name "Minecraft" windowactivate --sync 2>/dev/null; xdotool click 3; sleep 1.5
shot 53_data_core_upload 0.5
say "tp Tester 0.5 100 -30.5 0 8"
key F5; sleep 0.3; key F5; shot 53a_machine_body 1.5
# 1.9.13: player animations, the Super aura and the snowboard on a robot body
say "item replace entity Tester inventory.0 with chaossuper:ring 99"; say "chaossuper super Tester"; sleep 7; shot 53s_robot_super 0.5
say "chaossuper revert Tester"; sleep 3
say "tp Tester 0.5 113 22.5 0 20"; sleep 0.5; say "item replace entity Tester weapon.mainhand with chaossuper:snowboard"; sleep 0.5
xdotool search --name "Minecraft" windowactivate --sync 2>/dev/null; xdotool keydown w; shot 53t_robot_snowboard 1.2; xdotool keyup w; sleep 0.5
say "item replace entity Tester weapon.mainhand with air"; say "tp Tester 0.5 100 -30.5 0 8"; sleep 1
say "damage Tester 8 minecraft:fall"; sleep 1.2; say "damage Tester 8 minecraft:fall"; sleep 1.2; say "damage Tester 8 minecraft:fall"; sleep 1
shot 53b_machine_broken_legs 1
key F5; sleep 0.3; shot 53c_machine_parts_hud 0.5
xdotool search --name "Minecraft" windowactivate --sync 2>/dev/null; xdotool keydown shift; sleep 0.3; xdotool key g; sleep 0.3; xdotool keyup shift; sleep 1
say "tp Tester 0.5 100 -26.5 180 8"; shot 54_ejected_projection 1.5
key F5; shot 54a_projection_hologram 1.2
key F5; sleep 0.3; key F5; sleep 0.3
key g; sleep 1; key F5; sleep 0.3; key F5; shot 54b_hopped_back 1.2
key F5; sleep 0.3
xdotool search --name "Minecraft" windowactivate --sync 2>/dev/null; xdotool keydown shift; sleep 0.3; xdotool key g; sleep 0.3; xdotool keyup shift; sleep 1
say "item replace entity Tester hotbar.8 with chaossuper:bot_remote"; say "tp Tester 0.5 100 -26.5 180 8"; sleep 1; key 9; sleep 0.3
xdotool search --name "Minecraft" windowactivate --sync 2>/dev/null; xdotool keydown shift; sleep 0.3; xdotool click 3; sleep 0.3; xdotool keyup shift; sleep 1
xdotool keydown w; sleep 1.5; xdotool keyup w; shot 55_piloting 0.5
key g; shot 55b_disconnected 1.2
# 1.9.16: hijack someone else's bot (as a projection), then an EMP burst
say "summon chaossuper:comet_bot 0.5 100 -23.5 {Owner:[I;1,2,3,4],PersistenceRequired:1b,CustomName:'\"Stranger\"'}"
say "tp Tester 0.5 100 -19.5 180 12"; sleep 1.5
key g; shot 57_hack_qte 0.8
hs=$(grep -o "hack sequence: [0-9]*" client.log | tail -1 | awk '{print $3}'); echo "hack sequence $hs"
for c in $(echo "$hs" | grep -o .); do case $c in 0) k=w;; 1) k=a;; 2) k=s;; *) k=d;; esac; key $k; sleep 0.3; done
shot 57b_hack_granted 0.4
say "summon chaossuper:emp_grenade 0.5 102 -24.5 {Motion:[0.0,-0.6,0.0]}"; shot 57c_emp 0.6; shot 57d_emp_stunned 1.5
# back into the bot, then the body is destroyed: wake at the Data Core as a projection
say "tp Tester 0.5 100 -26.5 180 8"; sleep 1; key g; sleep 1
say "tp Tester 0.5 100 -20.5 0 10"; sleep 1; say "kill Tester"; sleep 3
shot 56_respawn_at_data_core 1
say "tp Tester 0.5 100 -11.5 0 10"; shot 56b_projection_out_of_range 3
sleep 62; shot 56c_torn_back 1
say "chaossuper human Tester"; shot 56d_human_again 2
say "chaossuper config robots.dataCoreRange 96"; say "chaossuper config robots.projectionMinutes 49"
say "setblock 0 100 -33 air"; say "kill @e[type=chaossuper:comet_bot]"; say "kill @e[type=item]"; say "gamemode creative Tester"
# 1.9.28: the Future loads (aged land, ruins) and the Past has no structures
say "execute in chaossuper:future run tp Tester 0.5 120 0.5 0 30"; sleep 8; shot 58_future 1
say "execute in chaossuper:past run tp Tester 0.5 120 0.5 0 30"; sleep 6; shot 58b_past 1
say "execute in minecraft:overworld run tp Tester 0.5 100 -12.5 0 10"; sleep 3
say "kill @e[type=chaossuper:comet_bot]"; say "clear Tester"
for it in ring_bag sonic_quill donut eggman_drone_spawn_egg eggman_remote chrome_comet_spawn_egg bot_core bot_remote robot_workshop; do say "give Tester chaossuper:$it"; done
sleep 1; key e; shot 44_movie_items 1.2; key Escape; sleep 0.5
# Ring Bag storage: a million rings in one slot (and loose rings get swept in)
say "gamemode survival Tester"; say "effect give Tester resistance 60 4 true"; say "clear Tester"
say "chaossuper rings Tester 1000000"; say "give Tester chaossuper:ring 64"; sleep 2
key e; shot 45_ring_bag_storage 1.5; key Escape; sleep 0.5
# emerald power: spent emeralds show it on their item bars and the HUD
say "clear Tester"; say "chaossuper emeralds Tester chaos"; sleep 1; say "chaossuper charge Tester 35"; sleep 1.5
key e; shot 46_emerald_charge 1.2; key Escape; sleep 0.5
# the Emerald Pouch's screen: sweep the gems in (sneak-use), then open it
say "chaossuper emeralds Tester sol"; say "give Tester chaossuper:dark_purple_chaos_emerald"; say "give Tester chaossuper:dark_green_chaos_emerald"
say "give Tester chaossuper:chaos_fractured_emerald"; sleep 1
say "item replace entity Tester hotbar.8 with chaossuper:emerald_pouch"; key 9; sleep 0.5
xdotool search --name "Minecraft" windowactivate --sync 2>/dev/null; xdotool keydown shift; sleep 0.3; xdotool click 3; sleep 0.3; xdotool keyup shift; sleep 0.5
xdotool click 3; shot 46c_emerald_pouch 1.5; key Escape; sleep 0.5; key 1
say "chaossuper charge Tester 0"; sleep 1.5; shot 46b_burned_out 0.5
# Hyper with only the yellow emerald: its ability is Speed II and Haste II
say "clear Tester"; say "give Tester chaossuper:yellow_chaos_emerald"; say "chaossuper hyper Tester"; sleep 4
key e; shot 47_hyper_yellow 1.2; key Escape; sleep 0.3; say "chaossuper revert Tester"; sleep 2
# focus test (reported: the game stops responding after tabbing out). Super, moving fast, then lose focus.
say "gamemode creative Tester"; say "chaossuper super Tester"; sleep 4
say "tp Tester 0.5 103 -12.5 0 10"
say "setblock 6 95 -6 repeating_command_block{auto:1b,Command:\"execute as Tester at @s run tp @s ~ ~ ~0.05\"}"
sleep 1
WID=$(xdotool search --name "Minecraft" | head -1)
echo "focus test: window $WID"
xmessage -geometry 300x100+0+0 "another window" & XM=$!
sleep 1; xdotool search --name "another window" windowactivate 2>/dev/null; sleep 5
shot 40a_unfocused 0.1
xdotool windowminimize "$WID" 2>/dev/null; sleep 5
kill $XM 2>/dev/null
xdotool windowmap "$WID" 2>/dev/null; xdotool windowactivate --sync "$WID" 2>/dev/null; sleep 3
key Escape; sleep 1
shot 40b_refocused 0.5
say "setblock 6 95 -6 air"; say "chaossuper revert Tester"; shot 40c_still_alive 2
say "gamemode survival Tester"; say "gamerule sendCommandFeedback true"
echo done
