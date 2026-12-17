# Tetris — Requirements

Classic single-player Tetris. Each requirement is phrased to map to at least one test
(reference IDs in test comments, per `AGENTS.md`).

## 1. Game rules (engine)

- **R1**: Board is 10×20. Seven tetrominoes (I, O, T, S, Z, J, L) spawn centered at the top.
- **R2**: Pieces fall one row per tick; tick interval = `max(80, 600 − level×50)` ms.
- **R3**: Rotation is a simple matrix transform with a ±1-cell nudge on collision; no SRS kicks.
- **R4**: Locking a piece that fills a row clears it; rows above shift down.
- **R5**: Scoring: 1/2/3/4 lines = 100/300/500/800 × level. Soft drop +1/cell, hard drop +2/cell.
- **R6**: Level = 1 + (cleared lines ÷ 10), rounded down.
- **R7**: Game over when a new piece spawns overlapping a locked cell.
- **R8**: Ghost piece = current piece's lowest valid Y, shown only when the ghost toggle is enabled.

## 2. Controls

- **R9**: Buttons: left, right, rotate, soft drop, hard drop — all work while `Playing`, no-ops otherwise.
- **R10**: Gestures on the board area only: horizontal drag = move, tap = rotate, fast downward
  fling = hard drop, slow downward drag = soft drop. Gestures must not double-fire with buttons.
- **R11**: Pause stops the tick loop and the music; resume continues the exact prior state.

## 3. Audio & feedback

- **R12**: SFX: move, rotate, line clear, lock, game over — each muteable via its own SFX toggle.
- **R13**: BGM is a code-synthesized square-wave Korobeiniki loop with its own toggle; it pauses
  with the game, and playback rate rises slightly with level.
- **R14**: Short haptic buzz on piece lock and line clear.
- **R18**: 7-bag is the default on fresh installs; pure random is available via the 7-bag
  toggle (taking effect from the next new game). Both modes take an injectable seed/sequence
  for tests. Under 7-bag the engine never deals three identical pieces consecutively (the
  maximum run is two, at a bag boundary). While a game is in progress, the 7-bag toggle is
  locked to that game's effective mode; changing the mode requires starting a new game, and
  every path to a new game first presents a settings screen with an explicit Start.
- **R19**: The game auto-pauses whenever the app loses foreground visibility (Activity
  `ON_STOP` — home button, incoming call, notification shade, permission dialogs). Resuming
  is explicit; there is no auto-resume countdown.
- **R22**: The HUD previews the next piece: the engine exposes the upcoming piece type one
  spawn ahead (in both pure-random and 7-bag modes), and the HUD renders it beside the stats.
- **R23**: Speed setting — Normal (100%), Easy (75%), Cozy (50%) — cycled from the
  pause/new-game menu, applying to the running game immediately and persisting across
  restarts. Slowing scales only the gravity tick interval; input, scoring, and music are
  unaffected.

## 4. Persistence & UI

- **R15**: Best score persists across app restarts (SharedPreferences); the game-over dialog
  shows the score alongside the best score.
- **R16**: Ghost, SFX, music, and 7-bag toggles persist across restarts.
- **R17**: HUD shows score / level / lines at all times.

## 5. Non-functional

- **N1**: minSdk 26; Kotlin + Jetpack Compose; single `:app` module; no dependencies beyond what
  the Compose template pulls in.
- **N2**: Input-to-response < 50 ms; the board renders as a single Canvas draw (no per-cell
  composables).
- **N3**: The engine (`Game.kt`) has zero Android imports — pure Kotlin, JVM-testable.

## Resolved decisions

- Application ID / package: `is.mend.ben.tetris`. Kotlin namespace is
  `is_.mend.ben.tetris` — the trailing underscore escapes Kotlin's `is`
  keyword; do not remove it.
- Pieces spawn fully inside the board on rows 0–1, per-piece x-offset; no hidden rows above.
- Rotation uses precomputed 4-state tables per piece; O does not rotate.
- Buttons are tap-only, no hold auto-repeat.
- One master SFX toggle covers all five sounds (R12).
- Music stops on focus loss as part of R19 (one lifecycle event drives game pause + music).
- Piece colors: classic NES-ish palette, one color per piece.
- Persistence: SharedPreferences (per N1 dependency freeze; DataStore not used).

## Out of scope

Hold piece, SRS rotation, line-clear animations, landscape/tablet layouts,
score history beyond best score.
