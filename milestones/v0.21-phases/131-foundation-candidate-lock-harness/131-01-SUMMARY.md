---
phase: 131-foundation-candidate-lock-harness
plan: 01
subsystem: testing
tags: [gradle, maven-central, resolution-spike, ktor, kotest, mockk, okio, sqldelight, arrow, kotlinx-io, clikt, mordant]

# Dependency graph
requires: []
provides:
  - 9 new kept probe Configurations in kettle-testkit/build.gradle.kts (8 locked COMMUNITY2 candidates +
    ktorServerTestHostProbe classpath-only support probe), wired into tasks.test
  - 131-RESOLUTION-EVIDENCE.md: measured per-probe resolved classpath, POM/.module declared deps, and a
    clean-worktree filtered test-task proof of the provider wiring
affects: [132, 133]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "resolvableProbe(name) one-line Configuration helper (buildSrc/KettleGradleHelpers.kt), replicated for
      all 9 new probes exactly like the existing koinCoreProbe pattern"

key-files:
  created:
    - .planning/phases/131-foundation-candidate-lock-harness/131-RESOLUTION-EVIDENCE.md
    - .planning/phases/131-foundation-candidate-lock-harness/131-01-SUMMARY.md
  modified:
    - kettle-testkit/build.gradle.kts

key-decisions:
  - "Probes kept in kettle-testkit/build.gradle.kts (not a reverted spike), mirroring the v0.15 precedent, so
    Phases 132/133 never touch the build script in parallel"
  - "ktorServerTestHostProbe is a separate classpath-only support probe, not a 9th sweep candidate"
  - "cliktProbe's headline file is clikt-mordant-jvm.jar, not clikt-jvm-5.1.0.jar — recorded as measured,
    not fixed; Clikt/Mordant's own Gradle Module Metadata swaps artifact filenames relative to coordinates"

patterns-established: []

requirements-completed: []  # Intentionally empty: COMMUNITY2-01 is ticked by plan 131-02, not this plan (per protocol).

# Metrics
duration: ~35min (Task 2 portion measured this session; Task 1 was completed in an earlier session)
completed: 2026-11-07
---

# Phase 131 Plan 01: Foundation, Candidate Lock & Harness Summary

**9 new resolvable Gradle probes added for Ktor/Kotest/MockK/Okio/SQLDelight/Arrow-fx/kotlinx-io/Clikt, all
proven to resolve from Maven Central via a real Gradle spike — with one load-bearing measured finding: Clikt's
and Mordant's own published Gradle Module Metadata swap each artifact's on-disk filename relative to its Maven
coordinate, so `clikt-jvm:5.1.0`'s real headline file is `clikt-mordant-jvm.jar`, not `clikt-jvm-5.1.0.jar`.**

## Performance

- **Duration:** Task 1 completed in a prior session (commit `79b96e15`, timestamped 2026-11-07 11:45:43
  local). Task 2 (this session): roughly 35 minutes, reusing prior-session scratch artifacts (POM/.module
  downloads, dependency-tree logs, `printProbeFiles` output) that were already fresh against the Task 1
  commit, plus a fresh clean-worktree test-task check and the full evidence-file authoring.
- **Tasks:** 2/2 complete.
- **Files modified:** 1 (`kettle-testkit/build.gradle.kts`, Task 1) + 1 created
  (`131-RESOLUTION-EVIDENCE.md`, Task 2) + this SUMMARY.

## Accomplishments

- 9 new `resolvableProbe(...)` Configurations declared, exact-pinned, and wired into `tasks.test`'s
  `CommandLineArgumentProvider` following the `koinCoreProbe` pattern exactly (Task 1, prior session).
- A real `./gradlew :kettle-testkit:dependencies --configuration <name>` resolution ran for all 9 probes;
  every one resolved `BUILD SUCCESSFUL` with the correct coordinate/version, zero js/wasm/native/metadata/
  ios/linux/macos variant on any probe.
- Every coordinate's `maven-metadata.xml` `<release>` and POM/`.module` compile/runtime dependency list was
  re-read live from `repo1.maven.org` at execution time; all 9 pins matched exactly, no swap needed.
