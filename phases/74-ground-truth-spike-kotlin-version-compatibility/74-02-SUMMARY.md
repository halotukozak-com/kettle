---
phase: 74-ground-truth-spike-kotlin-version-compatibility
plan: 02
subsystem: testing
tags: [gradle, kotlin-gradle-plugin, kotlin-compiler, version-matrix, context-parameters, multi-dollar-interpolation]

# Dependency graph
requires:
  - phase: 74-ground-truth-spike-kotlin-version-compatibility (plan 01)
    provides: "The sibling, API-shape-only measurement of kettle-compiler-plugin against the raw
      kotlin-compiler SPI (dev.zacsweers.kctfork-adjacent), run in parallel in its own worktree"
provides:
  - "Real Gradle-9.6.1-wrapper measurement of ROADMAP SC1's literal
    ':kettle-compiler-plugin:compileKotlin -PkotlinVersion=<V>' command for 1.9.25 and 2.0.21"
  - "Per-module (12 modules x main+test x {2.4.0, 2.0.21, 1.9.25}) lockstep compile census, with
    Gradle-vs-KGP tooling failures proven absent (KGP applies cleanly to Gradle 9.6.1 at both older
    versions) and real Kotlin-source failures isolated to exactly 3 independent root causes"
  - "Confirmation that the -PkotlinVersion single-knob design genuinely moves the Kotlin Gradle
    Plugin, proven via printResolvedVersions' kettleKotlinGradlePluginStdlib= line on all 3 legs"
affects: [75-kotlin-version-ci-matrix, 77-version-matrix-scoping]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Module-graph lockstep census: run compileKotlin+compileTestKotlin+printResolvedVersions
      --continue once per Kotlin version, classify each module MAIN/TEST as SUCCESS/FAILED/
      NOT-REACHED/NO-SOURCE by parsing the '> Task :module:task [STATUS]' lines, and trace
      NOT-REACHED back to each module's own project(\":...\") dependency declarations rather than
      assuming cascade"

key-files:
  created:
    - .planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-02-module-graph-lockstep.txt
    - .planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-02-scratch-build-edits.patch
  modified: []

key-decisions:
  - "Both literal SC1 commands and both full-graph runs for 1.9.25/2.0.21 classified as
    COMPILE-FAILED, not CONFIG-FAILED: KGP 1.9.25 and 2.0.21 both apply to Gradle 9.6.1 without any
    tooling-layer failure (printResolvedVersions' kettleKotlinGradlePluginStdlib= line confirms the
    override took effect on every leg that reached execution); every failure is either a real
    Kettle-source incompatibility or a per-module Gradle-API-classpath-metadata mismatch"
  - "Task 2's scratch-worktree Gradle-downgrade peeling was skipped entirely (KSPIKE03-SCRATCH-NEEDED:
    no) because neither Kotlin version's Gradle-9.6.1 run was CONFIG-FAILED -- the plan's own
    precondition for that step was never met"
  - "Traced every NOT-REACHED module back to its own project(\":...\") build.gradle.kts dependency
    declarations rather than assuming a blanket cascade, confirming kettle-util (zero project
    dependencies, root of the main-sourceSet graph) is the single chokepoint for
    mapper/tasty-emitter/metadata-frontend/compiler-plugin/consumer, and that
    kettle-runtime/kettle-coroutines-runtime are blocked transitively via the kettleConsumerTool
    configuration consuming kettle-consumer's (also-blocked) output, not via a direct compileKotlin
    classpath edge"

requirements-completed: [KSPIKE-03, KSPIKE-01]

# Metrics
duration: 25min
completed: 2026-10-08
---

# Phase 74 Plan 02: Module-Graph Lockstep Compile Census Summary

**Ran ROADMAP SC1's literal `-PkotlinVersion=1.9.25`/`=2.0.21` commands plus a full 12-module
compileKotlin/compileTestKotlin sweep on the real Gradle 9.6.1 wrapper, proving the Kotlin Gradle
Plugin itself applies cleanly at both older versions while isolating 3 independent real
Kotlin-source incompatibilities (kettle-util's `context(...)` parameters, kettle-model-test/
kettle-testkit's `$$"..."` multi-dollar interpolation, and kettle-gradle-plugin's
Gradle-9.6.1-API-jar-metadata-vs-older-KGP mismatch) from a tooling-application failure that never
actually occurred.**

## Performance

- **Duration:** 25 min
- **Started:** 2026-10-08T13:59:00+02:00 (approx.)
- **Completed:** 2026-10-08T14:25:00+02:00 (approx.)
- **Tasks:** 2
- **Files modified:** 2 (both newly created evidence files; zero real-checkout files touched)

## Accomplishments

