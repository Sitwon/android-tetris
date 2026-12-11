# Tetris (Android)

Classic Tetris: Kotlin + Jetpack Compose, single `:app` module, strict TDD
(see `AGENTS.md`). Requirements live in `requirements.md`; the ordered task
list lives in `ROADMAP.md`.

## Commands

```sh
./gradlew testDebugUnitTest          # unit tests — run after every change
ANDROID_SERIAL=emulator-5554 ./gradlew connectedDebugAndroidTest  # instrumented tests — run them on the emulator only
./gradlew assembleRelease && adb install -r app/build/outputs/apk/release/app-release.apk  # signed release (needs keystore.properties)
./gradlew assembleDebug              # build APK
```

## Project map (target structure)

```
app/src/main/java/.../tetris/
  Game.kt          — pure Kotlin engine. NO Android imports (N3).
  GameViewModel.kt — tick loop + state; owns Game.
  Sound.kt         — SoundPool SFX wrapper (one line per SDK call).
  Music.kt         — AudioTrack chiptune loop of Korobeiniki.
  ui/BoardView.kt  — single Canvas draw of the whole board.
  ui/Controls.kt   — gesture handling + button row.
  ui/GameScreen.kt — screen assembly, HUD, dialogs.
  MainActivity.kt
app/src/test/       — engine + ViewModel unit tests (JUnit).
```

Put game logic in `Game.kt`, never in composables or the ViewModel.

## Verify before claiming done

1. `./gradlew testDebugUnitTest` passes — show the output.
2. New logic was written test-first (red → green), per `AGENTS.md`.
3. No new dependencies were added.