- The full resolved classpath per probe (headline + every transitive sibling) was recorded, each sibling
  classified denylisted-or-not (via `KotlinJarClassifier`'s filename-prefix rules) and `@Metadata`-carrying-
  or-not (via `.kotlin_module` entry grep), with every disagreement against `131-RESEARCH.md`'s predicted
  sibling table named explicitly (8 numbered disagreements, the largest being Clikt's filename swap).
- A filtered `:kettle-testkit:test` run (`KotlinxCollectionsImmutableRealLibraryConsumerProofTest`) in a clean
  detached worktree of the Task 1 commit came back `BUILD SUCCESSFUL in 32s`, config-cache clean (`Configuration
  cache entry stored.`, no problem line), with all 9 new `-Dkettle.*.files` system properties present exactly
  once each on the real test-executor JVM command line.

## Task Commits

1. **Task 1: Re-read Central metadata + POMs, then declare and wire the 9 new probes** - `79b96e15`
   (build(testkit)) — completed in a prior session; verified present at the start of this session via
   `git log --oneline -1 79b96e15` and `git show --stat 79b96e15` (1 file, `kettle-testkit/build.gradle.kts`,
   58 insertions).
2. **Task 2: Run the 9-probe resolution spike and record 131-RESOLUTION-EVIDENCE.md** - `9292c3a2`
   (docs(131-01)) — this session.

No separate plan-metadata commit beyond this SUMMARY's own commit (per this plan's protocol: no
`gsd-tools` state/roadmap/requirements writes, no edits to `.planning/REQUIREMENTS.md`/`ROADMAP.md`/
`STATE.md` — those belong to plan 131-02).

## Files Created/Modified

- `kettle-testkit/build.gradle.kts` - 9 new `resolvableProbe(...)` Configurations, exact-pinned dependencies,
  and 3-point `tasks.test` wiring (Task 1, prior session)
- `.planning/phases/131-foundation-candidate-lock-harness/131-RESOLUTION-EVIDENCE.md` - full measured
  resolution evidence: verdict, version re-check, POM/`.module` declared deps, per-probe resolved manifest
  (9 subsections), prediction-vs-measurement (8 disagreements), flagged-for-later-phases (5 items), clean-tree
  test-task check, raw `printProbeFiles` output
- `.planning/phases/131-foundation-candidate-lock-harness/131-01-SUMMARY.md` - this file

## Decisions Made

- Kept the 9 probes in `kettle-testkit/build.gradle.kts` (not a reverted spike) — Task 1's own planning-locked
  decision, confirmed unchanged.
- `ktorServerTestHostProbe` stays a separate, classpath-only support probe, never folded into
  `ktorServerCoreProbe`'s own sibling list.
- Clikt's headline-filename anomaly (see below) is recorded as measured fact, not corrected or worked around:
  this plan's scope guard forbids any engine/test-file change, and the coordinate itself resolves correctly
  (same bytes, just an unusual on-disk name from the library's own publish metadata).

## Deviations from Plan

**None that required a code fix.** One genuinely surprising measurement, explicitly anticipated and handled
by the plan's own "measurement wins on any disagreement" instruction, not a Rule 1/2/3/4 deviation:

### Measured finding, not an auto-fix

**`cliktProbe`'s real headline file is `clikt-mordant-jvm.jar`, not the predicted `clikt-jvm-5.1.0.jar`.**
- **Found during:** Task 2, Step B/C (resolution spike headline check).
- **What:** `com.github.ajalt.clikt:clikt-jvm:5.1.0`'s own Gradle Module Metadata declares `files[].name =
  "clikt-mordant-jvm.jar"` while `files[].url = "clikt-jvm-5.1.0.jar"` — verified by downloading
  `clikt-jvm-5.1.0.module` directly from `repo1.maven.org` and checking the SHA1 (`78194e6f...`) against the
  actual cached file. The same swap recurs one level down (`clikt-core-jvm:5.1.0`'s own file is
  `clikt-jvm.jar`) and in Mordant (`mordant-jvm:3.0.2`'s own file is `mordant-omnibus-jvm.jar`).
- **Why it is not a wiring defect (Task 1 Step 5) or a taxonomy-4 failure:** The coordinate resolves
  correctly — `BUILD SUCCESSFUL`, correct version, correct `-jvm` JVM variant, no missing artifact. Only the
  local on-disk filename differs from what the coordinate's own artifact ID would suggest. This is upstream
  publish-metadata behavior, not something Kettle's build script or any resolution logic controls.
  No coordinate was swapped and no file was renamed to force a match — per the plan's explicit instruction,
  measurement is recorded as-is.
- **Consequence for the automated Task 2 verify loop:** 8/9 probe/headline pairs print `OK`; `cliktProbe`
  prints `MISSING cliktProbe clikt-jvm-5.1.0.jar` because that literal string never appears in the real
  Gradle output — this is the expected, now fully explained result of the finding above, documented at
  length in `131-RESOLUTION-EVIDENCE.md`'s `## Verdict`, per-probe `### cliktProbe` table, `## Prediction vs
  measurement` item 1, and `## Flagged for later phases` item (e). Phase 132's own cliktProbe-based smoke
  test must identify files by their real measured names (or by `ResolvedArtifactResult`/
  `ComponentArtifactIdentifier`, not `File.name` prefix matching), never assume the coordinate's artifact ID
  appears in the filename.
- **Files modified:** none (evidence-only).
- **Verification:** SHA1/size cross-check against the coordinate's own published `.module` file; reproduced
  deterministically (not a cache artifact) by curling the same `.module` fresh from Central.
- **Committed in:** `9292c3a2` (evidence file).

Seven smaller prediction-vs-measurement disagreements (extra Ktor/Arrow/Kotest/MockK siblings, two new
version-drift pairs beyond the already-known Arrow one, one metadata-signal miss on
`kotlinx-coroutines-jdk8`) are recorded in the evidence file's own `## Prediction vs measurement` section —
none required any build-script or test-file change, consistent with this plan's scope guard.

---

**Total deviations:** 0 auto-fixed, 1 measured-and-disclosed finding (the Clikt/Mordant filename swap) plus 7
smaller recorded disagreements.
**Impact on plan:** None of these required touching the build script beyond what Task 1 already committed,
or any test/engine file. All are classpath-presence observations for Phase 132/133 to design around.

## Issues Encountered

- `git worktree list` showed 2 worktrees after this plan's own worktree was removed (`git worktree remove
  --force`), not 1 as the plan's literal acceptance text expects — the second is a different concurrent
  session's own pre-existing worktree (`.../scratchpad/136-02/wt`), unrelated to and untouched by this plan,
  per the shared-worktree-foreign-dirty-files skill. Disclosed in the evidence file's `## Clean-tree
  test-task check` section rather than silently treated as a pass or a defect.
- Foreign dirty files in the live tree at the start of this session (per the plan's own Step 0 disclosure
  requirement, recorded by the prior session in `/private/tmp/claude-501/kettle-131/131-01-foreign-dirty.txt`):
  480 lines / roughly 45 files, matching the plan's protocol's own "~45 files" estimate (compiler-plugin test
  files, `kettle-tasty-emitter`/`kettle-util` sources, `ScalaOracle.kt`/`ScalaVersions.kt`, etc.). None were
  staged, stashed, reset, or touched by either task in this plan; `git status --short` at the end of this
  session still shows only this plan's own files plus two unrelated untracked notes
  (`.planning/notes/2026-11-07-ci-jest-czerwone.md`, `.planning/notes/2026-11-07-wlasny-framework-do-testow.md`).

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phases 132 and 133 can read `System.getProperty("kettle.<lib>Jvm.files")` for all 9 new probes without
  editing `kettle-testkit/build.gradle.kts`.
- `131-RESOLUTION-EVIDENCE.md` gives Phase 132/133 the real, measured sibling/denylist/metadata tables and —
  most importantly for Phase 132's own Clikt smoke test — the exact real filenames to match against instead
  of the coordinate-derived names the research predicted.
- `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, and `.planning/STATE.md` remain untouched by this plan
  (confirmed: `BOOKKEEPING_DIFF_LINES=0` against base SHA `2872fab2`, and `COMMUNITY2-01` is still unticked in
  `REQUIREMENTS.md`) — plan 131-02 ticks it.

## Self-Check: PASSED

- `git log --oneline -1 79b96e15` → found, matches Task 1's cited commit (`build(testkit): add resolvable
  probes for the second real-library sweep`).
- `git log --oneline -1 9292c3a2` → found, matches Task 2's cited commit (`docs(131-01): record second-sweep
  probe resolution evidence`).
- `[ -f .planning/phases/131-foundation-candidate-lock-harness/131-RESOLUTION-EVIDENCE.md ]` → FOUND.
- All 10 required headings present verbatim; `### <probeName>` count = 9; `arrow-core-jvm` and `2.2.3` both
  present; `JEP 451` present; `PHASE131-RESOLUTION: PASS` line present.
- Bookkeeping-untouched check printed `BOOKKEEPING_DIFF_LINES=0` against base SHA `2872fab217b44dfdc8ebe0cbe80b14beac90aaff`,
  and `grep -cF -- '- [ ] **COMMUNITY2-01**' .planning/REQUIREMENTS.md` printed `1` (still unticked).
- The one expected `MISSING cliktProbe clikt-jvm-5.1.0.jar` line from the official Task 2 verify loop is the
  correctly-measured, fully-documented Clikt filename finding described above — not an unexplained failure.

---
*Phase: 131-foundation-candidate-lock-harness*
*Completed: 2026-11-07*
