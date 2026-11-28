#!/usr/bin/env bash
# Plays the opening of the game with key presses and takes screenshots.
set -u
mkdir -p shots
adb install -r app/build/outputs/apk/release/app-release.apk
adb shell settings put secure immersive_mode_confirmations confirmed
adb logcat -c
adb shell am start -n com.sparkbots/.MainActivity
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
A 5; sleep 2; shot home
A 4; sleep 1          # Gran's lines
go left 2; go down 5; sleep 2; shot village
go down 1; go right 11; go up 2; sleep 2; shot lab
go up 3; A 14; shot prof
go right 2; go up 1; A 1; sleep 1; shot capsule
A 1; sleep 1; A 1; sleep 2; shot chosen
A 14; shot after-starter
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
adb shell am start -n com.sparkbots/.MainActivity --es smoke battle
sleep 4
for i in $(seq 1 8); do A 1; sleep 0.5; shot "tb-$i"; done
for i in $(seq 1 12); do A 2; sleep 0.8; shot "tb2-$i"; done
# The Workshop: gadgets and a V2 rebuild
adb shell am force-stop com.sparkbots
adb shell am start -n com.sparkbots/.MainActivity --es smoke workshop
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
A 2; D; A 1; sleep 0.5; D; D; D; D; D; D; D; D; A 1; A 1; A 2; sleep 0.5; shot ws-two
B; B; sleep 0.5; shot ws-back
D; D; A 1; A 1; sleep 0.5; shot ws-evo-team
A 1; sleep 0.5; shot ws-evo-ask
A 1; A 1; sleep 1.5; shot ws-evo-1
sleep 1; shot ws-evo-2
sleep 2; shot ws-evo-3
sleep 3; shot ws-evo-done
A 2; sleep 1; shot ws-after
adb logcat -d > shots/logcat.txt
grep -E "FATAL|AndroidRuntime|sparkbots" shots/logcat.txt | head -50 > shots/crash.txt || true
cat shots/crash.txt
