# Sparkbots

An original robot-battling adventure for Android, in a colourful 8-bit style with
chiptune music. Walk around the world, make friends with wild robots, battle mechanics
and bosses, and stop Baron Volt from locking every robot in his tower.

"Sparkbots" is a working name.

## How to play

- **D-pad**: walk (tap to turn, hold to walk). Hold **B** while walking to run.
- **A**: talk, read signs, pick things up, choose in menus.
- **B**: back / cancel. The phone's Back gesture also works as B.
- **MENU**: team, bag, Robodex, save and settings.
- In menus and battles you can also tap the options on the screen.

### Robots
- 41 robots in three weight classes, plus 3 legendaries, plus robots you build yourself at the Custom Lab:
  - **Light**: fast and hard to hit (they dodge some attacks), but not very tough.
  - **Middle**: a bit of both.
  - **Heavy**: slow and never dodge, but very strong and tough.
- Six power types in a circle: HEAT, FROST, SPARK, MAGNET, IMPACT, SONIC. Each is strong
  against the next two and weak against the two before it.
- Robots level up from battles and learn new moves. At the **Workshop** (MAC in every Repair Bay)
  you can spend bolts on:
  - upgrade parts: CORE (HP), POWER, ARMOUR and SPEED, up to 5 each;
  - **gadgets** (swords, lasers, rocket launchers, flamethrowers and more), each adding a move
    and a stat boost. Light robots carry 1 small one, middle 1 of any size, heavy 2 (V3 adds 1). Later towns sell bigger ones;
  - **V2 / V3 rebuilds** with a V2 KIT (level 12+) or V3 KIT (level 22+) from the Shop.
- Battle a wild robot until it's tired, then offer it a **Link Chip** to make friends.
  Robots beyond six go to the **Robot Dock** in the Repair Bay.

### The adventure (6 stages)
1. **Copper Meadow**: find the Miller's 3 mill gears, then beat Foreman Flint (Cog Badge).
2. **Frostpine Woods**: beat the 3 mechanics so the ranger opens the bridge, then beat
   Ranger Juniper (Pine Badge). The Crystal Cave hides the legendary AURORA-X.
3. **Magma Ridge**: find 3 power cells for the tower guard, then beat Baron Volt at the top of
   the Volt Tower (Volt Badge) and win the legendary SOLARION.
4. **Saltspray Shore and Port Cogwell** (east of Emberton): clear the Rust Raiders off the docks,
   then beat Captain Marla (Port Badge).
5. **Sprocket Isle** (by boat): Rustleaf Jungle, then the Clockwork Ruins with a lever puzzle and
   a quiz, and Dr Fuse (Gear Badge), who gives you the Storm Compass.
6. **Rust Rock** (by boat, needs the compass): the final rival battle, the Rust Fortress maze,
   Admin Vex, Boss Grimwrench and the legendary STORMHEART. Then the ending.

Along the way your rival battles you 6 times, the Rust Raiders keep turning up, and people in
towns give you missions (see MISSIONS in the MENU).

Between the towns are longer wild areas (Copper Hills, Frostpine Pass, Cinder Flats). Each town
has an **Arena**: beat 5 trainers in a row for a prize, as often as you like. Trainers in the
wild want a rematch each time you rest at a Repair Bay.

The game saves when you change area, when you use a Repair Bay, when the app goes into the
background, and from MENU > SAVE.

## Install

Open the [Releases page](https://github.com/minisonmars/android-game/releases) on your phone,
download the latest `Sparkbots-v….apk` and open it. After that, updates come from inside the
game: the title screen says when a new version is ready, and **SETTINGS > UPDATES** shows all
versions with what changed.

## How it's built

- Native Android in Kotlin. No XML layouts and no Compose: everything is drawn in code on a
  160 × 144 pixel screen that is scaled up with sharp pixels.
- All art (tiles, people, robots, icons, the font) is drawn in code. Robots are built from parts
  (body, head, eyes, top, arms, legs, colours), so adding new robots is just a new entry in `Dex`.
- All music and sound effects are made in code by a small chiptune synthesiser
  (two square waves, a triangle bass and a noise drum).
- Built only by GitHub Actions (`.github/workflows/build.yml`): every push to `main` makes a
  release with the APK and the notes from `CHANGELOG.md`.

### Code layout (`app/src/main/java/com/sparkbots`)
| File | What it does |
| --- | --- |
| `MainActivity.kt` | The screen, touch buttons, keys and the 60 fps loop |
| `Game.kt` | Input, saving, title screen and starting a new game |
| `Script.kt` | Step-by-step scripts (talking, questions, lists) |
| `World.kt` | Walking around, people, doors, wild robots |
| `Maps.kt` | Maps and people for stages 1 to 3 |
| `Stages.kt` | Maps and people for stages 4 to 6, boats, the lever puzzle and the quiz |
| `Story.kt` | Rival, Rust Raiders, missions and lore |
| `CustomLab.kt` | Building robots from parts |
| `Battle.kt` | Battles, moves, types, making friends, levelling up |
| `Screens.kt` | Menus: team, details, bag, shop, workshop, dock, Robodex, settings |
| `Arena.kt` | Arena ladders and rematch lines |
| `Dev.kt` | Dev / cheat menu for testing |
| `Data.kt` | Types, classes, moves, robots, items and the save format |
| `Art.kt` | Pixel art: tiles, people and the robot builder |
| `Gfx.kt` | Colours, pixel font and drawing helpers |
| `Audio.kt` | Chiptune music and sound effects |
| `Updater.kt` | In-game updates from GitHub releases (same as Ben's other apps) |
