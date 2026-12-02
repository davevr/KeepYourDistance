# Keep Your Distance

A puzzle game for Android built on the **packing chromatic number** problem.

Fill an N × N grid with positive integers. Two squares holding the same number K must be **more than K steps apart** (steps go across or up/down, never diagonally). Different numbers never restrict each other. Fill the whole grid while keeping your highest number as low as possible.

Fully offline. No ads, no accounts, no permissions.

<p>
<img src="screenshots/01-home.png" width="200"> <img src="screenshots/04-game-exclusion-zones.png" width="200"> <img src="screenshots/06-game-hint.png" width="200"> <img src="screenshots/17-game-dark.png" width="200">
</p>

## Install

Download `KeepYourDistance-v1.0.apk` (from a tagged GitHub release, or build it yourself), open it on the phone and allow installation from that source. The APK is signed with the key in `keystore/`, so later versions install over older ones and keep your progress.

## How it plays

- Pick a number, tap a square. Tap a number with itself to remove it. The eraser does the same.
- **Exclusion zones.** With a number selected, every square it can't go is striped (cross-hatched where two zones overlap), each existing copy is ringed, and its diamond is outlined. Free squares carry a small dot. The count under each palette number is how many free squares it has left.
- Tapping a blocked square draws a red line to the offending number and says how far apart they are and how far they need to be.
- Press and hold a placed number to see only its own zone.
- Pinch to zoom and drag to pan on big boards. Only a clean tap places a number.
- Undo, redo, restart, autosave, timer, percent filled, highest number, sum, target.

### Modes

| Mode | What it is |
|---|---|
| Classic | Empty grids from 2 × 2 to 15 × 15. Stars for proven sizes: 3 = optimum, 2 = one above, 1 = finished. |
| Daily challenge | A partly filled grid generated on the phone from the date. Monday to Friday have one verified solution and rising difficulty; weekend grids are larger and explicitly allow several solutions. The last 60 days can be replayed. |
| Puzzles | 60 bundled puzzles, each with exactly one solution, in four grades. |
| Discovery | Collect optimal arrangements that differ by more than a rotation or reflection. Totals are shown only where they were established exhaustively (2 × 2 to 6 × 6). |
| Research | Grids from 11 × 11 to 20 × 20, any number of saved experiments, import and export (JSON, CSV, text, PNG), independent validation and comparison with published results. |
| How to play | Six short hands-on steps, then the goal. |
| The mathematics | History of the problem and the 2023 proof for the infinite grid. |

### Hints

The hint button escalates on the same square:

1. Points at a promising square (the one with the fewest options).
2. Lists the numbers that fit there right now.
3. Says whether a number is forced, and which numbers fit now but make the board impossible to finish.
4. Offers a placement taken from a completion the solver actually found.

If the board can no longer be finished, the hint says so and names a square to remove. If the solver runs out of time it says the result is unknown; it never reports a timeout as impossible.

## Mathematical targets

| Grid | Value | Status |
|---|---|---|
| 2 × 2 … 10 × 10 | 3, 4, 5, 7, 8, 9, 9, 10, 11 | proven optimum |
| 11 × 11 | 11 | proven optimum (see below) |
| 12 × 12, 13 × 13, 14 × 14, 15 × 15 | ≤ 12, 13, 13, 14 | published upper bounds |
| 16 × 16 … 20 × 20 | ≤ 15 | upper bound from the infinite grid |

The app labels proven values "Best possible" and upper bounds "Best known ≤".

**Update against the original brief.** OEIS A362580 was extended in October 2026: a(11) = 11, from an explicit 11-number board by Daniel Musachio plus the lower bound inherited from the 10 × 10 grid. The brief listed 11 × 11 as an upper bound of 12. The explicit board is checked in this repo's tests.

What this repo verifies itself:

- The solver proves the optimum for 2 × 2 to 8 × 8 from scratch (K − 1 exhausted, K found).
- The published example boards for 9 × 9 to 16 × 16 and the 11 × 11 board with 11 numbers pass the validator.
- Distinct optimal arrangements up to symmetry: 1, 1, 2, 532, 7751 for 2 × 2 to 6 × 6 (exhaustive enumeration; the first four are re-checked in the unit tests).

Beating an upper bound is celebrated as a **candidate** discovery that needs independent verification. The app never claims a new result.

## Architecture

```
engine/   pure Kotlin, no Android dependencies
  Board.kt       Board, Geometry (precomputed diamonds), Rules (validation, conflicts, exclusion zones)
  Solver.kt      bitset domains, forward checking, minimum-remaining-values, packing bound, limits
  Symmetry.kt    8 symmetries of the square, canonical form
  Logic.kt       human-style solver used to grade puzzles
  Generator.kt   random solutions, clue carving, deterministic daily challenge
  Hints.kt       progressive hint analysis
  GameState.kt   game state, undo/redo, JSON save format
  Formats.kt     JSON / CSV / text import and export
  Targets.kt     published values, scoring, stars
  tools/         development-time puzzle generator and enumerator
app/      Kotlin + Jetpack Compose + Material 3
  Store.kt            persistence (Jetpack DataStore)
  GameController.kt   game logic for the screen, autosave, async hints
  ui/BoardView.kt     the board: tiles, zones, zoom and pan
  ui/…                screens
tools/verify_puzzles.py   independent Python check of the bundled puzzles
```

