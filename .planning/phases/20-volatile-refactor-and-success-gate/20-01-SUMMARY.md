---
phase: 20-volatile-refactor-and-success-gate
plan: 01
subsystem: testing
tags: [scala, volatile, thread-safety, WrapperResult, refactor]

# Dependency graph
requires:
  - phase: 19.1-skip-reason-reduction
    provides: stable test suite (261 tests) with sequential execution as baseline

provides:
  - WrapperResult case class in WrapperGenerator carrying 5 previously-@volatile fields
  - WrapperGenerator.generate() returning WrapperResult (was Map[String, String])
  - Zero @volatile var declarations in WrapperGenerator.scala
  - CodeGenerator.generateFilesFull accepts wrapperResult: WrapperResult param
  - BytecodeVerifier.verify accepts conflictingClasses: Set[String] param
  - CompileTestHarness.validateWithWrappers accepts conflictingClassNames: Set[String] param
  - GeneratorMain threads WrapperResult to all downstream consumers
  - All test files updated to capture and pass WrapperResult

affects:
  - 20-02 (CodeGenerator @volatile vars depend on this WrapperResult pattern)
  - 20-03 (parallel test execution gate depends on all @volatile vars removed)

# Tech tracking
tech-stack:
  added: []
  patterns:
    - Return-value state threading (WrapperResult case class replaces @volatile singletons)
    - Private-first migration: delete vars, let compiler identify all read sites
    - R-suffixed method variants for pure-function equivalents of mutable-state methods
    - Partial WrapperResult construction for call sites that only need a subset of fields

key-files:
  created: []
  modified:
    - plugin/src/main/scala/kotlininterop/WrapperGenerator.scala
    - plugin/src/main/scala/kotlininterop/CodeGenerator.scala
    - plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala
    - plugin/src/main/scala/kotlininterop/GeneratorMain.scala
    - plugin/src/main/scala/kotlininterop/CompileTestHarness.scala
    - plugin/src/test/scala/kotlininterop/WrapperGeneratorTest.scala
    - plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala
    - plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala
    - plugin/src/test/scala/kotlininterop/DeprecatedRedirectEmissionTest.scala
    - plugin/src/test/scala/kotlininterop/SkipReportIntegrationTest.scala
    - plugin/src/test/scala/kotlininterop/SkipReductionTest.scala
    - plugin/src/test/scala/kotlininterop/ULongProgressionReceiverTest.scala

key-decisions:
  - "WrapperResult case class holds 5 fields: wrapperFiles, classesWithOpaqueWrapper, conflictingClassProxyObjects, conflictingClassUnderlyingTypes, conflictingRelayObjectNames, inlineClassPropNames (6 total including wrapperFiles)"
  - "RelayResult case class holds files + relayObjectNames (extracted from GeneratorMain's relay pipeline)"
  - "Default param WrapperResult.empty allows backward-compat for ~25 CodeGeneratorTest tests that never call WrapperGenerator"
  - "R-suffixed helper variants (isSafeTypeForRelayR, isMangledSafeForRelayR, resolveTypeForRelayR) carry WrapperResult; old stateful variants deleted after migration"
  - "renderConflictingWrapper uses partial WrapperResult (conflictingClasses.map(_ -> '').toMap) to drive isSafeForRelayR at call sites where only the conflicting class set is known"
  - "setupUIntEnv() in CodeGeneratorTest changed to return WrapperResult instead of Unit so T2a-T2h tests can pass it to generateFilesFull"

patterns-established:
  - "Private-first migration: make singletons private, compile, fix all errors reported by compiler"
  - "Return-value threading: pure function returns result struct instead of writing to shared mutable state"

requirements-completed:
  - STATE-01

# Metrics
duration: 55min
completed: 2026-04-19
---

# Phase 20 Plan 01: @volatile Removal — WrapperResult Introduction Summary

**WrapperGenerator.generate() now returns a WrapperResult case class; all 5 @volatile vars deleted from the object and threaded as pure values to all call sites (261 tests pass)**

## Performance

- **Duration:** ~55 min
- **Started:** 2026-04-19T19:00:00Z
- **Completed:** 2026-04-19T21:00:00Z
- **Tasks:** 2
- **Files modified:** 12

## Accomplishments

- Introduced WrapperResult and RelayResult case classes in WrapperGenerator.scala; generate() now returns WrapperResult
- Deleted all 5 @volatile var declarations (classesWithOpaqueWrapper, conflictingClassProxyObjects, conflictingClassUnderlyingTypes, conflictingRelayObjectNames, inlineClassPropNames)
- Updated all 12 call-site files (production + test) to capture and thread WrapperResult; zero singletons accessed directly
- BytecodeVerifier.verify and CompileTestHarness.validateWithWrappers now accept explicit set parameters instead of reading global state
- All 261 tests pass; sbt example/compile succeeds

## Task Commits

Each task was committed atomically:

1. **Task 1: Introduce WrapperResult + migrate classesWithOpaqueWrapper + inlineClassPropNames** - `1690fcf` (refactor)
2. **Task 2: Delete remaining 3 @volatile vars (proxy objects + underlying types + relay names)** - `eb2a421` (refactor)

## Files Created/Modified

