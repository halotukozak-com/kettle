---
phase: 50-kettle-runtime-real-type-bindings-future-adapter
plan: 01
subsystem: infra
tags: [gradle, scala3, kotlin, configuration-cache, kettle-runtime]

# Dependency graph
requires: []
provides:
  - "A working :kettle-runtime Gradle module: Gradle's built-in scala plugin co-applied with kotlin.jvm,
     scalaVersion wired to gradle.properties/-PscalaTestVersion, both Scala legs green under the persisted
     configuration cache"
  - "checkRuntimePurity task wired into :kettle-runtime:check, proven (not just clean-passing) to fail on a
     kotlinx-coroutines test dependency and on a project dependency"
  - "A measured, in-repo answer to 50-RESEARCH.md Open Questions 1 and 2, recorded in
     evidence/50-01-build-spike.txt"
affects: [50-02, 50-03, 50-04]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "scala { scalaVersion = <local val NOT named scalaVersion> } co-applied with id(\"org.jetbrains.kotlin.jvm\")
       for Scala-main / Kotlin-test modules; the local val must not shadow the extension property name or Gradle
       reports circular evaluation"
    - "checkRuntimePurity: single files(...) FileCollection over the module's four classpaths (never a captured
       List<Configuration>, which fails to load from the configuration cache), forbidden-artifact list and
       ProjectDependency scan both captured at configuration time, violation thrown from doLast"

key-files:
  created:
    - kettle-runtime/build.gradle.kts
    - kettle-runtime/src/main/scala/dev/kettle/runtime/Ping.scala
    - kettle-runtime/src/test/kotlin/dev/kettle/runtime/PingTest.kt
    - .planning/phases/50-kettle-runtime-real-type-bindings-future-adapter/evidence/50-01-build-spike.txt
  modified:
    - settings.gradle.kts

key-decisions:
  - "Primary scala-plugin path measured PASS in this repo on both Scala legs under the persisted
     configuration cache -- no fallback (ScalaOracle-style dotc invocation) needed"
  - "No kctfork / kotlin-compiler dependency in kettle-runtime: both pull kotlinx-coroutines-core-jvm onto
     testRuntimeClasspath transitively, which would violate SC1's purity constraint; deferred to 50-02's own
     approach with the real pinned kotlinc"
  - "checkRuntimePurity scans exactly compileClasspath/runtimeClasspath/testCompileClasspath/
     testRuntimeClasspath, never every configuration -- the Kotlin Gradle Plugin's own toolchain
     configurations legitimately carry kotlinx-coroutines and would false-fire a broader scan"
  - "SUSPEND-06 intentionally NOT marked complete anywhere (REQUIREMENTS.md untouched) -- this plan only
     stands up the module and its purity guard; the real Continuation/CoroutineSuspended bindings land in
     50-02"

patterns-established:
  - "checkRuntimePurity guard shape mirrors kettle-consumer-support's checkConsumerSupportPurity: same
     FileCollection-over-four-classpaths configuration-cache-safe idiom, same doLast-time throw"

requirements-completed: []  # SUSPEND-06 intentionally NOT ticked -- see key-decisions; bookkeeping deferred to 50-04

# Metrics
duration: 35min
completed: 2026-09-24
---

# Phase 50 Plan 01: Wave 0 kettle-runtime Build Spike Summary

**Stood up `:kettle-runtime` (first Scala-source module in the repo) with Gradle's built-in scala plugin
co-applied with kotlin.jvm, proved it on both Scala legs under the persisted configuration cache, and added a
`checkRuntimePurity` guard proven (via two real, reverted violations) to fail if the module ever resolves
kotlinx-coroutines or gains a project dependency.**

## Performance

- **Duration:** ~35 min
- **Started:** 2026-09-24T09:35:00Z (approx, first commit)
- **Completed:** 2026-09-24T09:45:00Z (approx)
- **Tasks:** 2
- **Files modified:** 5 (4 created, 1 modified)

## Accomplishments
- `:kettle-runtime` included in `settings.gradle.kts`, builds Scala 3 main sources and Kotlin JUnit5 test
  sources, `Ping.pong()` called directly from a Kotlin test across the language boundary
- Configuration cache genuinely reused on an identical second `:kettle-runtime:test` run
  (`Configuration cache entry reused.`)
- Both Scala legs (LTS 3.3.8 default, latest 3.9.0 via `-PscalaTestVersion`) pass with 0 failures/errors,
  each resolving its own `scala3-library_3` coordinate automatically via the `scala { scalaVersion = ... }`
  extension property
