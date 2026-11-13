---
phase: 37-lens-f-bound-erasure-fixes
plan: 02
subsystem: consumer-test-robustness
tags: [kotlin, scala3, tasty, pickler, generics, lens, robustness, regression-fixture]

# Dependency graph
requires:
  - phase: 37-lens-f-bound-erasure-fixes
    provides: "Plan 37-01's LENS-01 fix -- Scala3TreePickler.defDef now threads the real enclosing owner
      through selfAwareConstructorLevelTypeParam/upperBoundTreePicked/andTypePicked; primaryConstructor
      deliberately keeps owner = null."
  - phase: 36-per-unit-derivation-robustness
    provides: "ROBUST-01's per-unit try/catch in DerivedJarAssembler, and
      PerUnitEmissionRobustnessTest's synthetic @kotlin.Metadata dangling-bound fault-injection
      mechanism (originally pinned at LensInjector.inject's METHOD type parameter R)"
provides:
  - "PerUnitEmissionRobustnessTest's regression trigger re-pointed onto LensInjector's own CLASS type
    parameter IN, reaching the same Scala3TreePickler.typeRef requireNotNull(owner) guard via
    primaryConstructor -> selfAwareConstructorLevelTypeParam(owner = null) -> upperBoundTreePicked ->
    selfAwareTypeRef -> typeRef"
  - "Measurement evidence (37-02-repoint-spike.txt) proving the staleness was real (method-level trigger
    stopped throwing after 37-01) BEFORE committing to the class-level replacement"
affects: [37-lens-f-bound-erasure-fixes-remaining-plans]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Regression-fixture re-pointing: when an engine fix closes the exact throw site a synthetic
      fault-injection test relies on, measure the staleness first (RED-before-fix discipline extended to
      test-fixture maintenance), then re-point onto a sibling code path the fix deliberately left open,
      never weaken or delete the original assertions."

key-files:
  created:
    - .planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-02-repoint-spike.txt
    - .planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-02-robustness-green.txt
  modified:
    - kettle-consumer/src/test/kotlin/dev/kettle/consumer/PerUnitEmissionRobustnessTest.kt

key-decisions:
  - "injectDanglingTypeParameterBound (the METHOD-scoped forging helper) was DELETED, not kept
    dead/unreferenced, once injectDanglingClassTypeParameterBound replaced its only call site --
    confirmed via grep before deleting."
  - "primaryConstructor's owner = null (37-01's own deliberate design) is now a LOAD-BEARING dependency
    of ROBUST-01's only regression coverage: if a future phase threads a real owner through
    primaryConstructor too, this fixture's skipped.isNotEmpty() assertions go red again by design, and
    the correct response (per the refreshed STALENESS MARKER) is a new synthetic trigger, never deleting
    the assertions."

requirements-completed: [LENS-01]

# Metrics
duration: 20min
completed: 2026-09-13
---

# Phase 37 Plan 02: Re-point ROBUST-01's regression trigger onto a CLASS-level dangling bound Summary

**`PerUnitEmissionRobustnessTest`'s synthetic fault-injection trigger moved from `LensInjector.inject`'s
now-fixed METHOD type parameter `R` onto `LensInjector`'s own CLASS type parameter `IN`, restoring
ROBUST-01's only regression coverage by reaching the same `Scala3TreePickler.typeRef` guard through
`primaryConstructor`'s deliberately-preserved `owner = null` path.**

## Performance

- **Duration:** ~20 min
- **Started:** 2026-09-13T07:50Z
- **Completed:** 2026-09-13T07:57Z
- **Tasks:** 2/2 completed
- **Files modified:** 1 (`kettle-consumer` test), 2 evidence files created

## Accomplishments

- Measured the predicted staleness for real (not assumed): after plan 37-01's fix,
  `PerUnitEmissionRobustnessTest`'s original method-level trigger no longer throws --
  `derive(tmp).skipped` went from one entry to empty, failing 3 of 4 test cases exactly as
  37-RESEARCH.md's Pitfall 3 predicted.
- Spiked a CLASS-level replacement (forging `LensInjector`'s own type parameter `IN`'s bound) against
  the REAL pipeline before committing to it: confirmed via a direct, uncaught call through
  `MetadataModuleExtractor` -> `KotlinToScala3Mapper` -> `Scala3TastyEmitter` that the exact same
  `IllegalArgumentException` ("type-parameter reference 'T999' has no enclosing class to qualify it")
  still fires, now via `primaryConstructor(Scala3TreePickler.kt:353)` ->
  `selfAwareConstructorLevelTypeParam(Scala3TreePickler.kt:1104)` -> `upperBoundTreePicked` ->
  `selfAwareTypeRef` -> `typeRef(Scala3TreePickler.kt:1161)` -- confirmed from the raw stack trace, not
  inferred.
