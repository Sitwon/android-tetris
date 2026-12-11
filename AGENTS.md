# Working Agreement — Strict TDD

Rules for any agent working in this repository. The game engine is pure Kotlin, which makes
strict TDD cheap — there is no excuse to skip it.

## The rules

1. No production code without a failing test that demands it. Red → Green → Refactor, in that
   order. If you can't name the test, you can't write the code.
2. One test at a time. Write it, watch it fail, make it pass, refactor, repeat. Never
   batch-write tests after the code exists.
3. No stub/TODO implementations to make a test pass. Fake-it-till-you-make-it is allowed only
   as a literal constant returned once, replaced by real logic with the next failing test.
4. Bug fixes start with a failing test that reproduces the bug, before touching any code.
5. Refactors never change behavior. If a refactor breaks a test, revert and rethink.

## Test scope

- `Game.kt` engine: full unit coverage — spawn, collision, rotation nudge, line clears,
  scoring, level-up, game over, ghost Y. JUnit, no Android dependencies (N3).
- ViewModel: unit tests with a test dispatcher for the tick loop.
- Compose UI: semantic-tree tests for button taps, dialogs, and toggles (`createComposeRule`).
- Music/Sound/haptics: platform wrappers stay one-line-thin over SDK calls; assert only that
  toggle state routes to the right play/stop call via a faked wrapper.
- Canvas rendering: exempt from tests (verified visually on the emulator). Do not smuggle game
  logic into the draw layer to dodge this rule.

## Agent behavior

- **Verification loop**: You are not done until `./gradlew testDebugUnitTest`
  passes. Never report success without showing the passing output.
- **Dependency freeze**: No new dependencies, plugins, or Gradle changes
  without explicit user approval. If a task seems to need a library, stop and
  ask — the platform SDK almost certainly has it. Exception: test-only
  dependencies (`testImplementation` / `androidTestImplementation`) are
  pre-approved when a roadmap task needs them.
- **Anti-hallucination**: If unsure an API exists (androidx, Compose, SDK),
  check this project's own code or official docs first; never guess
  signatures. Compile errors from invented APIs are the author's bug.
- **Roadmap discipline**: Work top-down on `ROADMAP.md`. Complete exactly one
  unchecked item per session unless the user says otherwise. Do not skip
  ahead, do not bundle items, and do not refactor beyond the current item.
- Command reference: `README.md`. Task order: `ROADMAP.md`.

## Discipline

- A red test failing for the wrong reason (other than a compile error) is a bug in the test —
  fix the test first.
- Every commit must be green. Commits are `test: …` (red) then `feat: …` (green); a single
  commit containing both the failing test and its fix is a TDD violation.
- Never weaken an existing test to make code pass. Change a test only when
  `requirements.md` itself changes.
- Every requirement ID in `requirements.md` gets at least one test referencing it in a comment
  (e.g. `// R4`) so requirement coverage is traceable.
