---
phase: 37-lens-f-bound-erasure-fixes
plan: 01
subsystem: tasty-emitter
tags: [kotlin, scala3, tasty, pickler, generics, lens, http4k]

# Dependency graph
requires:
  - phase: 36-per-unit-derivation-robustness
    provides: "Per-unit try/catch robustness in DerivedJarAssembler; PerUnitEmissionRobustnessTest's
      synthetic dangling-bound trigger, currently pinned at a METHOD-level type parameter"
provides:
  - "Scala3TreePickler.defDef threads its real enclosing Scala3ClassDef into
    selfAwareConstructorLevelTypeParam / upperBoundTreePicked / andTypePicked, so a method type parameter
    bounded by an enclosing class's own type parameter (http4k's LensInjector<IN, OUT> { fun <R : OUT>
    invoke(...) } shape) emits a TASTY chain real scalac 3.8.4 accepts"
  - "primaryConstructor's own call site keeps an explicit, commented owner = null -- a CLASS-level dangling
    bound still throws IllegalArgumentException with 'has no enclosing class to qualify it'"
  - "EnclosingClassTypeParamBoundShapeAcceptanceTest: 2 positive real-scalac acceptance tests + 1
    anti-vacuity class-level control"
  - "Golden-byte-movement evidence proving zero unexpected byte movement anywhere else in
    kettle-tasty-emitter"
affects: [37-02, 36-per-unit-derivation-robustness-followup]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "owner: Scala3ClassDef? threaded one level deeper through an existing self-aware pickling chain,
      reusing typeRef's pre-existing TYPEREF -> THIS -> TYPEREF <owner> writer rather than building new
      TASTY shape"

key-files:
  created:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/EnclosingClassTypeParamBoundShapeAcceptanceTest.kt
    - .planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-01-emitter-baseline-scala-3.8.4.txt
    - .planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-01-red-before-fix-scala-3.8.4.txt
    - .planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-01-golden-movement-scala-3.8.4.txt
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt

key-decisions:
  - "primaryConstructor's call site keeps owner = null by design (a class is not its own enclosing class);
    only defDef's call site receives the real owner -- this asymmetry is load-bearing for Phase 36's
    PerUnitEmissionRobustnessTest, whose synthetic dangling-bound trigger must move from its current
    METHOD-level position (which this plan makes stop throwing) to a CLASS-level position (which still
    throws after this plan)."

patterns-established:
  - "When a bound-writer needs an owner it didn't have before, thread it as an added parameter through the
    self-aware chain rather than duplicating typeRef's existing owner-qualification writer."

requirements-completed: [LENS-01]

# Metrics
duration: 14min
completed: 2026-09-13
---

# Phase 37 Plan 01: Thread enclosing owner through defDef's type-parameter-bound pickling (LENS-01) Summary

**`Scala3TreePickler.defDef` now threads its real enclosing `Scala3ClassDef` into
`selfAwareConstructorLevelTypeParam`/`upperBoundTreePicked`/`andTypePicked`, so a method type parameter
bounded by an enclosing class's own type parameter (http4k's `LensInjector<IN, OUT>` shape) emits a TASTY
chain real scalac 3.8.4 accepts, with zero byte movement anywhere else in the emitter.**

## Performance

- **Duration:** ~14 min
- **Started:** 2026-09-13T09:32Z (phase-plan commit)
- **Completed:** 2026-09-13T09:45Z
- **Tasks:** 3/3 completed
- **Files modified:** 1 (`src/main`), 4 created (1 test + 3 evidence files)

## Accomplishments

- Landed a RED, real-scalac acceptance test (`EnclosingClassTypeParamBoundShapeAcceptanceTest`) pinning
  LENS-01's exact emitter-layer throw (`Scala3TreePickler.kt:1146`'s `requireNotNull(owner)` guard), with a
  pre-fix `:kettle-tasty-emitter:test` baseline (54 classes / 438 tests / 0 failures).