- `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` - Added WrapperResult/RelayResult case classes; deleted all @volatile vars; generate() returns WrapperResult; renderConflictingWrapper accepts conflictingClasses param; dead stateful helpers deleted
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` - generateFilesFull/renderPackageFile/buildExtensionBlock/buildMethodDefs/buildMethodDef all accept wrapperResult param with WrapperResult.empty default
- `plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala` - verify() accepts conflictingClasses: Set[String] = Set.empty
- `plugin/src/main/scala/kotlininterop/CompileTestHarness.scala` - validateWithWrappers accepts conflictingClassNames: Set[String] = Set.empty
- `plugin/src/main/scala/kotlininterop/GeneratorMain.scala` - threads wrapperResult through all downstream calls; reads relayResult.relayObjectNames
- `plugin/src/test/scala/kotlininterop/WrapperGeneratorTest.scala` - reads classesWithOpaqueWrapper/inlineClassPropNames from returned WrapperResult
- `plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala` - setupUIntEnv() returns WrapperResult; T2a-T2h/SYM-03 tests pass it to generateFilesFull; RES-03 test uses WrapperResult.empty.copy
- `plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala` - captures wrapperResult, passes to generateFilesFull
- `plugin/src/test/scala/kotlininterop/DeprecatedRedirectEmissionTest.scala` - same pattern
- `plugin/src/test/scala/kotlininterop/SkipReportIntegrationTest.scala` - same pattern
- `plugin/src/test/scala/kotlininterop/SkipReductionTest.scala` - same pattern
- `plugin/src/test/scala/kotlininterop/ULongProgressionReceiverTest.scala` - val wrappers = WrapperGenerator.generate(...).wrapperFiles

## Decisions Made

- Used `WrapperResult.empty` as default parameter value so tests that never exercise WrapperGenerator compile without changes
- R-suffixed method variants carry WrapperResult as explicit param; old stateful methods deleted once migration confirmed clean
- `renderConflictingWrapper` uses `conflictingClasses.map(_ -> "").toMap` to construct a minimal proxy-objects map (only `.contains()` is needed, not actual values)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] buildExtensionBlock passed buildMethodDefs as eta-expanded function but signature changed**
- **Found during:** Task 1 (CodeGenerator wiring)
- **Issue:** `dedupedFns.flatMap(buildMethodDefs)` failed to compile because buildMethodDefs now has an extra wrapperResult parameter; eta-expansion no longer works
- **Fix:** Changed to `dedupedFns.flatMap(fn => buildMethodDefs(fn, wrapperResult))`
- **Files modified:** plugin/src/main/scala/kotlininterop/CodeGenerator.scala
- **Verification:** Compile succeeded
- **Committed in:** 1690fcf (Task 1 commit)

**2. [Rule 1 - Bug] ULongProgressionReceiverTest not updated in first pass**
- **Found during:** Task 1 (sbt plugin/test)
- **Issue:** Test called WrapperGenerator.generate() but accessed result as Map directly (old API)
- **Fix:** Added `val wrappers = wrapperResult.wrapperFiles` indirection
- **Files modified:** plugin/src/test/scala/kotlininterop/ULongProgressionReceiverTest.scala
- **Verification:** Test passes
- **Committed in:** 1690fcf (Task 1 commit)

**3. [Rule 1 - Bug] T2a-T2h and SYM-03 tests passing wrong wrapperResult**
- **Found during:** Task 1 (sbt plugin/test, 8 failures)
- **Issue:** setupUIntEnv() called WrapperGenerator.generate() for its sidecar effects (old pattern), then tests called generateFiles() which used WrapperResult.empty default — conflicting class proxy was never seen by CodeGenerator
- **Fix:** setupUIntEnv() changed to return WrapperResult; all 8 tests updated to call generateFilesFull(..., wrapperResult = wr)
- **Files modified:** plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala
- **Verification:** All 261 tests pass
- **Committed in:** 1690fcf (Task 1 commit)

**4. [Rule 1 - Bug] Dead stateful helper methods still referenced conflicting vars after deletion**
- **Found during:** Task 2 (sbt plugin/compile, 4 errors)
- **Issue:** Old resolveTypeForRelay, isMangledSafeForRelay, isSafeTypeForRelay, isSafeForRelay still referenced deleted @volatile vars; renderConflictingWrapper called isSafeForRelay
- **Fix:** Deleted all 4 dead stateful methods; updated renderConflictingWrapper to accept conflictingClasses: Set[String] and call isSafeForRelayR with partial WrapperResult
- **Files modified:** plugin/src/main/scala/kotlininterop/WrapperGenerator.scala
- **Verification:** Compile clean; 261 tests pass
- **Committed in:** eb2a421 (Task 2 commit)

---

**Total deviations:** 4 auto-fixed (4 Rule 1 bugs)
**Impact on plan:** All auto-fixes necessary for correctness. No scope creep. The R-suffixed method approach was anticipated in the design; deviations were compile-time catches, not design changes.

## Issues Encountered

None beyond the auto-fixed compile errors above.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Plan 20-01 complete: WrapperGenerator @volatile vars eliminated
- Ready for Plan 20-02: CodeGenerator @volatile vars (3 remaining mutable singletons in CodeGenerator.scala)
- After 20-02: Plan 20-03 success gate can enable Test / parallelExecution := true and verify full parallel test run

## Self-Check: PASSED

All committed files and hashes verified present on disk and in git history.

---
*Phase: 20-volatile-refactor-and-success-gate*
*Completed: 2026-04-19*