- `checkRuntimePurity` wired into `:kettle-runtime:check`, proven to genuinely fail (not just pass on a clean
  tree) on both a `kotlinx-coroutines-core-jvm` test dependency and a `project(":kettle-model")` dependency,
  then cleanly reverted for each

## Task Commits

Each task was committed atomically (TDD RED/GREEN folded into the task's own measurement step per the plan):

1. **Task 1: Wave 0 smoke-build spike** - `07c1e49e` (build) + `ec90600a` (docs)
2. **Task 2: checkRuntimePurity guard** - `aeeaa18e` (build) + `b97a9472` (docs)

_Note: no separate plan-metadata commit was made per this plan's own `important_context` instruction to skip
the workflow's STATE.md/ROADMAP.md/REQUIREMENTS.md-mutating gsd-tools steps; STATE.md is hand-edited below
instead of via a `gsd-tools commit` bundling step._

## Files Created/Modified
- `settings.gradle.kts` - appended `"kettle-runtime",` as the last `include(...)` entry, nothing else touched
- `kettle-runtime/build.gradle.kts` - scala + kotlin.jvm module, `runtimeScalaVersion`/`kotlinVersion` read via
  `findProperty(...)` (never literals), `checkRuntimePurity` task wired into `check`
- `kettle-runtime/src/main/scala/dev/kettle/runtime/Ping.scala` - throwaway smoke object (`Ping.pong()`),
  removed in 50-02
- `kettle-runtime/src/test/kotlin/dev/kettle/runtime/PingTest.kt` - throwaway Kotlin JUnit5 test calling
  `Ping.pong()` across the Scala/Kotlin boundary, removed in 50-02
- `.planning/phases/50-kettle-runtime-real-type-bindings-future-adapter/evidence/50-01-build-spike.txt` -
  full RED/GREEN, both configuration-cache runs, both Scala legs, resolved `scala3-library_3` coordinates,
  and the purity guard's clean run plus both real violation-and-revert transcripts; `## Machine-readable`
  block with all 13 `SPIKE-`/`PURITY-`/`COROUTINES-HITS-` keys

## Decisions Made
- Primary scala-plugin path (measured working by the planner in a standalone scratch build) was re-measured
  in this actual repo, with its own `subprojects {}` block and ten other modules present, and PASSED — no
  fallback was needed, so the ScalaOracle-style `dotty.tools.dotc.Driver` fallback from
  50-RESEARCH.md was not built
- Deliberately omitted `kctfork`/`kotlin-compiler` from `kettle-runtime`'s own dependencies (both pull
  `kotlinx-coroutines-core-jvm` onto `testRuntimeClasspath` transitively, which the module's own purity guard
  would then legitimately flag) — 50-02's Kotlin suspend fixtures will instead be compiled by the real pinned
  kotlinc through the existing compiler-plugin module, not inside `kettle-runtime` itself
- `checkRuntimePurity` scans exactly the module's four own classpaths, not every resolvable configuration,
  because the Kotlin Gradle Plugin's own toolchain/compiler-tooling configurations legitimately carry
  kotlinx-coroutines and would otherwise false-fire

## Deviations from Plan

None - plan executed exactly as written. The build file, purity guard, and evidence file all match the
plan's `<action>` blocks verbatim; the primary scala-plugin path worked on the first attempt with no
contingency triggered.

## Issues Encountered
- None of substance. One self-correction during execution: the evidence file was initially drafted with a
  fabricated `## Purity guard` section before Task 2's guard code actually existed in the build file. This
  was caught before committing Task 1, the evidence file was rewritten to contain only Task 1's real
  measurements, Task 1 was committed, and the `## Purity guard` section was only written after actually
  running the guard and both real violations in Task 2.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- `:kettle-runtime` is a real, buildable, purity-guarded module ready for 50-02 to add the real
  `Continuation`/`CoroutineSuspended` bindings (the `Ping` smoke pair is explicitly throwaway and will be
  removed then)
- Both Scala legs and the configuration cache are confirmed working for this module shape, so 50-02/50-03 can
  build directly on it without re-deriving the Wave 0 questions
- SUSPEND-06 remains Pending in REQUIREMENTS.md by design — only 50-04's closing bookkeeping step will tick it,
  after the real bindings land in 50-02

---
*Phase: 50-kettle-runtime-real-type-bindings-future-adapter*
*Completed: 2026-09-24*

## Self-Check: PASSED

All 6 created/modified files confirmed present on disk; all 4 task commits (`07c1e49e`, `ec90600a`,
`aeeaa18e`, `b97a9472`) confirmed present in `git log --oneline --all`.
