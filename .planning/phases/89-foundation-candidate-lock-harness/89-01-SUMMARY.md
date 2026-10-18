---
phase: 89-foundation-candidate-lock-harness
plan: 01
subsystem: testing
tags: [gradle, maven-central, kotlinx-serialization, jackson, moshi, exposed, kotlinx-collections-immutable, kotlin-logging, kotlinx-html, koin, kotlinx-coroutines-core]

# Dependency graph
requires: []
provides:
  - 9 new resolvable `*Probe` Gradle Configurations in kettle-testkit/build.gradle.kts, each pinned to an
    exact Maven Central version literal and wired into tasks.test's CommandLineArgumentProvider
  - A real, measured 10-probe Gradle resolution spike (89-RESOLUTION-EVIDENCE.md) proving every locked
    candidate resolves to its correct JVM headline jar, with the full sibling classpath classified by
    denylist status and real @Metadata presence
affects: [90-sweep-wave-1, 91-sweep-wave-2, 92-sweep-wave-3, 89-02-closing]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Resolvable, non-consumable Gradle Configuration per real-library probe, wired into tasks.test via
      inputs.files/.withPropertyName + a configuration-time-captured val + one -Dkettle.<lib>Jvm.files=
      CommandLineArgumentProvider line (exact atomicfuProbe shape, now 16 total probes)"

key-files:
  created:
    - .planning/phases/89-foundation-candidate-lock-harness/89-RESOLUTION-EVIDENCE.md
    - .planning/phases/89-foundation-candidate-lock-harness/89-01-SUMMARY.md
  modified:
    - kettle-testkit/build.gradle.kts

key-decisions:
  - "All 9 new coordinate pins re-verified live against repo1.maven.org/maven-metadata.xml at execution
    time and matched 89-RESEARCH.md's pins exactly (including correctly rejecting
    kotlinx-serialization-json-jvm:1.12.0-RC as not-GA) -- no coordinate swap needed."
  - "kotlinxCoroutinesCoreProbe pinned to the literal 1.11.0, NOT the libs.versions.toml catalog accessor
    (which pins 1.8.0 for kettle-coroutines-runtime) -- the divergence is recorded, not reconciled, per the
    plan's own scope guard; Phase 92 owns reconciliation."
  - "kotlinxDatetimeProbe (10th candidate) left completely untouched -- its existing 0.8.0 pin is reused,
    not re-pinned, per the plan's explicit instruction."
  - "Both scoped-test-run failures (DataObjectFixtureTest, RequestBodyFixtureTest) were reproduced
    byte-for-byte on the phase's own pre-phase base commit in a disposable detached worktree before being
    excluded as pre-existing, per kettle-gradle-build-hygiene's 'Attributing gate failures' rule."

patterns-established: []

requirements-completed: []

# Metrics
duration: ~55min (resumed once after a rate-limit interruption immediately after Task 1's edits landed in
  the working tree, uncommitted; resumed from a coordinator-verified working-tree state rather than redoing
  the edits)
completed: 2026-10-18
---

# Phase 89 Plan 01: Foundation Candidate Lock & Harness Summary

**Added 9 new Maven-Central-pinned Gradle probe Configurations to `kettle-testkit/build.gradle.kts`
(kotlinx-serialization-json, jackson-module-kotlin, moshi-kotlin, exposed-core,
kotlinx-collections-immutable, kotlin-logging, kotlinx-html, koin-core, kotlinx-coroutines-core) and proved
via a real Gradle resolution spike that all 10 locked sweep candidates (these 9 plus the pre-existing
kotlinx-datetime probe) resolve to their correct JVM headline jars, with the full resolved sibling classpath
recorded and classified.**

## Performance

- **Duration:** ~55 min of active execution (interrupted once by a rate limit right after Task 1's edits
  were applied to the working tree, before any commit; resumed from the coordinator-verified uncommitted
  state rather than redoing the edits)
- **Completed:** 2026-10-18
- **Tasks:** 2/2 completed
- **Files modified:** 1 (`kettle-testkit/build.gradle.kts`); 2 created (`89-RESOLUTION-EVIDENCE.md`,
  `89-01-SUMMARY.md`)

## Accomplishments

- `kettle-testkit/build.gradle.kts` now declares 9 new resolvable, non-consumable probe Configurations,
  each pinned to an exact version literal re-verified live against `repo1.maven.org` immediately before
  editing, and wired into `tasks.test`'s three required spots (`inputs.files`, a configuration-time-captured
  `val`, and a `-Dkettle.<lib>Jvm.files=` line in the shared `CommandLineArgumentProvider`) — exactly
  mirroring the existing `atomicfuProbe` pattern.
- Ran a real, sequential 10-probe `./gradlew :kettle-testkit:dependencies` resolution for every locked
  candidate plus a throwaway `printProbeFiles` init-script task (never committed) to capture every exact
  resolved filename, and classified every sibling jar by `KotlinJarClassifier`'s denylist and real
  `@Metadata` presence (measured via `unzip -l | grep .kotlin_module` against the real jar in the Gradle
  cache).
- Confirmed all 10 headline jars are the correct JVM variant (zero `-js`/`-wasm`/`-native`/`-metadata`/
  `-iosarm`/`-linux` variant jars anywhere).
