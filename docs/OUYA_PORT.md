# Bio Menace — OUYA port: technical notes

This document describes every change made on top of upstream
[ReflectionHLE](https://github.com/ReflectionHLE/ReflectionHLE) to produce a
playable, native OUYA build of Bio Menace.

## Target

| | |
|---|---|
| Device | OUYA Console |
| OS / API | Android 4.1.2 / API 16 |
| SoC / ABI | NVIDIA Tegra 3 / `armeabi-v7a` |
| Renderer | SDL2 `SDL_Renderer` → GLES2 (GLES1.1 fallback already in engine) |
| Audio | NukedOPL (OPL2) + PC speaker + SB digi, mixed → SDL2 audio @ 48 kHz |

## Source baseline

ReflectionHLE migrated to SDL3 + `minSdkVersion 21` in April 2026, which is not
OUYA-compatible. Bio Menace, however, was imported and developed while the project
was still on **SDL2** (Jan–Apr 2026), and upstream already shipped an Android
project with **`minSdkVersion 16` / `armeabi-v7a`**.

The port is therefore based on the **last pre-SDL3 commit** (`99ab07e9`,
2026-04-06 — the parent of the first "SDL3 migration" commit), which is full SDL2
with Bio Menace present. Branch: `ouya`.

Two later, SDL-agnostic gameplay fixes were cherry-picked from upstream `master`:

- `43d01051` — limited use of emulated EMS memory (music in larger levels).
- `b9f34938` — allow binding analog stick Y to look up/down.

`43d01051` referenced `BE_Cross_itoa_hex`, which did not exist at the baseline; it
was back-ported into `src/be_cross.h` next to `BE_Cross_itoa_dec`.

## Build toolchain

- NDK **23.2.8568313** (pinned via `ndkVersion`; still supports API 16 + armv7).
- JDK **11** (required by Android Gradle Plugin 7.0.3 / Gradle 7.3).
- SDL **2.0.18** source (the version upstream's SDL2-era `COMPILING.md` targets;
  also the last SDL2 line that keeps `minSdkVersion 16`).
- `abiFilters 'armeabi-v7a'` only, to keep the APK small and Tegra-focused.

## Changes by area

### 1. Packaging / OUYA integration
- `AndroidManifest.xml`: added `<category android:name="tv.ouya.intent.category.GAME"/>`
  to the launcher intent-filter so the app shows in the OUYA **Games** menu.
- `res/drawable-xhdpi/ouya_icon.png`: 732×412 tile art (the OUYA menu uses the
  app title + this image).
- `strings.xml`: app label → "Bio Menace".
- `reflectionhle/build.gradle`: `ndkVersion "23.2.8568313"`, `abiFilters armeabi-v7a`.

### 2. Bundled freeware data + auto-install
- All required files of the three **freeware v1.1** episodes (BM1/BM2/BM3) are
  vendored under `assets/gamedata/biomenace`. They were CRC-verified against the
  engine's `g_be_reqgameverfiles_bm{1,2,3}v11f` tables.
- `ReflectionHLEActivity.java` (`onCreate`, before `super.onCreate`) copies the
  assets to `<getExternalFilesDir>/user_gameinsts/biomenace` and writes the
  per-version pointer files
  `<getExternalFilesDir>/appdata/bm{1,2,3}v11f.txt` (each containing
  `appgameinsts biomenace`). At startup the engine
  (`be_gamedefs_prep.c`) reads those pointers, re-verifies the CRCs, and registers
  all three installations — so the launcher lists them with **zero** user steps.

### 3. Audio level fix
- **Symptom:** sound played but was ~4× too quiet.
- **Cause:** `be_audio_mixer.c::BEL_ST_AudioMixerAddSource` initialised the
  emulated Sound Blaster 16 FM/digi mixer to its hardware power-on default
  (`0xCC`), which maps to ~`0.251` in the volume table and was applied to *every*
  source (OPL music, SFX, PC speaker).
- **Fix:** default `sbVolBits` to `0xFF` (full, `1.0`).
- `ReflectionHLEActivity` also requests audio focus and sets
  `setVolumeControlStream(STREAM_MUSIC)` (good Android practice; not the root cause).

### 4. Analog stick — "soft 4-way" dominance
- **Symptom:** could not crouch while walking; crouch only worked with the stick
  pushed straight down.
- **Cause:** *original game behaviour* — `bm_snake.c::SnakeWalkThink` only enters
  the duck state `if (!move)` (Bio Menace has no crouch-walk). With an analog
  stick, any horizontal component sets `move`, blocking the crouch.
- **Fix (`be_events_sdl.c`):** track each axis' last raw value
  (`g_sdlLastAxisRawVal[]`) and, in
  `BEL_ST_HandleControllerAxisWithDominance`, suppress the weaker axis of a stick
  when the perpendicular axis is clearly dominant (> ~1.3×). A mostly-vertical
  push thus reads as a clean "down" (crouch works), while deliberate diagonals
  still get through. Applies to analog sticks only — the **D-pad is untouched**
  (it uses button events, not axes) and the game logic is unchanged.
- `be_input_sdl.c`: binary axis threshold lowered 16384 → 9000 (affects
  trigger/key-as-axis bindings; movement uses the proportional VALUESET path with
  the 3200 dead-zone, so this is incidental).

### 5. Controller menu/quit button
- The OUYA controller has **no physical Start/Back button**, so the engine's
  default Esc (Back) and Pause (Start) bindings are unreachable.
- `altcontroller.c`: mapped the **right-stick click (R3)** to Esc in the gameplay
  mapping, which opens Bio Menace's in-game menu (Save / Load / Options / Quit).
  Quitting returns to the ReflectionHLE launcher (game/chapter selection).

## Default OUYA mapping

`O`=Jump, `L1`=Shoot, `R1`=Grenade, `U`=Stats, `Y`=Look up, `A`=Look down,
`R2`=Score box, `L2`=Function keys, `L3`=Debug keys, **`R3`=Menu/Esc**,
left stick / D-pad = move (down=crouch, up=use/climb/throw).

## Known follow-ups
- Direct boot into Bio Menace (skip the launcher) is not enabled: the engine's
  command-line `-gamever` path is compiled out on Android
  (`REFKEEN_CONFIG_ENABLE_CMDLINE` undefined), and the Android `main()` always
  calls `BE_Launcher_Start()`. Forcing it would require editing the Android branch
  in `actual_main.c`; left as-is so chapter selection stays reachable.
- Registered episodes are BYO-data (not redistributable).
