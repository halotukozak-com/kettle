---
phase: 55-milestone-acceptance-real-end-to-end-proof
plan: 01
subsystem: testing
tags: [kotlin, scala3, tasty, coroutines, suspendCoroutine, junit5, dotc, kctfork]

# Dependency graph
requires:
  - phase: 49-54
    provides: full suspend-fun support across the mapper/emitter/runtime-backing/kettle-runtime pipeline (SUSPEND-01..07)
provides:
  - one new real-pipeline acceptance test class proving SUSPEND-08's four success criteria against a
    purpose-built fixture, on both Scala 3 matrix legs
affects: [55-02]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Purpose-built, honestly-labeled toy fixture (warehouse stock ledger) mirrors the
      SuspendOverloadRuntimeRoundTripTest.kt companion/fixture/run harness idiom exactly, reused verbatim"
    - "Cross-thread resumeWith(Result.failure(...)) proven through the REAL derivation pipeline (kotlinc ->
      Kettle plugin -> TastyAttributionPass -> derived StockLedger facade), not a raw *Kt classfile reference"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendMilestoneAcceptanceTest.kt
    - .planning/phases/55-milestone-acceptance-real-end-to-end-proof/evidence/55-01-leg-latest.txt
    - .planning/phases/55-milestone-acceptance-real-end-to-end-proof/evidence/55-01-leg-lts.txt
  modified:
    - .planning/ROADMAP.md

key-decisions:
  - "Single test class (not split) covering all five tests, matching the plan's authored structure"
  - "Fixture domain: toy warehouse stock ledger (LoadingDock, binLabel, StockLedger.unitsOnHand/restock/rejectShipment) — no overlap with the four consumer-showcase libraries' domains"

requirements-completed: []  # deliberately empty — this is not the phase's closing plan; SUSPEND-08 is not ticked here (55-02 owns that)

# Metrics
duration: ~15min
completed: 2026-09-25
---

# Phase 55 Plan 01: Real End-to-End Suspend Acceptance Fixture Summary

**New `SuspendMilestoneAcceptanceTest.kt` compiles a purpose-built warehouse-ledger Kotlin fixture through the real kotlinc -> Kettle plugin -> TastyAttributionPass -> real `-Werror` scalac -> real JVM pipeline, proving all four SUSPEND-08 success criteria (derivation cleanliness, no-kotlinx, fast path, genuine suspend/resume, and cross-thread `resumeWith(Result.failure(...))` -> failed `Future`) on both Scala 3 matrix legs.**

## Performance

- **Duration:** ~15 min
- **Started:** 2026-09-25T05:2x:xxZ (approx, first commit 05:28:51Z)
- **Completed:** 2026-09-25T05:31:25Z
- **Tasks:** 2/2 completed
- **Files modified:** 4 (1 test file created, 2 evidence files created, 1 doc file hand-edited)

## Accomplishments
- Built a purpose-built, honestly-labeled toy warehouse-ledger Kotlin fixture (`kettle.sample.warehouse`: `LoadingDock`, `binLabel`, `StockLedger`) using only stdlib `kotlin.coroutines.suspendCoroutine` — no `kotlinx-coroutines` anywhere.
- Proved derivation cleanliness (zero Kettle warnings, zero runtime-backing skips, correct `.tasty` files for `StockLedger`, `LoadingDock`, and exactly one top-level `$package.tasty` facade).
- Proved the no-kotlinx run classpath: `kotlinx.coroutines.CoroutineScope` fails to load; `kotlin.coroutines.Continuation` loads fine (positive control).
- Proved the "did not suspend" fast path on a real JVM: `true:WIDGET-7/bin-3|true:13`.
- Proved genuine suspend/resume across threads via `suspendCoroutine`: `false:WIDGET-7:42@kettle-dock-worker`.
- Proved the one genuinely new shape in this phase — a cross-thread `resumeWith(Result.failure(...))` surfacing as a failed `Future`, driven through the real derived `StockLedger` facade (never a raw `*Kt` reference): `false:true:java.lang.IllegalStateException:shipment rejected for WIDGET-7@kettle-dock-worker|cause=null|crossThread=true`.
- Ran all 5 tests on both Scala 3 matrix legs (3.9.0 default, 3.3.8 LTS), each with `tests="5" skipped="0" failures="0" errors="0"`, recorded in per-leg evidence files.

## Task Commits

Each task was committed atomically:

1. **Task 1: Acceptance fixture + derivation, no-kotlinx, fast-path, and suspend/resume tests** - `4011ade7` (test)
2. **Task 2: Cross-thread failure test + both-legs scoped runs with per-leg evidence** - `9967a915` (test)

**Plan metadata:** this SUMMARY + ROADMAP.md hand-edit (committed separately per executor protocol)

_Note: tdd="false" per plan — this is a proof phase; no production code was written._

## Files Created/Modified
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendMilestoneAcceptanceTest.kt` - the new acceptance test class: fixture + 5 tests
- `.planning/phases/55-milestone-acceptance-real-end-to-end-proof/evidence/55-01-leg-latest.txt` - default-leg (3.9.0) scoped-run evidence
- `.planning/phases/55-milestone-acceptance-real-end-to-end-proof/evidence/55-01-leg-lts.txt` - LTS-leg (3.3.8) scoped-run evidence
- `.planning/ROADMAP.md` - hand-edited: `55-01-PLAN.md` checkbox ticked with completion date; Phase 55 progress row updated `0/2 Planned` -> `1/2 In Progress`

## Decisions Made
- Kept the plan's authored fixture and test bodies verbatim (no restructuring needed — all acceptance criteria and asserted strings matched on the first real run).
- `--rerun` (not `--rerun-tasks`) was accepted by Gradle for both scoped-leg runs; no substitution was needed.

## Deviations from Plan

None — plan executed exactly as written. Every assertion in the plan's task bodies passed on the first real run against the real pipeline; no fixture or assertion had to be adjusted for `-Werror` cross-leg compatibility.

## Findings

None — every asserted string (`true:WIDGET-7/bin-3|true:13`, `false:WIDGET-7:42@kettle-dock-worker`, `false:true:java.lang.IllegalStateException:shipment rejected for WIDGET-7@kettle-dock-worker|cause=null|crossThread=true`) matched exactly on both Scala 3 legs on the first attempt. No `-Werror` divergence between legs. No leg-swap failure (each leg's XML carried the expected, and only the expected, `scalac leg:` version line).

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- 55-02 (CLOSING) can proceed: run `scripts/blanket-gate.sh` on both legs, write `55-GATE-EVIDENCE.md` with SC1-SC4 verdicts, and perform the actual SUSPEND-08 + milestone bookkeeping (REQUIREMENTS.md/STATE.md), none of which this plan touched.
- No blockers. Zero `src/main` changes were made by this plan (`git diff --stat` over both commits' ranges against `*/src/main/*` is empty), confirmed by direct check.

---
*Phase: 55-milestone-acceptance-real-end-to-end-proof*
*Completed: 2026-09-25*

## Self-Check: PASSED

- FOUND: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendMilestoneAcceptanceTest.kt
- FOUND: .planning/phases/55-milestone-acceptance-real-end-to-end-proof/evidence/55-01-leg-latest.txt
- FOUND: .planning/phases/55-milestone-acceptance-real-end-to-end-proof/evidence/55-01-leg-lts.txt
- FOUND: .planning/phases/55-milestone-acceptance-real-end-to-end-proof/55-01-SUMMARY.md
- FOUND commit: 4011ade7
- FOUND commit: 9967a915
