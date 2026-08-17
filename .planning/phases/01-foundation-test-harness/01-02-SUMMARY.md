---
phase: 01-foundation-test-harness
plan: 02
subsystem: testing
tags: [scala3, dotc, junit5, classloader-isolation, tasty, gradle]

# Dependency graph
requires:
  - phase: 01-foundation-test-harness (Plan 01)
    provides: kettle-testkit module scaffold, gradle/libs.versions.toml catalog
provides:
  - scalaOracle Gradle configuration selecting Scala 3 version via -PscalaTestVersion, isolated from the test compile/runtime classpath
  - ScalaOracle object — classloader-isolated, reflective dotty.tools.dotc.Driver wrapper compiling Scala 3 source in-process and returning a structured ScalaCompileResult
  - ScalaFixtures — hand-written placeholder Scala 3 source (case class + companion + sealed trait) standing in for Kettle-emitted TASTY until Phase 2+
  - ScalaInterop — Kotlin<->Scala collection bridges (toScalaList, toKotlinList) for tasty-query call sites
  - ScalaOracleSmokeTest proving positive compile, negative compile, and version-selection behavior on both matrix legs
affects: [01-foundation-test-harness (Plans 03-04 build tier-2/tier-3 harness code on this oracle), 02-tasty-emitter-core (every later phase verifies emitted TASTY against this real compiler)]

# Tech tracking
tech-stack:
  added: [scala3-compiler_3 (3.8.4 / 3.3.8, oracle-only), scala3-library_3 (oracle-only), dotty.tools.dotc.Driver via reflection]
  patterns:
    - "Gradle resolvable configuration (scalaOracle) kept out of testImplementation/testRuntimeOnly so a transitive Scala dependency (tasty-query's scala3-library) can never silently swap which compiler version the CI matrix leg actually exercises"
    - "In-process compiler invocation via isolated URLClassLoader (parent = platform classloader) + reflection only — zero compile-time dotty.* imports in Kotlin sources"
    - "Version selection threaded end-to-end: Gradle project property -> configuration dependency coordinate -> system property -> ScalaOracle.scalaVersion, provable from the resolved jar file name at test time"

key-files:
  created:
    - kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt
    - kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaFixtures.kt
    - kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaInterop.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/ScalaOracleSmokeTest.kt
  modified:
    - kettle-testkit/build.gradle.kts

key-decisions:
  - "No deviations from plan text were needed — plan's literal file content compiled and passed verification as written, including the Collection.toScalaList primary form (no @Suppress fallback needed)"

patterns-established:
  - "Tier-3 acceptance oracle pattern: real compiler in an isolated classloader driven entirely through reflection, invoked as a JUnit fixture rather than a subprocess, for sub-20s in-process compile/execute round trips"

requirements-completed: [INFRA-03]

# Metrics
duration: 6min
completed: 2026-08-01
---

# Phase 1 Plan 2: Scala 3 Acceptance Oracle (ScalaOracle) Summary

**In-process, classloader-isolated `dotty.tools.dotc.Driver` wrapper (`ScalaOracle`) that compiles hand-written Scala 3
fixtures at a CI-matrix-selected version and reports structured pass/fail with error counts, proven to both pass and
fail correctly on Scala 3 3.8.4 and 3.3.8.**

## Performance

- **Duration:** 6 min
- **Started:** 2026-08-01T15:44:42Z
- **Completed:** 2026-08-01T15:50:00Z (approx)
- **Tasks:** 3 completed
- **Files modified:** 5 (1 build file rewritten, 4 new Kotlin source/test files)

## Accomplishments

- `kettle-testkit/build.gradle.kts` now resolves a dedicated `scalaOracle` configuration to exactly the version named by
  `-PscalaTestVersion` (defaulting to 3.8.4), deliberately isolated from `testImplementation`/`testRuntimeOnly` so
  tasty-query's transitive `scala3-library_3:3.8.3` can never contaminate which compiler the CI matrix leg actually runs
- `ScalaOracle.compile()` drives `dotty.tools.dotc.Driver` entirely through reflection inside an isolated
  `URLClassLoader` (parent = platform classloader) — zero `dotty.*` compile-time imports anywhere in Kotlin sources