- **Solver.** Each square holds a bitmask of candidates. Placing v removes v from every empty square within distance v. Branching picks the square with the fewest candidates. A counting bound prunes branches where the remaining numbers cannot cover the empty squares. Every call takes a node budget, a time limit and a cancel flag, and returns SOLVED, UNSATISFIABLE or UNKNOWN.
- **Puzzle difficulty** comes from the reasoning needed: Easy needs only forced squares, Medium a few one-step what-if eliminations, Hard many, Expert deeper search. A puzzle the logical solver finishes is unique by construction; Expert puzzles are proven unique by exhaustive search.
- **Daily challenges** use node budgets, never wall-clock time, so every device generates the same puzzle.
- **Hints** run on a background dispatcher and are cancelled by the next move.
- **Storage.** DataStore holds settings, saved games, bests, collections and experiments. Room was not needed for this amount of data.

Dependencies: AndroidX (Compose, Material 3, Activity, Lifecycle, DataStore) and kotlinx.serialization — all Apache 2.0. Tests use JUnit, Robolectric and Roborazzi.

## Build

Requirements: JDK 17 or newer, Android SDK with platform 35 and build-tools 35.

```
echo "sdk.dir=/path/to/android-sdk" > local.properties
./gradlew :app:assembleRelease
cp app/build/outputs/apk/release/app-release.apk KeepYourDistance-v1.0.apk
```

Release builds are signed with `keystore/signing.keystore` (password `android`, a debug-grade key). **Keep that file**: an APK signed with a different key cannot update an installed copy. Keep the repository private for the same reason.

Pushing a tag such as `v1.0` runs `.github/workflows/release.yml`, which tests, builds and attaches `KeepYourDistance-v1.0.apk` to a GitHub release.

Other tasks:

```
./gradlew :engine:test -PslowTests     # all engine tests, including the 7 × 7 and 8 × 8 proofs
./gradlew :app:testDebugUnitTest       # renders every screen to screenshots/
./gradlew :engine:generatePuzzles      # regenerates app/src/main/assets/puzzles.json
./gradlew :engine:enumerate --args="8 6"   # prove optima to 8 × 8, count arrangements to 6 × 6
python3 tools/verify_puzzles.py        # independent check of the bundled puzzles
```

## Tests and results

Last run (2 December 2026):

- `:engine:test -PslowTests` — **41 tests, 0 failures, 0 skipped.** Covers distance, every rule case in the brief, replacement, erasing, undo/redo, completion, scoring, save/restore, import/export, symmetry, solver limits and cancellation, exhaustive optimum proofs for 2 × 2 to 8 × 8, enumeration counts, generator solvability and uniqueness, all 60 bundled puzzles, 31 daily challenges, hints, and a 20 × 20 responsiveness check.
- `tools/verify_puzzles.py` — **60/60** puzzles valid with a unique completion, using separate Python code.
- `:app:testDebugUnitTest` — launches the real activity under Robolectric, drives it through every major screen and writes the 19 images in `screenshots/`.

## Status

Implemented: everything listed above.

Not done or limited:

- **Not run on a physical phone or emulator.** The build machine has no emulator support, so the app was exercised under Robolectric. Pinch-zoom, haptics, sound and the file pickers are untested on hardware.
- Landscape and tablet layouts exist but were not screenshot-checked.
- Hints on large boards (roughly 9 × 9 and up, early in a game) often come back "unknown" because the solver budget is short. They then give local advice only.
- The solver proves optima only up to 8 × 8. Larger values are taken from the literature.
- Discovery has no total for 7 × 7 because none was computed.
- Research experiments are capped at 20 × 20 for new boards (imports up to 40 × 40).
- Sounds are simple synthesised tones.

## References and acknowledgments

- OEIS Foundation, sequence [A362580](https://oeis.org/A362580), "a(n) = packing chromatic number of an n × n grid". Author Robert C. Lyons (2023); a(9), a(10) and upper bounds for 12–15 by Martin Ehrenstein; a(11) by Daniel Musachio (2026). `engine/src/test/resources/oeis_a362580_grids.txt` is Ehrenstein's example-grid file from that entry (OEIS content, CC BY-SA 4.0).
- Bernardo Subercaseaux and Marijn J. H. Heule, "The Packing Chromatic Number of the Infinite Square Grid is 15", [arXiv:2301.09757](https://arxiv.org/abs/2301.09757), 2023.
- Wayne Goddard, Sandra M. Hedetniemi, Stephen T. Hedetniemi, John M. Harris and Douglas F. Rall, "Broadcast Chromatic Numbers of Graphs", Ars Combinatoria 86 (2008).
- Kevin Hartnett, "The Number 15 Describes the Secret Limit of an Infinite Grid", Quanta Magazine, 20 April 2023.
- Colour-blind palette after Okabe and Ito.
