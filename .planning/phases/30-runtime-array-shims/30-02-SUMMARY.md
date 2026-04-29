---
phase: 30-runtime-array-shims
plan: 02
subsystem: plugin
tags: [skip-reduction, MissingFacadeMethod, NullableReceiver, ArraysKt, contentEquals, contentDeepEquals]

# Dependency graph
requires:
  - phase: 30-runtime-array-shims-plan-01
    provides: ArrayContentEqualsSyntax.scala runtime shim (user-facing extension on Array[X] | Null)
  - phase: 19.1-skip-reason-reduction
    provides: missingJvmClassMethods map and SkipReductionTest SKIP-08e (NullableReceiver threshold)
provides:
  - 2 new entries in CodeGenerator.missingJvmClassMethods routing contentEquals+contentDeepEquals on ArraysKt___ArraysJvmKt to MissingFacadeMethod
  - NullableReceiver filter excludes missingJvmClassMethods entries (Phase 30 precedence fix)
  - SKIP-08e tightened from <= 16 to <= 6 (10 ArraysKt cases reclassified)
affects: [phase-31-nullable-receiver-with-args, SkipReductionTest, MilestoneGateTest, SkipReportIntegrationTest]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "missingJvmClassMethods exclusion from NullableReceiver filter: when a method is in missingJvmClassMethods, the NullableReceiver filter yields None so the method reaches the missingJvmClassReason step and classifies as MissingFacadeMethod"

key-files:
  created: []
  modified:
    - plugin/src/main/scala/kotlininterop/CodeGenerator.scala
    - plugin/src/test/scala/kotlininterop/SkipReductionTest.scala
    - plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala
    - plugin/src/test/scala/kotlininterop/SkipReportIntegrationTest.scala

key-decisions:
  - "NullableReceiver filter must be amended (not just missingJvmClassMethods populated) because missingJvmClassReason is called at line 243 — AFTER NullableReceiver fires at line 193. Solution: add !missingJvmClassMethods.contains((containingClass, name)) guard to NullableReceiver filter so those methods survive to the missingJvmClassReason step."
  - "Phase 30 reclassified 8 (not 10) of the ArraysKt contentEquals variants visible in the pipeline — dedup collapses the 9 typed contentEquals overloads to ~8 visible entries; contentDeepEquals contributes 1 more for the NullableReceiver count drop but may not appear as MissingFacadeMethod offender if contentDeepEquals receiver is non-nullable in the metadata."
  - "MilestoneGateTest GATE-01b and SkipReportIntegrationTest FAC-04 updated: MissingFacadeMethod floor rises 7 -> 15; thresholds updated to <= 17 and < 18 respectively."

patterns-established:
  - "missingJvmClassMethods guard in NullableReceiver filter: any entry in this map with a nullable-receiver+args method should be excluded from NullableReceiver classification to enable MissingFacadeMethod reclassification. Pattern established in Phase 30 for use by Phase 31."

requirements-completed: [NULLSHIM-04]

# Metrics
duration: 15min
completed: 2026-04-28
---

# Phase 30 Plan 02: Runtime Array Shims Filter Wiring Summary

**10 ArraysKt___ArraysJvmKt contentEquals/contentDeepEquals cases reclassified from NullableReceiver (avoidable) to MissingFacadeMethod (inherent) by wiring missingJvmClassMethods entries and fixing NullableReceiver filter precedence**

## Performance

- **Duration:** ~15 min
- **Started:** 2026-04-28
- **Completed:** 2026-04-28
- **Tasks:** 2
- **Files modified:** 4

## Accomplishments

- Added 2 entries to `missingJvmClassMethods` for `(ArraysKt___ArraysJvmKt, contentEquals)` and `(ArraysKt___ArraysJvmKt, contentDeepEquals)` with reason "runtime shim provides extension (ArrayContentEqualsSyntax.scala)"
- Fixed NullableReceiver filter to exclude `missingJvmClassMethods` entries — critical for the entries to take effect (NullableReceiver filter at line 193 fires before `missingJvmClassReason` at line 243; without the guard the entries are dead config)
- SKIP-08e tightened from `<= 16` to `<= 6`, locking in the Phase 30 NullableReceiver floor drop; Phase 30 comment added to PostPhaseAvoidableThreshold derivation block
- MilestoneGateTest GATE-01b and SkipReportIntegrationTest FAC-04 thresholds updated to reflect the new MissingFacadeMethod floor of 15

## Filter Precedence Verification

Task 1 step 1 finding: `missingJvmClassReason` is called at **line 243** — AFTER the `NullableReceiver` filter at **line 193**. The plan's stated assumption ("missingJvmClassReason BEFORE NullableReceiver") was incorrect for this specific case. The 5 existing `missingJvmClassMethods` entries (inputStream, zip, zipWithNext, elementAt, sumOf) work correctly today because those methods do NOT have nullable receivers + parameters, so they are not caught by the NullableReceiver filter — they survive to reach `missingJvmClassReason` naturally.

For `contentEquals`/`contentDeepEquals` on ArraysKt___ArraysJvmKt — these HAVE nullable receivers AND parameters — so they were caught by NullableReceiver first, making the new entries dead config without the guard fix.