- `ScalaFixtures.PLACEHOLDER_SOURCE` (case class + companion + two-child sealed trait) compiles successfully and writes
  a real `Placeholder.tasty` next to `Placeholder.class`
- A deliberately broken source (`val x: Int = "not an int"`) is correctly rejected: `success=false`, `errorCount>=1` —
  the oracle demonstrably fails, not only passes
- `ScalaOracle.scalaVersion` and the resolved `scala3-compiler_3`/`scala3-library_3` jar file names are asserted to
  match `-PscalaTestVersion` exactly, on both matrix legs
- Full smoke suite green on both legs well inside the 120s feedback-latency budget: 3.8.4 leg ~19.9s wall clock (cold),
  3.3.8 leg ~13.2s wall clock

## Task Commits

Each task was committed atomically:

1. **Task 1: Wire the scalaOracle configuration and matrix-version selection into kettle-testkit** - `cd7f5f8` (feat)
2. **Task 2: Add the placeholder Scala 3 fixture source and Scala collection interop helpers** - `759237f` (feat)
3. **Task 3: Implement the classloader-isolated ScalaOracle and prove it can pass and fail** - TDD: `b56b57b` (test,
   RED) -> `9e1cfcf` (feat, GREEN)

**Plan metadata:** (pending — this commit)

_Note: Task 3 followed strict TDD per user preference — the smoke test was written and confirmed to fail (Unresolved
reference 'ScalaOracle') before `ScalaOracle.kt` was implemented._

## Files Created/Modified

- `kettle-testkit/build.gradle.kts` - `scalaOracle` resolvable configuration, `-PscalaTestVersion` selection, test JVM
  system properties (`kettle.scalaOracle.classpath`, `kettle.scalaOracle.version`)
- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt` - Classloader-isolated `compile()` (structured
  `ScalaCompileResult`) and `invokeObjectMethod()` (execute half of the tier-3 round trip)
- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaFixtures.kt` - Placeholder Scala 3 fixture source
  (`Placeholder` case class + companion, `Marker`/`MarkerA`/`MarkerB` sealed trait) plus path constants for its emitted
  `.tasty`/`.class`
- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaInterop.kt` - `toScalaList()` / `toKotlinList()` Kotlin<->
  Scala collection bridges for tasty-query call sites
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/ScalaOracleSmokeTest.kt` - Version-selection, positive-compile, and
  negative-compile assertions

## Decisions Made

- None beyond the plan's own content — the plan's literal Kotlin source for all four files compiled and passed every
  acceptance criterion as written, including the primary (non-`@Suppress`) form of `toScalaList`, so no fallback branch
  was needed.

## Deviations from Plan

None - plan executed exactly as written. Task 3 used the TDD discipline the task's `tdd="true"` attribute and the user's
stated project-wide preference both call for: test written first, confirmed to fail for the right reason
(`Unresolved reference 'ScalaOracle'`), then the implementation made it pass.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required. The oracle resolves its own jars from Maven Central via the existing
Gradle setup; no credentials or manual dashboard steps needed.

## Next Phase Readiness

- `ScalaOracle` and `ScalaFixtures` are ready for Plans 03/04 of this phase to build tier-2 (Kotlin-source) and tier-3
  (round-trip TASTY) harness layers directly on top of
- The version-selection mechanism (`-PscalaTestVersion` -> `scalaOracle` configuration -> system properties ->
  `ScalaOracle.scalaVersion`) is proven end-to-end on both CI matrix legs, so INFRA-01's two-Scala-version matrix now
  actually exercises two different compilers, not just two labels
- No blockers identified for the remainder of Phase 1

---
*Phase: 01-foundation-test-harness*
*Completed: 2026-08-01*

## Self-Check: PASSED

All 5 claimed created/modified files verified present on disk (build.gradle.kts, ScalaOracle.kt, ScalaFixtures.kt,
ScalaInterop.kt, ScalaOracleSmokeTest.kt). All 4 task commit hashes (`cd7f5f8`, `759237f`, `b56b57b`, `9e1cfcf`)
verified present in `git log`.
