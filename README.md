# Bio Menace for OUYA

A native OUYA port of **Bio Menace** (Apogee, 1993), built on top of
[ReflectionHLE](https://github.com/ReflectionHLE/ReflectionHLE) (the source port
of the id Tech "Keen Galaxy" / Catacomb engine by NY00123, using K1n9_Duk3's
reconstructed Bio Menace source code).

The three **freeware** episodes are bundled and auto-installed on first launch, so
the app is playable out of the box — no file copying, no setup.

> Upstream engine documentation is preserved in
> [`README.upstream.md`](README.upstream.md).

![Bio Menace running on OUYA](docs/screenshot.png)

---

## Highlights

- **Native** SDL2 + GLES2 build for the OUYA (Android 4.1.2 / API 16 / Tegra 3,
  `armeabi-v7a`). No emulation, no DOSBox.
- **All 3 freeware episodes bundled** (Dr. Mangle's Lab, The Hidden Lab, Master
  Cain) — CRC-verified against the engine's game-version table and copied into the
  app's private storage on first run; the launcher auto-detects them.
- Appears in the **OUYA "Games" menu** with cover art (`tv.ouya.intent.category.GAME`
  + 732×412 `ouya_icon.png`).
- **OUYA-tuned controls**: analog-stick "soft 4-way" dominance (so you can crouch
  reliably), audio at full volume, and a menu/quit button mapped to the right-stick
  click (the OUYA pad has no Start/Back button).

---

## Controls

| Input | Action |
|-------|--------|
| Left stick / D-pad ← → | Walk |
| Down | Crouch |
| Up | Use / climb / throw |
| **O** (A) | Jump |
| **L1** | Shoot |
| **R1** | Grenade |
| **U** (X) | Stats |
| **Y** | Look up |
| **A** (B) | Look down |
| **R2** | Score box |
| **L2** | Function keys |
| Left-stick click (L3) | Debug keys |
| **Right-stick click (R3)** | **Menu / Esc** — open the in-game menu to **Save, Load, Quit** |

> The OUYA controller has no physical Start/Back button, so **R3 (right-stick
> click)** is mapped to Esc. Press it to open the in-game menu where you can save,
> load, change options, or **quit back to the game-selection launcher**.

### Chapter selection

The app boots into the ReflectionHLE launcher ("Select game"), which lists
**Bio Menace Ep1 / Ep2 / Ep3**. Pick one to play. To return here from a game,
press **R3 → Quit**.

---

## Building

Requirements (host: Windows, but Linux/macOS work too):

- Android SDK with **NDK 23.2.8568313** and `build-tools` / `platform-tools`
- **JDK 11** (Android Gradle Plugin 7.0.3 requires it)
- **SDL 2.0.18** source tree (the version this port targets; still supports
  `minSdkVersion 16`)

Setup:

1. Clone this repo.
2. Download the SDL 2.0.18 source and either symlink or junction it into the jni
   folder, plus a link back to this tree:
   ```
   src/android-project/reflectionhle/jni/SDL            -> <SDL-2.0.18 source>
   src/android-project/reflectionhle/jni/ReflectionHLE  -> <this repo root>
   ```
   (On Windows, `New-Item -ItemType Junction` works without admin rights.)
3. The SDL Java activity tree (`org/libsdl/app/...`) is already vendored under
   `src/android-project/reflectionhle/src/main/java`.
4. Build:
   ```
   cd src/android-project
   set JAVA_HOME=<path to JDK 11>
   set ANDROID_HOME=<path to Android SDK>
   ./gradlew assembleDebug
   ```
   The APK is produced at
   `reflectionhle/build/outputs/apk/debug/reflectionhle-debug.apk`.

Install over the network (OUYA in dev mode):

```
adb connect <ouya-ip>:5555
adb install -r reflectionhle-debug.apk
```

---

## Game data

- The **freeware** episode files (3D Realms released Bio Menace as freeware in 2005)
  are bundled under `src/android-project/reflectionhle/src/main/assets/gamedata/biomenace`
  and auto-installed to
  `/sdcard/Android/data/com.reflectionhle/files/user_gameinsts/biomenace` on first run.
- To add the **registered** versions (BYO data), drop a supported Bio Menace
  installation into a folder on the device's storage and select it from the
  launcher ("Select game" → browse).

---

## Credits & license

- **ReflectionHLE** engine © NY00123 and contributors.
- **Reconstructed Bio Menace source** © K1n9_Duk3, based on id Tech / Catacomb 3-D
  (Flat Rock Software), Keen Dreams (Javier M. Chavez) and Wolfenstein 3-D (id
  Software).
- **Bio Menace** © Apogee Software / 3D Realms (freeware data).
- **SDL2** © the SDL contributors (zlib license).
- Engine code is **GPLv2+** (Bio Menace game code) and BSD (ReflectionHLE backend);
  see `LICENSES/` and `COPYING`.

This OUYA port only adds platform integration, controller tuning, audio level fix,
bundled freeware data with auto-install, and packaging — see
[`docs/OUYA_PORT.md`](docs/OUYA_PORT.md) for the full list of changes.
