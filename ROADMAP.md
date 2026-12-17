# Roadmap

Work strictly top-down. Complete exactly **one** unchecked item per session
unless the user says otherwise. An item is done only when its tests pass and
`./gradlew testDebugUnitTest` is green. Requirement IDs refer to
`requirements.md`.

- [x] 1. Gradle scaffold: `:app` module, Compose template, minSdk 26 (N1),
       empty MainActivity. No game code — nothing to test yet.
- [x] 2. Red: initial test harness runs (`GameTest` exists and fails) → Green:
       empty `Game.kt` with board dimensions (R1, N3).
- [x] 3. Red: piece spawn test → Green: spawn of the 7 tetrominoes, centered
       at top; pure-random next piece (R1, R18).
- [x] 3b. Red: 7-bag test → Green: 7-bag mode when enabled (R18).
- [x] 4. Red: gravity/collision test → Green: `tick()` drops piece one row,
       blocked cells stop it (R2).
- [x] 5. Red: rotation test → Green: `rotate()` CW with bounds check (R3).
       (The ±1-cell nudge is only observable next to locked cells — its red
       test moves to item 6.)
- [x] 6. Red: line clear test → Green: full rows clear, rows above shift
       down (R4). Includes lock-into-Board grid, collision vs locked cells,
       and the R3 ±1-cell rotation nudge test.
- [x] 7. Red: scoring test → Green: 100/300/500/800 × level, soft/hard drop
       points (R5).
- [x] 8. Red: level-up test → Green: level = 1 + lines÷10, tick interval
       shrinks (R2, R6).
- [x] 9. Red: game-over test → Green: spawn overlap ends game (R7).
- [x] 10. Red: ghost test → Green: ghost Y = lowest valid position (R8).
- [x] 11. ViewModel: tick loop with test dispatcher, state machine
       (Playing/Paused/GameOver), input routing (R2, R11).
- [x] 12. Compose UI: board Canvas + HUD (R17). Visual check on emulator;
       semantic tests for HUD values.
- [x] 13. Controls: button row (R9) → gestures on board area only (R10).
       Semantic tests for taps.
- [x] 14. Pause/resume stops tick and music, restores exact state (R11);
       lifecycle auto-pause on `ON_STOP` (R19).
- [x] 15. SFX wrapper + toggles, haptics on lock/clear (R12, R14). Wrapper
       thin; routing asserted via fakes.
- [x] 16. `Music.kt`: synthesized Korobeiniki loop, own toggle, playback rate
       rises with level (R13).
- [x] 17. SharedPreferences: best score (R15) + persisted toggles: ghost,
       SFX, music, 7-bag (R16).
- [x] 18. Emulator end-to-end pass; fix what looks or sounds wrong.
- [x] 19. Red: engine `nextPiece` lookahead tests → Green: one-piece lookahead
       in `Game` (R22). Then red: `GameUiState.nextPiece` test → Green:
       ViewModel plumbing. Then red: HUD "Next" semantic test → Green: mini
       next-piece box in the HUD (R22). Rebuild + reinstall release on phone.
- [x] 20. Pin the 7-bag run-length invariant with a test (R18). Then red:
       `GameUiState.bagEffective` + `canChangeBag` → Green: toggle locked to
       the running game's mode (R18). Then red: `configureNewGame()` → Green:
       settings-first new-game flow with a Start button; "New game" buttons
       route there (R18). Red: overlay semantics → Green: switch disabled
       mid-run, enabled pre-game (R18). Docs: R18 rewrite. Release reinstall.
- [x] 21. Red: speed slows the tick loop test → Green: speed setting in the
       ViewModel (R23). Red: persistence test → Green: prefs plumbing.
       Red: Speed chip semantics test → Green: Normal/Easy/Cozy cycle chip
       in the pause menu (R23). Docs: R23. Suites green, release reinstall.
