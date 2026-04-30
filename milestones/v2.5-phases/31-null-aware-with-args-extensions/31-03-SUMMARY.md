---
phase: 31-null-aware-with-args-extensions
plan: 03
subsystem: test-gate
tags: [kotlin-interop, skip-reduction, test-gate, NullableReceiver, SkipReason, phase-close]

requires:
  - phase: 31-null-aware-with-args-extensions
    plan: 01
    provides: generateOpaqueOperatorRelays extended with null-aware contentEquals for 4 UArray classes
  - phase: 31-null-aware-with-args-extensions
    plan: 02
    provides: NullableReceiver-with-args filter removed; buildNullGuardedDefSyntax emitting CharSequence contentEquals

provides:
  - SKIP-08e tightened from assert(<= 6) to assertEquals(== 0) — atomic regression gate
  - PostPhaseAvoidableThreshold reduced from 28 to 22 (17 floor + 5 tolerance)
  - SkipReason.NullableReceiver.isAvoidable flipped from true to false (all 16 cases handled by Phase 31)
  - MilestoneGateTest GATE-01a threshold updated 28 → 22
  - MilestoneGateTest GATE-01b NullableReceiver clause tightened to assertEquals(== 0)
  - SkipReportTest + SkipReasonReductionTest updated to reflect Phase 31 reclassification
  - Full multi-module suite (plugin + runtime + example) confirmed green — 0 regressions

affects:
  - Phase 32 (InlineDecompiler expansion) — avoidable floor is now 17

tech-stack:
  added: []
  patterns:
    - "Phase close-out pattern: flip SkipReason.isAvoidable + tighten test threshold atomically (mirrors Phase 29-04 OperatorName close-out)"
    - "assertEquals(actual, 0, msg) for clearer diff output vs assert(x == 0, msg)"

key-files:
  created: []
  modified:
    - plugin/src/main/scala/kotlininterop/SkipReason.scala
    - plugin/src/test/scala/kotlininterop/SkipReductionTest.scala
    - plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala
    - plugin/src/test/scala/kotlininterop/SkipReportTest.scala
    - plugin/src/test/scala/kotlininterop/SkipReasonReductionTest.scala

key-decisions:
  - "SkipReason.NullableReceiver.isAvoidable flipped to false in Phase 31 close-out — all 16 cases are now handled: 10 via runtime shim (Phase 30 MissingFacadeMethod), 4 UArray via WrapperGenerator relay (Plan 31-01), 2 CharSequence via CodeGenerator nullableBlocks path (Plan 31-02)"
  - "SkipReportTest + SkipReasonReductionTest updated as part of the reclassification — both had isAvoidable=true assertions for NullableReceiver; mirrors Phase 29-04 pattern for OperatorName"

patterns-established:
  - "Three-part close-out flip: SkipReductionTest assertion + MilestoneGateTest threshold + SkipReason.isAvoidable flag (mirrors Phase 29-04 OperatorName close-out)"
  - "Phase 31 closes NullableReceiver permanently: avoidable floor drops from 28 to 22 (17 floor + 5 tolerance)"

requirements-completed:
  - NULLARG-06

duration: 8min
completed: 2026-04-29
---

# Phase 31 Plan 03: Atomic Gate Flip — NullableReceiver Reclassified as Inherent

**`SkipReason.NullableReceiver.isAvoidable` reclassified to `false`; SKIP-08e tightened to `== 0`; `PostPhaseAvoidableThreshold` reduced from 28 to 22 — Phase 31 null-aware with-args extensions milestone complete**

## Performance

- **Duration:** ~8 min
- **Started:** 2026-04-29T14:55:00Z
- **Completed:** 2026-04-29T15:02:30Z
- **Tasks:** 1 (single atomic gate flip)
- **Files modified:** 5

## Accomplishments

- Updated `SkipReason.scala`:
  - `NullableReceiver.isAvoidable`: flipped from `true` to `false` with full rationale comment:
    - 10 cases: reclassified to MissingFacadeMethod via runtime shim (Phase 30 ArrayContentEqualsSyntax)
    - 4 cases: UArray contentEquals emit via WrapperGenerator opaque-receiver relay (Phase 31-01)
    - 2 cases: CharSequence contentEquals emit via CodeGenerator nullableBlocks path (Phase 31-02)
- Updated `SkipReductionTest.scala`:
  - Comment block: updated derivation arithmetic to reflect Phase 31 close-out
  - `PostPhaseAvoidableThreshold`: reduced from `28` to `22` (17 floor + 5 tolerance)
  - `SKIP-08e`: flipped from `assert(<= 6)` to `assertEquals(0, ...)` with updated test name and richer failure message
- Updated `MilestoneGateTest.scala`:
  - `GATE-01a`: updated from `<= 28` to `<= 22` with Phase 31 rationale comment
  - `GATE-01b` NullableReceiver clause: flipped from `assert(<= 16)` to `assertEquals(0, ...)` with Phase 31 close-out message
- Updated `SkipReasonReductionTest.scala`:
  - NullableReceiver test: flipped from `assert(isAvoidable)` to `assert(!isAvoidable)` with Phase 31 rationale
  - Updated class docblock comment to reflect Phase 31 reclassification