- Found two real divergences from 89-RESEARCH.md's predicted sibling table: `moshi-1.15.2.jar` (the plain
  "Java core" moshi jar, not `moshi-kotlin`) genuinely carries Kotlin `@Metadata`
  (`META-INF/moshi.kotlin_module` plus two Kotlin-compiled extension classes); `koin-core-jvm` pulls a
  third Touchlab sibling, `stately-strict-jvm-2.1.0.jar`, beyond the two the research predicted.
- Ran the scoped `:kettle-testkit:test --rerun`: configuration-cache clean (only
  "Configuration cache entry stored." printed, no cache-problem line), 293 tests / 2 failures / 0 errors /
  1 skipped. Both failures (`DataObjectFixtureTest`, `RequestBodyFixtureTest`) are named in the project's
  own standing pre-existing-failure baseline and were re-confirmed byte-for-byte on the phase's own base
  commit in a disposable detached worktree — zero new failures from this plan's 9 new probes.

## Task Commits

Each task was committed atomically:

1. **Task 1: Declare and wire the 9 new candidate probes in kettle-testkit/build.gradle.kts** -
   `f13991ab` (feat)
2. **Task 2: Run the 10-probe resolution spike and record the measured manifest** - `53408896` (docs)

**Plan metadata:** this commit (docs: complete plan) — to follow after this SUMMARY is written.

## Files Created/Modified

- `kettle-testkit/build.gradle.kts` - 9 new `*Probe` Configurations, dependency pins, and `tasks.test`
  wiring (95 lines added)
- `.planning/phases/89-foundation-candidate-lock-harness/89-RESOLUTION-EVIDENCE.md` - the measured
  per-candidate resolution manifest, denylist/`@Metadata` classification, prediction-vs-measurement
  divergences, flagged cross-phase items, and the scoped test-run evidence (314 lines)

## Decisions Made

- All 9 coordinate pins were re-verified live against `repo1.maven.org/maven-metadata.xml` at execution
  time; none required a swap (the plan's own pins all matched the live metadata, including correctly
  recognizing `kotlinx-serialization-json-jvm:1.12.0-RC` as an RC not adopted over `1.11.0`).
- `kotlinxCoroutinesCoreProbe` pinned to the literal `1.11.0`, intentionally not using the
  `libs.versions.toml` catalog accessor (which pins `1.8.0` for `kettle-coroutines-runtime`) — the
  divergence is recorded in the evidence file as flagged-not-decided, per the plan's explicit instruction
  that Phase 92 owns reconciliation.
- `kotlinxDatetimeProbe` (the 10th locked candidate) was left completely untouched, per the plan's explicit
  instruction — its existing `0.8.0` pin is reused as-is.

## Deviations from Plan

None — plan executed exactly as written. The two scoped-test-run failures were anticipated by the plan's
own Step E instructions (reproduce on the phase base before excluding) and handled exactly as specified,
not as an unplanned deviation.

## Issues Encountered

- The session was interrupted by a rate limit immediately after Task 1's Gradle-script edits were applied
  to the working tree but before any verification or commit. The coordinator independently confirmed the
  working-tree state was already correct and complete before handing back; execution resumed by verifying
  (not redoing) those edits against the plan's own `<acceptance_criteria>`, then proceeding to commit and to
  Task 2.
- `grep -F` with a pattern beginning `-D` (e.g. `-Dkettle.koinCoreJvm.files=...`) was initially misparsed by
  this sandbox's `ugrep -G` wrapper as an option flag (`invalid argument -D ACTION`), matching a known
  wrapper quirk documented in `kettle-gradle-build-hygiene`. Fixed by adding `--` before the pattern
  (`grep -F -- '-Dkettle...'`); not a defect in the build script.
- A markdown line-wrap in the first draft of `89-RESOLUTION-EVIDENCE.md` split the literal string
  `kotlinxCoroutinesCore = "1.8.0"` across two lines, causing the acceptance-criteria grep for that exact
  substring to miss. Caught by re-running the plan's own verify command before committing; fixed by
  rewording the sentence to keep the literal contiguous on one line.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Plans 90, 91, and 92 (the sweep waves) can now read
  `System.getProperty("kettle.<lib>Jvm.files")` for all 10 locked candidates without touching
  `kettle-testkit/build.gradle.kts` again.
- `89-RESOLUTION-EVIDENCE.md` carries three flagged cross-phase items for Phase 92 to resolve: the
  exposed-core-transitive vs. directly-pinned `kotlinx-datetime-jvm` version divergence, the
  `kotlinxCoroutinesCoreProbe` 1.11.0 vs. `libs.versions.toml` 1.8.0 pin divergence, and the (now
  three-not-two) Touchlab `stately-*-jvm` siblings under `koin-core-jvm` for Phase 91's own Koin plan.
- No blockers. Plan 89-02 (the closing plan) owns REQUIREMENTS.md, ROADMAP.md, STATE.md's requirement
  ticks, and the shared acceptance-template artifact — none of which this plan touched.

---
*Phase: 89-foundation-candidate-lock-harness*
*Completed: 2026-10-18*

## Self-Check: PASSED

- Commit `f13991ab` found in `git log --oneline --all`
- Commit `53408896` found in `git log --oneline --all`
- `kettle-testkit/build.gradle.kts` exists
- `.planning/phases/89-foundation-candidate-lock-harness/89-RESOLUTION-EVIDENCE.md` exists
- `.planning/phases/89-foundation-candidate-lock-harness/89-01-SUMMARY.md` exists