- Re-pointed the real fixture: added `injectDanglingClassTypeParameterBound` (forging
  `parsed.kmClass.typeParameters` instead of a function's), deleted the now-unreferenced
  `injectDanglingTypeParameterBound`, changed the injection call site to
  `injectDanglingClassTypeParameterBound(bytes, typeParamName = "IN")`, and rewrote the class KDoc's
  RE-SCOPE NOTE / STALENESS MARKER into a new, dated `PHASE 37 RE-POINT NOTE` documenting the handoff.
- All four `PerUnitEmissionRobustnessTest` cases are green again (`skipped.size == 1` intact, all
  skip-message content checks unchanged), and the whole `:kettle-consumer:test` suite is green (37
  tests, 0 failures/0 errors across 7 test classes) -- zero regressions, zero production code touched.

## Task Commits

Each task was committed atomically:

1. **Task 1: Measurement spike -- prove a CLASS-level dangling bound still throws after 37-01** -
   `fc423a5` (docs)
2. **Task 2: Re-point the robustness fixture onto LensInjector's CLASS type parameter IN** -
   `cbc5315` (test)

## Files Created/Modified

- `kettle-consumer/src/test/kotlin/dev/kettle/consumer/PerUnitEmissionRobustnessTest.kt` - trigger
  re-pointed from method-level `R` to class-level `IN`; `injectDanglingClassTypeParameterBound` added,
  `injectDanglingTypeParameterBound` deleted (unreferenced after the call-site change); class KDoc
  updated with a `PHASE 37 RE-POINT NOTE` and a refreshed `STALENESS MARKER`; all four `@Test` methods'
  assertions byte-identical to before this plan.
- `.planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-02-repoint-spike.txt` - the BEFORE-run
  staleness proof, the exact CLASS-level forging code, the verbatim `skipped` message, the full raw
  stack trace pinning `Scala3TreePickler.kt:1161`'s current `typeRef` line number, and the
  confirmed-from-the-stack pickler call path.
- `.planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-02-robustness-green.txt` - post-re-point
  green run (4/4 tests, 0 failures/errors), the verbatim resulting skip message (identical to the spike's),
  and the whole-module `:kettle-consumer:test` green counts (37 tests, 0 failures/0 errors, 7 classes).

## Decisions Made

- `injectDanglingTypeParameterBound` (the original method-scoped forging helper) was deleted rather than
  left dead, since its only call site was replaced by `injectDanglingClassTypeParameterBound`.
- `primaryConstructor`'s `owner = null` (37-01's own deliberate design decision) is now explicitly
  documented as load-bearing for ROBUST-01's regression coverage: a future phase that also threads a
  real owner through `primaryConstructor` will correctly make this fixture's assertions fail loudly
  again, per the refreshed STALENESS MARKER -- the expected response is a new synthetic trigger, never
  deleting `skipped.isNotEmpty()` coverage.

## Deviations from Plan

None - plan executed exactly as written. The plan's own contingency ("delete the throwaway spike test
before committing... commit only the evidence file") was followed precisely: the Task 1 spike test and
its forging helper were added to `PerUnitEmissionRobustnessTest.kt`, run, measured, and then fully
reverted via `git checkout --` before Task 1's commit (confirmed `git status --porcelain
kettle-consumer/src/test` was empty at that point). A temporary diagnostic `println` was added during
Task 2's measurement step to capture the real fixture's exact skip message verbatim for the evidence
file, then reverted before Task 2's commit -- the committed test file carries no prints, only its
original four assertions.

## Issues Encountered

None. `DerivedJarAssembler`'s own skip-message format intentionally omits stack traces (only
`ClassName: message`), so Task 1's spike additionally made one direct, uncaught call through the same
real `MetadataModuleExtractor` -> `KotlinToScala3Mapper` -> `Scala3TastyEmitter` components (bypassing
only `DerivedJarAssembler`'s per-unit try/catch) purely to capture the raw exception's full stack trace
for the evidence file -- this was throwaway spike code, reverted along with the rest of Task 1's
temporary additions.

## User Setup Required

None.

## Next Phase Readiness

- ROBUST-01's regression coverage is restored and load-bearing again; no outstanding staleness risk from
  plan 37-01's fix.
- 5 plans remain in Phase 37 (37-03 through 37-07), covering FBOUND-01 and the phase's remaining scope
  per `37-RESEARCH.md`'s wave plan.
- No blockers identified for subsequent plans.

---
*Phase: 37-lens-f-bound-erasure-fixes*
*Completed: 2026-09-13*

## Self-Check: PASSED

All 3 claimed files found on disk; both task commit hashes (fc423a5, cbc5315) found in git log.