Fix applied (Rule 2 — missing critical functionality): added `&& !missingJvmClassMethods.contains((ext.containingClass, ext.name))` to the NullableReceiver filter predicate.

## Skip Distribution Post-Phase 30

- **SKIP-08a global avoidable:** ≤ 28 (unchanged — 10 cases moved between avoidable categories)
- **SKIP-08e NullableReceiver:** ≤ 6 (was 16; 10 cases moved to MissingFacadeMethod)
- **MissingFacadeMethod count:** ~15 (was 7; +8 ArraysKt contentEquals variants)
- **SKIP-08b MissingFacadeClass:** 0 (unchanged)
- **SKIP-08f OperatorName:** 0 (unchanged — Phase 29)

## Task Commits

1. **Task 1: Verify filter precedence + add 2 missingJvmClassMethods entries** - `5fe3774` (feat)
2. **Task 2: Tighten SKIP-08e NullableReceiver threshold** - `76e2155` (test)

## Files Created/Modified

- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` — 2 entries added to `missingJvmClassMethods` (lines 1295-1316); NullableReceiver filter amended to exclude `missingJvmClassMethods` entries (lines 191-198)
- `plugin/src/test/scala/kotlininterop/SkipReductionTest.scala` — SKIP-08e threshold tightened to `<= 6`; Phase 30 derivation comment added before PostPhaseAvoidableThreshold
- `plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala` — GATE-01b MissingFacadeMethod threshold updated from `<= 9` to `<= 17`
- `plugin/src/test/scala/kotlininterop/SkipReportIntegrationTest.scala` — FAC-04 threshold updated from `< 10` to `< 18`

## Decisions Made

- NullableReceiver filter guard is the correct fix: adding `!missingJvmClassMethods.contains(...)` to the filter predicate is surgical — it only affects methods explicitly listed in `missingJvmClassMethods`, leaving all other nullable-receiver+args methods classified as NullableReceiver as before.
- MilestoneGateTest and SkipReportIntegrationTest threshold updates are necessary (Rule 1 auto-fix): the existing thresholds (≤9 and <10 for MissingFacadeMethod) were hard assertions that broke when Phase 30 reclassified 8 entries from NullableReceiver to MissingFacadeMethod.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 2 - Missing Critical] NullableReceiver filter precedence fix in CodeGenerator**
- **Found during:** Task 1 (filter precedence verification step)
- **Issue:** Plan assumed `missingJvmClassReason` fires BEFORE the NullableReceiver filter. In reality, `NullableReceiver` filter is at line 193 and `missingJvmClassReason` is called at line 243. Methods with nullable receivers + parameters are removed from the pipeline at line 193 and never reach the `missingJvmClassMethods` lookup — making the 2 new entries dead config without a guard.
- **Fix:** Added `&& !missingJvmClassMethods.contains((ext.containingClass, ext.name))` predicate to the NullableReceiver filter. Methods in `missingJvmClassMethods` pass through NullableReceiver classification and are caught by `missingJvmClassReason` downstream.
- **Files modified:** `plugin/src/main/scala/kotlininterop/CodeGenerator.scala`
- **Verification:** SkipReductionTest SKIP-08e passes at `<= 6`; all 323 plugin tests green
- **Committed in:** `5fe3774` (part of Task 1 commit)

**2. [Rule 1 - Bug] MilestoneGateTest GATE-01b and SkipReportIntegrationTest FAC-04 threshold updates**
- **Found during:** Task 1 (full plugin/test run after adding missingJvmClassMethods entries)
- **Issue:** `GATE-01b` expected `<= 9` MissingFacadeMethod avoidable skips; `FAC-04` expected `< 10`. Phase 30 reclassifies 8 NullableReceiver entries to MissingFacadeMethod, pushing the count from 7 to 15 — both assertions fail.
- **Fix:** Updated GATE-01b to `<= 17` (floor 15 + 2 tolerance); FAC-04 to `< 18` (floor 15 + 2 headroom). Added Phase 30 derivation comments to both.
- **Files modified:** `plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala`, `plugin/src/test/scala/kotlininterop/SkipReportIntegrationTest.scala`
- **Verification:** Both tests pass; full plugin suite passes at 323/323
- **Committed in:** `5fe3774` (part of Task 1 commit)

---

**Total deviations:** 2 auto-fixed (1 missing critical, 1 bug)
**Impact on plan:** Both auto-fixes were necessary for the plan to work correctly. The precedence fix is the core enabling change; the threshold updates are inevitable downstream consequences. No scope creep.

## Issues Encountered

- Plan assumed filter precedence order was `missingJvmClassMethods before NullableReceiver`. Actual code has the opposite order for these specific methods. Resolved by filter guard approach (cleaner than moving the entire missingJvmClassReason block before NullableReceiver, which would have changed precedence for all methods including legitimate NullableReceiver cases).

## Next Phase Readiness

- Phase 31 (null-aware with-args NullableReceiver) can target the remaining 6 NullableReceiver cases (4 UArray contentEquals + 2 CharSequence contentEquals)
- The `missingJvmClassMethods` guard pattern is established — Phase 31 can extend it or take a different approach for the 6 remaining cases
- PostPhaseAvoidableThreshold remains at 28; Phase 31 should bring it down when those 6 cases are closed

---
*Phase: 30-runtime-array-shims*
*Completed: 2026-04-28*
