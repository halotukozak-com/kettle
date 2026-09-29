---
phase: 63-unsigned-arithmetic-semantics
plan: 01
subsystem: testing
tags: [kotlin, scala3, unsigned, tasty, junit5, acceptance-test]

# Dependency graph
requires:
  - phase: 62-value-class-deep-cut
    provides: class-derivation/boxed-external-class mechanism that shape 2b's nullable-position dispatch rides on
provides:
  - Permanent, real-JVM-executed regression fixture for unsigned comparison/division/remainder boundary semantics (shape 1, all four SANCTIONED_UNSIGNED_PRIMITIVES types)
  - Pinned, disclosed regression test for the shape-2 direct-position residual (asserts the known-WRONG value on purpose)
  - Regression proof that shape-2b nullable-position UInt comparison already dispatches correctly via Phase 62's mechanism
affects: [63-02 (phase closing/gate evidence)]

# Tech tracking
tech-stack:
  added: []
  patterns: [ground-truth-first acceptance testing via KettleEmittedClasspath + ScalaOracle real kotlinc-to-scalac-to-JVM pipeline]

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/UnsignedArithmeticAcceptanceTest.kt
  modified:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/UnsignedPrimitiveAcceptanceTest.kt

key-decisions:
  - "Ported all eleven shape-1 boundary-value cases verbatim from evidence/63-01, asserting the exact real-measured values, not re-derived ones"
  - "Shape 2's directLess assertion pins the KNOWN-WRONG value (true) with an explicit disclosing comment -- not a passing correctness claim, matching research's finding that this is a permanent, by-design residual"
  - "Shape 2b proves the already-correct nullable-position compareTo dispatch via Phase 62's boxed-external-class mechanism, with zero new production code"
  - "Fixed stale KDoc in UnsignedPrimitiveAcceptanceTest claiming unsigned semantics are out of scope, now that UnsignedArithmeticAcceptanceTest covers them"

patterns-established: []

requirements-completed: [UNSIGNED-01]

# Metrics
duration: 12min
completed: 2026-09-29
---

# Phase 63 Plan 01: Unsigned Arithmetic Semantics Acceptance Test Summary

**Ported evidence/63-00-Spike.kt's three fixture groups into a permanent `UnsignedArithmeticAcceptanceTest`, proving shape 1 (forwarder-mediated comparison/division/remainder) is fully correct for all four unsigned types, pinning shape 2's direct-position residual as a disclosed known-wrong assertion, and proving shape 2b's nullable-position dispatch is already correct.**

## Performance

- **Duration:** ~12 min
- **Started:** 2026-09-29T19:17:00Z (approx)
- **Completed:** 2026-09-29T19:29:37Z
- **Tasks:** 2
- **Files modified:** 2 (1 created, 1 modified)

## Accomplishments
- Shape 1: eleven real-measured boundary-value cases (UInt/ULong comparison, division, remainder; UByte/UShort comparison; UInt plus/minus regression) all pass against the exact values in `evidence/63-01-shape1-forwarder-boundary-values.txt`, executed through the real kotlinc-to-Kettle-to-scalac-to-JVM pipeline.
- Shape 2 (direct position): pinned as a documented-WRONG, permanent, by-design residual -- `directLess` asserts `true` (the naive-signed-backwards answer), with a disclosing comment, not silently fixed or silently dropped.
- Shape 2b (nullable position): proves the already-correct `.compareTo` dispatch via Phase 62's class-derivation mechanism -- `rawBigToString == "2147483648"` and `dispatchedCompare == 1`.
- Fixed the stale "Unsigned SEMANTICS remain out of scope" claim in `UnsignedPrimitiveAcceptanceTest`'s class KDoc.

## Task Commits

Both tasks' file changes landed in a single commit (per plan: Task 1 had no separate commit step; Task 2's action step 5 committed both files together):

1. **Task 1 + Task 2: shape 1/2/2b fixtures, stale-KDoc fix** - `3617ea28` (test)

**Plan metadata:** (this SUMMARY.md commit, made separately per orchestrator instructions -- bookkeeping files STATE.md/ROADMAP.md/REQUIREMENTS.md deliberately NOT touched, owned by 63-02)

_Note: this was a test-only, non-TDD-loop plan (tdd="true" tag present but tasks port already-measured research fixtures rather than following a fresh red/green cycle) -- single commit covers both tasks._

## Files Created/Modified
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/UnsignedArithmeticAcceptanceTest.kt` - new acceptance test with three `@Test` methods (shape 1, shape 2, shape 2b), 244 lines
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/UnsignedPrimitiveAcceptanceTest.kt` - class KDoc updated to reference the new test class instead of claiming unsigned semantics are out of scope

## Decisions Made
- Used a dedicated `UnsignedArithmeticAcceptanceTest` class rather than folding into `UnsignedPrimitiveAcceptanceTest` (per research's own left-open discretion point) -- keeps the raw-round-trip-only class separate from the semantics-correctness class.
- All eleven shape-1 assertions and the two shape-2b assertions use `assertEquals` with explicit type casts (`as Boolean`/`as Int`/`as Long`/`as String`) matching each method's real return type from `ScalaOracle.invokeObjectMethod`'s `Any?` result.
- Shape 2's `directLess` uses `assertTrue(... as Boolean)` (asserting `true`, the wrong value) rather than `assertEquals(true, ...)`, matching the plan's own phrasing; both are equivalent, `assertTrue` reads clearer with the disclosing comment directly above it.

## Deviations from Plan

None - plan executed exactly as written. All eleven shape-1 values, both shape-2 raw values, the shape-2 known-wrong `directLess`, and both shape-2b values matched the plan's `<interfaces>` table and the evidence files character-for-character on the first test run; no auto-fixes were needed.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- `UnsignedArithmeticAcceptanceTest` and the corrected `UnsignedPrimitiveAcceptanceTest` KDoc are ready for 63-02 (phase closing/gate evidence) to cite.
- Bookkeeping files (REQUIREMENTS.md, ROADMAP.md, STATE.md) were deliberately left untouched per this plan's constraints -- 63-02 owns marking UNSIGNED-01 complete and updating phase progress.
- No blockers. Shape 2's direct-position residual remains a permanent, disclosed, structural limitation (not something 63-02 should attempt to fix).

---
*Phase: 63-unsigned-arithmetic-semantics*
*Completed: 2026-09-29*

## Self-Check: PASSED

Verified via direct filesystem/git inspection:
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/UnsignedArithmeticAcceptanceTest.kt` - FOUND (created)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/UnsignedPrimitiveAcceptanceTest.kt` - FOUND (modified, KDoc updated)
- Commit `3617ea28` - FOUND in `git log --oneline`
- `./gradlew :kettle-compiler-plugin:test --tests "*UnsignedArithmetic*" --tests "*UnsignedPrimitive*"` - all 7 tests PASSED (3 new + 4 existing), BUILD SUCCESSFUL
- `git status --short` before commit showed only the two intended files staged; no unrelated files (e.g. from the concurrently-running 62.2-02 agent) were included