- Measured, for real, both of ROADMAP SC1's literal
  `./gradlew :kettle-compiler-plugin:compileKotlin -PkotlinVersion=<V>` commands on Gradle 9.6.1 for
  `V=1.9.25` and `V=2.0.21`: both reach real compilation (no Gradle-vs-KGP config failure) and both
  fail on the identical `kettle-util` source file before ever reaching
  `:kettle-compiler-plugin:compileKotlin` itself.
- Ran a full `compileKotlin compileTestKotlin printResolvedVersions --continue` sweep for the 2.4.0
  baseline (all green) plus 1.9.25 and 2.0.21 (4 task failures each, same 4 tasks on both legs),
  producing a complete 12-module x {main,test} x 3-version census (72 cells, 36 MAIN + 36 TEST
  lines) with every `NOT-REACHED` cell traced to a concrete `project(":...")` dependency edge.
- Separated the one genuine Gradle-9.6.1-vs-older-KGP tooling interaction (Gradle's own
  `gradle-api-9.6.1.jar` ships `.kotlin_module` metadata version 2.2.0, unreadable by KGP
  1.9.25/2.0.21's bundled compiler, breaking only `kettle-gradle-plugin`) from the two genuine
  Kettle-source forward-compatibility gaps that would recur on any Gradle version.
- Confirmed, via Task 2's own stated precondition, that the scratch-worktree Gradle-downgrade step
  was unnecessary -- both Kotlin versions' Gradle 9.6.1 runs were COMPILE-FAILED, never
  CONFIG-FAILED, so the measurement never needed an older Gradle to separate tooling from source
  failures.

## Task Commits

Both tasks' evidence was gathered together and committed as a single evidence-writing commit (Task
1's measurement work and Task 2's "skip the scratch step, write the interpretation" work both landed
in the same `## Machine-readable` / `## Interpretation` sections of one file, per the plan's own
Task 2 instructions):

1. **Task 1 + Task 2: Module-graph lockstep compile census** - `056364ec` (docs)

**Plan metadata:** this SUMMARY.md's own commit (pending, see below)

_Note: no code was written in this plan -- it is a pure measurement/evidence plan, so there is no
TDD RED/GREEN/REFACTOR sequence._

## Files Created/Modified

- `.planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-02-module-graph-lockstep.txt` -
  Full evidence transcript: setup, both literal SC1 runs, all three full-graph runs' per-module
  tables, interpretation, and the complete machine-readable block.
- `.planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-02-scratch-build-edits.patch` -
  Single comment line (`# no scratch edits needed`); no scratch Gradle downgrade was required.

## Decisions Made

See `key-decisions` in frontmatter. In short: both older-KGP legs are COMPILE-FAILED not
CONFIG-FAILED on Gradle 9.6.1 (the `-PkotlinVersion` knob genuinely works), so the scratch-worktree
peeling step was correctly skipped per its own stated precondition, and every `NOT-REACHED` module
was verified against its actual `build.gradle.kts` `project(":...")` declarations rather than assumed.

## Deviations from Plan

None - plan executed exactly as written. Task 2's scratch-worktree branch was never entered because
its own precondition ("If BOTH ... are not CONFIG-FAILED, skip steps 1-3") was met, which is the
plan's own designed behavior, not a deviation.

## Issues Encountered

None. All 5 measurement Gradle invocations (2 literal + 3 full-graph) completed cleanly within the
dedicated detached worktree; no Maven Central 429s, no daemon issues beyond one informational "daemon
could not be reused" message on the very first invocation (expected cold-start behavior, not a
failure).

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 75 (Kotlin version CI matrix) now has concrete, real-measured per-module expectations for
  any Gradle-9.6.1-based 1.9.25/2.0.21 leg against this commit: expect exactly 4 module failures
  (`kettle-util`, `kettle-model` test-only, `kettle-testkit`, `kettle-gradle-plugin`) with 6 further
  modules NOT-REACHED as a direct consequence, not independent defects.
- Phase 77 (or whichever phase owns version-matrix scoping) has a concrete, named candidate for
  exclusion or remediation: `kettle-gradle-plugin` cannot build against Gradle 9.6.1 with KGP
  <~2.1-ish regardless of any Kettle-source fix, because the incompatibility is in Gradle's own API
  jar's metadata version, not Kettle's code.
- No blockers for plan 74-03/74-04/74-05 (bookkeeping deliberately deferred to 74-05 per this
  plan's own `<verification>` section and this project's standing multi-plan-phase discipline).

---
*Phase: 74-ground-truth-spike-kotlin-version-compatibility*
*Completed: 2026-10-08*

## Self-Check: PASSED

- FOUND: `.planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-02-module-graph-lockstep.txt`
- FOUND: `.planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-02-scratch-build-edits.patch`
- FOUND: commit `056364ec` (evidence commit, verified via `git log --oneline --all`)
