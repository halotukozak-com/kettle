---
phase: 20-volatile-refactor-and-success-gate
plan: 02
subsystem: testing
tags: [scala3, volatile, refactor, CodeGenerator, BytecodeVerifier, GenerationResult, VerificationResult]

# Dependency graph
requires:
  - phase: 20-01
    provides: WrapperResult case class, WrapperGenerator @volatile vars removed
provides:
  - VerificationResult case class returned from BytecodeVerifier.verify()
  - GenerationResult case class returned from CodeGenerator.generateFilesFull()
  - inlineBodies and verifiedTopLevelMethods as explicit named params of generateFilesFull
  - Zero @volatile var remaining in plugin/src/main/scala/kotlininterop/
affects:
  - 20-03-PLAN (parallelExecution removal and v2.2 success gate)

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Value-passing pipeline: replace @volatile sidecar vars with typed return values from each pipeline stage"
    - "Private method chain threading: pass shared state as explicit parameters through call chains"
    - "Tuple lazy val: (ScanResult, GenerationResult) to return both pipeline result and generation result"

key-files:
  created: []
  modified:
    - plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala
    - plugin/src/main/scala/kotlininterop/CodeGenerator.scala
    - plugin/src/main/scala/kotlininterop/GeneratorMain.scala
    - plugin/src/test/scala/kotlininterop/BytecodeVerifierTest.scala
    - plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala
    - plugin/src/test/scala/kotlininterop/DeprecatedRedirectEmissionTest.scala
    - plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala
    - plugin/src/test/scala/kotlininterop/SkipReasonReductionTest.scala
    - plugin/src/test/scala/kotlininterop/SkipReductionTest.scala
    - plugin/src/test/scala/kotlininterop/SkipReportIntegrationTest.scala
    - plugin/src/test/scala/kotlininterop/ULongProgressionReceiverTest.scala

key-decisions:
  - "Thread inlineBodies down the full private call chain (renderPackageFile -> buildExtensionBlock -> buildMethodDefs -> buildMethodDef) rather than use a closure, keeping each function independently testable"
  - "Thread verifiedTopLevelMethods similarly through renderPackageFile -> buildTopLevelDef -> generateTopLevelDelegation"
  - "setupVerified test helper replaced with verifiedSetFor returning Set, passed explicitly to generateFilesFull — eliminates last test-side @volatile write"
  - "phase13ScanResult lazy val restructured as tuple (ScanResult, GenerationResult) so both scan and generation result are available without re-running the pipeline"

patterns-established:
  - "Value-passing pipeline: each stage returns its result; no singleton mutation between stages"
  - "Case class result types carry all per-invocation state; callers destructure what they need"

requirements-completed:
  - STATE-02
  - STATE-03
  - STATE-04
  - STATE-05

# Metrics
duration: 935s (15m35s sbt test run alone)
completed: 2026-04-19
---

# Phase 20 Plan 02: Volatile Refactor — VerificationResult + GenerationResult Summary

**Deleted 4 @volatile vars from BytecodeVerifier and CodeGenerator by introducing VerificationResult and GenerationResult case classes and threading inlineBodies + verifiedTopLevelMethods as explicit params through the private render call chain; 9 test files migrated; 261 tests pass.**

## Performance

- **Duration:** ~25 min (15m13s sbt test run)
- **Started:** 2026-04-19
- **Completed:** 2026-04-19T21:40:53Z
- **Tasks:** 2
- **Files modified:** 11

## Accomplishments

- Deleted `BytecodeVerifier.lastAmbiguousSkips @volatile var`; `verify()` now returns `VerificationResult(verified, ambiguousSkips)`
- Deleted `CodeGenerator.lastSkippedMethods`, `inlineBodies`, and `verifiedTopLevelMethods` @volatile vars; `generateFilesFull` now returns `GenerationResult(files, skippedMethods)` and accepts `inlineBodies` + `verifiedTopLevelMethods` as named parameters
- Migrated all 9 affected test files to capture skipped methods and ambiguous skips from returned result types rather than reading singleton vars
- Zero `@volatile var` remaining anywhere in `plugin/src/main/scala/kotlininterop/`
- All 261 plugin tests pass under sequential execution; `sbt example/compile` succeeds

## Task Commits

1. **Task 1: VerificationResult + delete BytecodeVerifier.lastAmbiguousSkips** - `af147f5` (refactor)
2. **Task 2: GenerationResult + delete CodeGenerator @volatile vars; 15+ test files migrated** - `3289615` (refactor)

## Files Created/Modified

- `plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala` - Added `VerificationResult` case class; `verify()` returns it; `lastAmbiguousSkips` deleted
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` - Added `GenerationResult` case class; `generateFilesFull` returns it and accepts `inlineBodies` + `verifiedTopLevelMethods`; 3 `@volatile var` fields deleted; private call chain updated
- `plugin/src/main/scala/kotlininterop/GeneratorMain.scala` - Both tasks: use `verificationResult.ambiguousSkips`, pass `inlineBodies`/`verifiedTopLevelMethods` explicitly, use `generationResult.files`
- `plugin/src/test/scala/kotlininterop/BytecodeVerifierTest.scala` - 4x `lastAmbiguousSkips` reads migrated to `result.ambiguousSkips`
- `plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala` - `setupVerified` -> `verifiedSetFor`; `phase13ScanResult` restructured as tuple; all `lastSkippedMethods` reads migrated
- `plugin/src/test/scala/kotlininterop/DeprecatedRedirectEmissionTest.scala` - `generateFilesFull` result captured; `.files`/`.skippedMethods` used
- `plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala` - Same pattern
- `plugin/src/test/scala/kotlininterop/SkipReasonReductionTest.scala` - elementAt/sumOf/single-underscore tests migrated
- `plugin/src/test/scala/kotlininterop/SkipReductionTest.scala` - Tuple lazy val captures `(skippedMethods, files)`
- `plugin/src/test/scala/kotlininterop/SkipReportIntegrationTest.scala` - `fullPipelineSkipped` uses `.skippedMethods` inline
- `plugin/src/test/scala/kotlininterop/ULongProgressionReceiverTest.scala` - `genResult.files.getOrElse(...)`

## Decisions Made

- Threaded `inlineBodies` down the full private render chain rather than using a closure: keeps each private method independently callable and avoids hidden dependencies on outer scope
- Replaced `setupVerified(fn): Unit` test helper (which wrote to the old `@volatile var`) with `verifiedSetFor(fn): Set[(String, String, Int)]` returning the set value for explicit passing
- Restructured `phase13ScanResult` lazy val in `CodeGeneratorTest` as a tuple `(ScanResult, GenerationResult)` to avoid re-running the heavy scan pipeline

## Deviations from Plan

None — plan executed exactly as written.

## Issues Encountered

None — all compile errors were expected migration errors (missing param, deleted var), resolved by following the threading pattern described in the plan.

## Next Phase Readiness

- Zero `@volatile var` in plugin main source; pipeline is now fully value-passing
- Plan 20-03 can proceed: remove `parallelExecution := false` and validate the v2.2 success gate thresholds

---
*Phase: 20-volatile-refactor-and-success-gate*
*Completed: 2026-04-19*