- Updated `SkipReportTest.scala`:
  - Removed `SkipReason.NullableReceiver("method")` from the avoidable list
  - Added `SkipReason.NullableReceiver("method")` to the inherent list

## Threshold Derivation Arithmetic

```
Pre-Phase-31 avoidable floor:  28 = NullableReceiver:6 + OperatorName:0 + MissingFacadeMethod:17 + 5 tolerance
Post-Phase-31 avoidable floor: 22 = NullableReceiver:0 + OperatorName:0 + MissingFacadeMethod:17 + 5 tolerance
                                         (6 remaining cases closed by Plans 31-01 + 31-02)
NullableReceiver all-time breakdown:
  16 (original) → 6 (after Phase 30 shim) → 0 (after Phase 31 relay + emit)
```

## Edited Assertion Sites

| Site | File | Change |
|------|------|--------|
| Comment block | SkipReductionTest.scala | Updated arithmetic for Phase 31 |
| `PostPhaseAvoidableThreshold` | SkipReductionTest.scala | `28` → `22` |
| `SKIP-08e` test | SkipReductionTest.scala | `assert(<= 6)` → `assertEquals(0, ...)` |
| `NullableReceiver.isAvoidable` | SkipReason.scala | `true` → `false` with Phase 31 rationale |
| `GATE-01a` threshold | MilestoneGateTest.scala | `<= 28` → `<= 22` with Phase 31 rationale |
| `GATE-01b` NullableReceiver | MilestoneGateTest.scala | `assert(<= 16)` → `assertEquals(0, ...)` |
| `isAvoidable avoidable list` | SkipReportTest.scala | Removed `NullableReceiver` from avoidable list |
| `isAvoidable inherent list` | SkipReportTest.scala | Added `NullableReceiver` to inherent list |
| `NullableReceiver test` | SkipReasonReductionTest.scala | Flipped to assert `!isAvoidable` |

## Full Multi-Module Suite Results

| Suite | Tests | Status |
|-------|-------|--------|
| `sbt plugin/test` | 346 | All passed |
| `sbt runtime/test` | 274 | All passed |
| `sbt example/test` | 578 | All passed |

Total: 1198 tests, 0 failures, 0 regressions.

## Avoidable Skip Diagnostic Confirmation

- **NullableReceiver avoidable count:** 0 (SKIP-08e gate passes)
- **OperatorName avoidable count:** 0 (SKIP-08f gate — Phase 29 invariant preserved)
- **Total avoidable count:** <= 22 (GATE-01a gate passes with new threshold)
- **MissingFacadeMethod:** <= 17 (GATE-01b tolerance — Phase 30 invariant preserved)

## Task Commits

1. **feat(31-03): atomic gate flip — NullableReceiver reclassified as inherent, thresholds tightened** — `4d33b73`

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] SkipReasonReductionTest + SkipReportTest had hardcoded isAvoidable=true assertions for NullableReceiver**
- **Found during:** Task 1 — full `plugin/test` run (ULongRangeRelayTest git-diff check triggered pre-commit; SkipReasonReductionTest/SkipReportTest identified via grep before running)
- **Issue:** Both tests asserted `NullableReceiver.isAvoidable == true` (pre-Phase-31 contract). After the SkipReason flip, these would be incorrect.
- **Fix:** Updated both tests to reflect the Phase 31 reclassification (inherent, not avoidable). Added explanatory comments. Mirrors Phase 29-04 pattern for OperatorName.
- **Files modified:** `SkipReportTest.scala`, `SkipReasonReductionTest.scala`
- **Commit:** 4d33b73

### Out of Scope Discoveries

None deferred.

## Phase 31 Closure Note

**Pattern established:** "WrapperGenerator relay extension (Plans 01-02) + SkipReason reclassification (Plan 03)" works cleanly as a three-plan phase. Reusable for future phases that close avoidable categories.

Avoidable floor after Phase 31:
```
NullableReceiver:    0  (all 16 cases handled — reclassified to inherent)
OperatorName:        0  (Phase 29)
MissingFacadeMethod: 17 (7 original + 10 reclassified from NullableReceiver via Phase 30 shim)
Total avoidable:     17 (threshold guard: <= 22 with +5 tolerance)
```

Phase 32 target: InlineDecompiler expansion (MissingFacadeMethod inline-only cases).

## Handoff

Phase 31 complete — ready for Phase 32 (InlineDecompiler expansion). NullableReceiver category permanently inherent; any future regression caught by compile-test.

## Self-Check: PASSED

- FOUND: plugin/src/main/scala/kotlininterop/SkipReason.scala
- FOUND: plugin/src/test/scala/kotlininterop/SkipReductionTest.scala
- FOUND: plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala
- FOUND: plugin/src/test/scala/kotlininterop/SkipReportTest.scala
- FOUND: plugin/src/test/scala/kotlininterop/SkipReasonReductionTest.scala
- FOUND: .planning/phases/31-null-aware-with-args-extensions/31-03-SUMMARY.md
- FOUND: commit 4d33b73 (feat 31-03 gate flip)
