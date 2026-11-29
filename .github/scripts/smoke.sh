#!/usr/bin/env bash
# Plays the opening of the game with key presses and takes screenshots.
set -u
mkdir -p shots
adb install -r app/build/outputs/apk/release/app-release.apk
adb shell settings put secure immersive_mode_confirmations confirmed
adb logcat -c
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null; adb shell am start -n com.sparkbots/.MainActivity
sleep 8
n=0
shot() { n=$((n+1)); adb exec-out screencap -p > "shots/$(printf %02d $n)-$1.png"; }
key() { adb shell input keyevent "$1"; sleep "${2:-0.35}"; }
A() { for _ in $(seq 1 "${1:-1}"); do key KEYCODE_Z 0.5; done; }
DIR=down
go() { # go <dir> <tiles>
  local d=$1 t=$2 code
  case $d in up) code=KEYCODE_DPAD_UP;; down) code=KEYCODE_DPAD_DOWN;; left) code=KEYCODE_DPAD_LEFT;; right) code=KEYCODE_DPAD_RIGHT;; esac
  if [ "$d" != "$DIR" ]; then key $code 0.3; DIR=$d; fi
  for _ in $(seq 1 "$t"); do key $code 0.35; done
}
shot title
A 1; sleep 1; shot intro
A 6; shot name
A 1; sleep 1          # pick SAM
A 2; sleep 1; shot rival-name
A 1; sleep 1          # pick the rival's name
A 5; sleep 2; shot home
A 4; sleep 1          # Gran's lines
go left 2; go down 5; sleep 2; shot village
go down 1; go right 11; go up 2; sleep 2; shot lab
go up 3; A 14; shot prof
go right 2; go up 1; A 1; sleep 1; shot capsule
A 1; sleep 1; A 1; sleep 2; shot chosen
A 14; shot after-starter
for i in $(seq 1 6); do A 5; sleep 0.5; shot "rival-$i"; done
A 10; shot after-rival
go down 1; go left 2; go down 4; sleep 2; shot back-in-village
go down 1; go left 5; go up 6; sleep 2; shot meadow
go up 4; go right 3
for i in $(seq 1 12); do go left 1; go right 1; done
sleep 2; shot grass
A 3; sleep 1; shot battle
A 2; sleep 1; shot moves
A 10; sleep 1; shot battle-2
A 2; A 10; shot battle-3
key KEYCODE_M 1; shot menu
# A trainer battle straight away, with a made-up team (never saved)
adb shell am force-stop com.sparkbots
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null; adb shell am start -n com.sparkbots/.MainActivity --es smoke battle
sleep 4
for i in $(seq 1 8); do A 1; sleep 0.5; shot "tb-$i"; done
for i in $(seq 1 12); do A 2; sleep 0.8; shot "tb2-$i"; done
# The Workshop: gadgets and a V2 rebuild
adb shell am force-stop com.sparkbots
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null; adb shell am start -n com.sparkbots/.MainActivity --es smoke workshop
sleep 4
B() { key KEYCODE_X 0.6; }
D() { key KEYCODE_DPAD_DOWN 0.4; }
A 2; shot ws-menu
D; A 1; sleep 0.5; shot ws-team    # GADGETS
A 1; sleep 0.5; shot ws-slots      # IRONHULK
A 1; sleep 0.5; shot ws-buy        # empty slot -> shop
D; D; D; D; D; D; D; shot ws-buy-flamer
A 1; sleep 0.5; shot ws-confirm
A 1; sleep 0.5; shot ws-fitted
B; B; B; sleep 0.5
# V2 rebuild
adb shell am force-stop com.sparkbots
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null; adb shell am start -n com.sparkbots/.MainActivity --es smoke evolve
sleep 4
A 1; sleep 0.5; shot evo-team
A 1; sleep 0.5; shot evo-ask
A 1; sleep 0.5; A 1; sleep 1.2; shot evo-1
sleep 0.8; shot evo-2
sleep 1; shot evo-3
sleep 3; shot evo-done
A 2; sleep 1; shot evo-after
# The new places
place() { adb shell am force-stop com.sparkbots; adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null; adb shell am start -n com.sparkbots/.MainActivity --es smoke "map:$1:$2:$3:${4:-}"; sleep 4; shot "map-$1${5:-}"; }
# Stages 4 to 6
place emberton 15 10
place shore 2 6; go right 10; sleep 1; shot shore-2
place port 9 8 badge_3; go down 4; sleep 1; shot port-2
place port 14 14 badge_4 -sail; D; sleep 0.3; A 1; sleep 0.6; A 1; sleep 0.6; A 1; sleep 0.6; shot sail-ask; A 1; sleep 1.5; shot sail-boat; sleep 5; shot sail-isle
place jungle 9 27; go up 8; sleep 1; shot jungle-2
place ruins 8 18; go up 4; sleep 1; shot ruins-2
place ruins 7 7 ruins_gate -quiz; A 1; sleep 0.6; A 1; sleep 0.6; A 1; sleep 0.6; A 1; sleep 0.6; shot quiz-ask; A 1; sleep 0.8; shot quiz-q1
place rock 9 11 badge_5,compass; go up 5; sleep 2; shot rock-rival; for i in $(seq 1 6); do A 2; sleep 0.6; shot "rock-$i"; done
place fortress 9 19; go up 2; sleep 1; shot fortress-2
place hall 5 9
place hills 10 29; go up 6; sleep 1; shot hills-2
place pass 2 7; go right 6; sleep 1; shot pass-2
place flats 10 29; go up 8; sleep 1; shot flats-2
place rivet 13 16
place sparkton 14 14
place arena_rivet 4 4
go up 1; A 1; sleep 0.5; shot arena-hello
A 1; sleep 0.5; A 1; sleep 0.5; shot arena-ask
A 1; sleep 0.5; shot arena-1
A 3; sleep 2; shot arena-battle
for i in $(seq 1 10); do A 3; sleep 0.5; done; shot arena-later
# Custom Lab
place customlab 4 3
A 1; sleep 0.5; A 1; sleep 0.5; A 1; sleep 0.5; shot lab-ask
A 1; sleep 0.5; shot lab-head
D; shot lab-head2
A 1; sleep 0.5; D; shot lab-body
A 1; sleep 0.5; D; D; shot lab-arms
A 1; sleep 0.5; D; shot lab-legs
A 1; sleep 0.8; shot lab-name
A 1; sleep 0.5; shot lab-confirm
A 1; sleep 3; shot lab-built
A 1; sleep 0.5; shot lab-built2
key KEYCODE_M 1; A 1; sleep 0.5; shot lab-team
# 2-on-2 battle
adb shell am force-stop com.sparkbots
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null; adb shell am start -n com.sparkbots/.MainActivity --es smoke doubles
sleep 4
for i in $(seq 1 6); do A 1; sleep 0.5; shot "db-$i"; done
for i in $(seq 1 16); do A 2; sleep 0.8; shot "db2-$i"; done
# Rival and missions
adb shell am force-stop com.sparkbots
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null; adb shell am start -n com.sparkbots/.MainActivity --es smoke rival
sleep 4
shot rv-0; sleep 1; shot rv-00
for i in $(seq 1 14); do A 2; sleep 0.6; shot "rv-$i"; done
# All robots
adb shell am force-stop com.sparkbots
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null; adb shell am start -n com.sparkbots/.MainActivity --es smoke gallery
sleep 4; shot gallery
adb logcat -d > shots/logcat.txt
grep -E "FATAL|AndroidRuntime|sparkbots" shots/logcat.txt | head -50 > shots/crash.txt || true
cat shots/crash.txt