- Threaded `owner: Scala3ClassDef?` through `selfAwareConstructorLevelTypeParam` /
  `upperBoundTreePicked` / `andTypePicked` (5 edits total), reusing `typeRef`'s pre-existing
  `TYPEREF -> THIS -> TYPEREF <owner>` writer — no new TASTY shape introduced. `defDef`'s call site now
  passes its own real `owner`; `primaryConstructor`'s call site keeps an explicit, commented
  `owner = null`.
- Proved zero unexpected byte movement: post-fix `:kettle-tasty-emitter:test` is 55 classes / 441 tests /
  0 failures / 0 errors — the only deltas (+1 class, +3 tests) are this plan's own new test class, and
  every pre-existing golden-array (`GOLDEN_BOX_ASTS`, `GOLDEN_GENERIC_CTOR_ASTS`) and `*GroundTruthTest`
  suite stays green.

## Task Commits

Each task was committed atomically:

1. **Task 1: Capture the pre-fix emitter baseline and land a RED enclosing-class-bound acceptance test** -
   `18a7df6` (test)
2. **Task 2: Thread the real enclosing owner through defDef's type-parameter-bound pickling** - `7ded714`
   (feat)
3. **Task 3: Golden-byte-movement audit for the Scala3TreePickler change** - `df811ea` (docs)

_No plan-metadata-only commit yet — this SUMMARY/STATE/ROADMAP update follows in the final commit._

## Files Created/Modified

- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` - `owner` threaded
  through `selfAwareConstructorLevelTypeParam`/`upperBoundTreePicked`/`andTypePicked`; `defDef`'s call
  site passes its real owner; `primaryConstructor`'s call site keeps an explicit, commented `owner = null`;
  stale KDoc claiming these bounds were always owner-less rewritten.
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/EnclosingClassTypeParamBoundShapeAcceptanceTest.kt` -
  new acceptance test: 2 positive real-scalac tests (bare and `List[OUT]`-applied enclosing-class bounds)
  + 1 anti-vacuity class-level control.
- `.planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-01-emitter-baseline-scala-3.8.4.txt` - pre-fix
  `:kettle-tasty-emitter:test` counts (54/438/0/0/0).
- `.planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-01-red-before-fix-scala-3.8.4.txt` - RED
  console output for the two failing tests before the fix.
- `.planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-01-golden-movement-scala-3.8.4.txt` - post-fix
  counts (55/441/0/0/0), pre/post delta table, named golden-suite confirmation, `UNEXPECTED: 0`.

## Decisions Made

- `primaryConstructor`'s call site deliberately keeps `owner = null` (a class is not its own enclosing
  class); only `defDef` receives the real owner. This asymmetry is load-bearing: Phase 36's
  `PerUnitEmissionRobustnessTest` synthetic dangling-bound trigger, currently pinned at a METHOD-level
  type parameter, will stop throwing once this fix ships (its trigger now resolves cleanly) and MUST be
  re-pointed at a CLASS-level type parameter in plan 37-02, which still reaches `typeRef`'s
  `requireNotNull(owner)` guard via this exact `primaryConstructor` path.

## Deviations from Plan

None - plan executed exactly as written. All three tasks' automated verification commands and acceptance
criteria (test counts, grep patterns, `UNEXPECTED: 0`) passed on the first attempt with no auto-fixes
needed.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- LENS-01's emitter-layer half is closed: a method type parameter bounded by an enclosing class's own type
  parameter now emits real, scalac-accepted TASTY.
- **Action required for plan 37-02** (per this plan's own `<output>` spec): Phase 36's
  `PerUnitEmissionRobustnessTest` dangling-bound trigger currently sits at a METHOD-level type parameter,
  which this plan's fix now resolves instead of throwing — that test's `skipped.isNotEmpty()` regression
  assertion will silently stop exercising ROBUST-01 unless re-pointed onto a CLASS-level type parameter
  (verified in this plan's own Test 3 to still throw). Plan 37-02 must make this re-point, not merely
  "stop a crash."
- No blockers for 37-02 (FBOUND-01 / erasure work in the same pickler/erasure territory).

---
*Phase: 37-lens-f-bound-erasure-fixes*
*Completed: 2026-09-13*

## Self-Check: PASSED

All 6 claimed files found on disk; all 3 task commit hashes (18a7df6, 7ded714, df811ea) found in git log.
