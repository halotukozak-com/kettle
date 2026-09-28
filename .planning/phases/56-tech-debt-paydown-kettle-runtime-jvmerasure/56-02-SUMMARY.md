---
phase: 56-tech-debt-paydown-kettle-runtime-jvmerasure
plan: 02
subsystem: compiler-internals
tags: [kotlin, scala3, tasty, coroutines, jvm-erasure, kettle-runtime, kettle-mapper, gate, bookkeeping]

# Dependency graph
requires:
  - phase: 56-01
    provides: the RUNTIME-01 FutureContinuation.complete fix and the ERASURE-01 overloadKey fix, both test-first
provides:
  - "56-GATE-EVIDENCE.md: a clean both-legs seven-module gate with SC1/SC2/SC3 verdicts, all PASS"
  - "RUNTIME-01 and ERASURE-01 ticked [x]/Validated in REQUIREMENTS.md, backed by measured gate evidence"
  - "Phase 56 marked Complete 2/2 in ROADMAP.md; STATE.md points to Phase 57"
affects: [57-ergonomics-ground-truth-spikes, 65-coroutines-02, 66-coroutines-03, 67-coroutines-04, 68-coroutines-05, 69-coroutines-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "closing-plan bookkeeping performed entirely by hand (Edit/Write), never via a gsd-tools state/roadmap/requirements-mutating subcommand, per this project's own confirmed-repeatedly convention"

key-files:
  created:
    - .planning/phases/56-tech-debt-paydown-kettle-runtime-jvmerasure/56-GATE-EVIDENCE.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md
    - .planning/phases/56-tech-debt-paydown-kettle-runtime-jvmerasure/56-VALIDATION.md

key-decisions:
  - "Ran both Scala legs (default 3.9.0, LTS 3.3.8) from a clean --rerun-tasks start, reading per-module counts from JUnit XML after each leg since --rerun-tasks overwrites the prior leg's XML"
  - "Treated the Phase-53/54/55-disclosed SuspendClassMemberRuntimeRoundTripTest :: SC2 Unit-returning abstract interface member test flipping from FAILED to PASSED as the real end-to-end proof backing RUNTIME-01's SC1, not merely a side observation"
  - "All REQUIREMENTS.md/ROADMAP.md/STATE.md/56-VALIDATION.md edits made via direct Edit/Write only; zero gsd-tools state/roadmap/requirements-mutating subcommand invocations"

patterns-established:
  - "Gate re-run before bookkeeping: never tick a requirement from a prior plan's own test run alone — this closing plan re-ran the full seven-module gate on both legs from a clean --rerun-tasks start before making the RUNTIME-01/ERASURE-01 call"

requirements-completed: [RUNTIME-01, ERASURE-01]

# Metrics
duration: 30min
completed: 2026-09-28
---

# Phase 56 Plan 02: Tech-Debt Paydown (kettle-runtime + JvmErasure) — CLOSING Summary

**Clean both-legs seven-module gate confirms RUNTIME-01 and ERASURE-01 both fixed with zero regressions — kettle-runtime grew 14→17 tests, kettle-compiler-plugin's one pre-existing Unit-boxing failure dropped to zero on both legs — and hand-ticks both requirements Validated, closing Phase 56.**

## Performance

- **Duration:** ~30 min (default leg `BUILD SUCCESSFUL in 10m 43s`, LTS leg `BUILD SUCCESSFUL in 10m 36s`, plus evidence-writing and bookkeeping)
- **Tasks:** 2 completed
- **Files modified:** 5 (1 created, 4 modified)

## Accomplishments
- Ran the seven-module `--rerun-tasks` gate from a clean start on both Scala 3 legs (default 3.9.0, LTS 3.3.8): both `BUILD SUCCESSFUL`, zero failures/errors in every one of the seven modules.
- Confirmed the exact, real, anticipated positive side effect: `SuspendClassMemberRuntimeRoundTripTest :: SC2 did-not-suspend -- Unit-returning abstract interface member` — the test `53-GATE-EVIDENCE.md`, `54-GATE-EVIDENCE.md`, and `55-GATE-EVIDENCE.md` each disclosed as failing (`true:kotlin.Unit`) — now passes with `true:()` on both legs, direct JUnit XML inspection, no `<failure>`/`<error>` element on either leg.
- Wrote `56-GATE-EVIDENCE.md` with SC1/SC2/SC3 verdicts (all PASS), quoted real RED/GREEN evidence from 56-01, both-legs gate count tables, a frozen-boundary proof (`src/main` changes across the whole phase confined to exactly `FutureContinuation.scala` and `JvmErasure.kt`), and the RUNTIME-01/ERASURE-01 bookkeeping call.
- Hand-ticked RUNTIME-01 and ERASURE-01 `[x]`/Validated in `REQUIREMENTS.md` (traceability rows, Coverage block, footer), marked Phase 56 Complete 2/2 in `ROADMAP.md` (top checklist, plan list, progress row, narrative), and updated `STATE.md` (milestone_name, status, stopped_at, last_updated, last_activity, progress counters, Current Position) to point to Phase 57 — every edit direct Edit/Write, zero `gsd-tools` state/roadmap/requirements-mutating subcommand invocations.
- Marked the long-carried `STATE.md` blocker (the kettle-runtime Unit-boxing gap, open since Phase 53/the v1.7 milestone audit) RESOLVED.

## Task Commits

Each task was committed atomically:

1. **Task 1: Clean both-legs gate and 56-GATE-EVIDENCE.md** - `9c53e98e` (docs)
2. **Task 2: RUNTIME-01 + ERASURE-01 bookkeeping by hand** - `51f25bb1` (docs)

_Note: both tasks are `tdd="false"` (measurement/bookkeeping, not code); each has a single commit._

## GREEN evidence

**Default/latest leg (Scala 3.9.0)**, `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-runtime:test :kettle-compiler-plugin:test :kettle-testkit:test :kettle-consumer:test --rerun-tasks --continue`: `BUILD SUCCESSFUL in 10m 43s`, 76/76 tasks executed.

```
kettle-model:test              139 tests, 0 failures, 0 errors, 0 skipped
kettle-mapper:test              271 tests, 0 failures, 0 errors, 0 skipped
kettle-tasty-emitter:test       534 tests, 0 failures, 0 errors, 0 skipped
kettle-runtime:test              17 tests, 0 failures, 0 errors, 0 skipped
kettle-compiler-plugin:test     523 tests, 0 failures, 0 errors, 0 skipped
kettle-testkit:test             244 tests, 0 failures, 0 errors, 1 skipped
kettle-consumer:test              37 tests, 0 failures, 0 errors, 0 skipped
```

**LTS leg (Scala 3.3.8, `-PscalaTestVersion=3.3.8`)**: `BUILD SUCCESSFUL in 10m 36s`, 76/76 tasks executed.

```
kettle-model:test              139 tests, 0 failures, 0 errors, 0 skipped
kettle-mapper:test              271 tests, 0 failures, 0 errors, 0 skipped
kettle-tasty-emitter:test       534 tests, 0 failures, 0 errors, 0 skipped
kettle-runtime:test              17 tests, 0 failures, 0 errors, 0 skipped
kettle-compiler-plugin:test     523 tests, 0 failures, 0 errors, 3 skipped
kettle-testkit:test             244 tests, 0 failures, 0 errors, 1 skipped
kettle-consumer:test              37 tests, 0 failures, 0 errors, 0 skipped
```

Delta vs `55-GATE-EVIDENCE.md`'s own baseline: `kettle-runtime` `14 -> 17` (56-01's three new identity tests); `kettle-compiler-plugin` `523 tests, 1 failures -> 523 tests, 0 failures` on both legs (same total count, the one pre-existing failure gone); every other module byte-identical. Zero golden-byte movement (`git diff --stat 7c74c5c0..f8cffddf -- '*/src/test/resources' '*golden*'` empty).

## Files Created/Modified
- `.planning/phases/56-tech-debt-paydown-kettle-runtime-jvmerasure/56-GATE-EVIDENCE.md` - SC1/SC2/SC3 verdicts (all PASS), both-legs gate evidence, frozen boundary, bookkeeping call
- `.planning/REQUIREMENTS.md` - RUNTIME-01/ERASURE-01 ticked `[x]`/Validated with citations; traceability rows `Pending -> Validated`; Coverage block `Validated: 2`; footer updated
- `.planning/ROADMAP.md` - Phase 56 top checklist `[x]`, plan list `[x]` with COMPLETE dates, progress table row `2/2 Complete 2026-09-28`, two narrative "not yet started" spots corrected
- `.planning/STATE.md` - milestone_name, status (new leading paragraph + Previously chain), stopped_at, last_updated, last_activity, progress counters (`completed_phases: 1`, `total_plans: 2`, `completed_plans: 2`, `percent: 7`), Current Position, and the carried Blockers/Concerns entry marked RESOLVED
- `.planning/phases/56-tech-debt-paydown-kettle-runtime-jvmerasure/56-VALIDATION.md` - `status: complete`, `nyquist_compliant: true`, `wave_0_complete: true`, Per-Task Verification Map filled with real task IDs/commands (all `✅ green`), Wave 0 and sign-off checkboxes ticked, `Approval: approved 2026-09-28`

## Decisions Made
- Read per-module counts from JUnit XML immediately after each leg's run, before starting the next leg, since `--rerun-tasks` overwrites the prior leg's XML — matching the plan's own explicit warning.
- Treated the now-passing `SuspendClassMemberRuntimeRoundTripTest :: SC2 ... Unit-returning abstract interface member` test as the real, compiled, real-JVM end-to-end proof backing RUNTIME-01's SC1 — not merely a side observation — since it is the exact construct Phases 53/54/55 each disclosed as broken by this same gap.
- Kept the existing `STATE.md` "Previously:" narrative-chaining convention (rather than a flat overwrite) for `status`, `stopped_at`, `last_activity`, and `Current Position`, matching every prior closing-plan precedent (54-03, 55-02) in this repo.
- Additionally marked the long-open `STATE.md` Blockers/Concerns entry for this exact gap RESOLVED, since Phase 56 is precisely the phase that closes it — not explicitly named in the plan's action steps, but a direct, in-scope consequence of ticking RUNTIME-01.

## Deviations from Plan

None - plan executed exactly as written. Both gate legs ran clean on the first attempt (no unrelated transient failure encountered, no re-run needed). All three SC verdicts measured PASS, so Task 2 executed all five of its steps (not the "honest alternative" fallback for a FAIL verdict).

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Phase 56 is fully closed: 2/2 plans, all three ROADMAP success criteria measured PASS, RUNTIME-01 and ERASURE-01 both Validated (2/22 v2.0 requirements).
- `kettle-runtime`'s `FutureContinuation` and `kettle-mapper`'s `JvmErasure.overloadKey` are both proven correct at the unit level and the real-JVM end-to-end level, with zero golden-byte movement — `COROUTINES-02..06` (Phases 65-69) can now build directly on this surface without inheriting either gap.
- No blockers for Phase 57 (Ergonomics Ground-Truth Spikes & Verdicts). NEXT STEP: `/gsd:plan-phase 57`.

---
*Phase: 56-tech-debt-paydown-kettle-runtime-jvmerasure*
*Completed: 2026-09-28*

## Self-Check: PASSED

`.planning/phases/56-tech-debt-paydown-kettle-runtime-jvmerasure/56-GATE-EVIDENCE.md` confirmed present on
disk; `REQUIREMENTS.md`, `ROADMAP.md`, `STATE.md`, `56-VALIDATION.md` all confirmed modified with the exact
grep patterns the plan's own acceptance criteria specify (see Task 1/Task 2 acceptance-criteria greps, all
matched). Both task commits (`9c53e98e`, `51f25bb1`) confirmed present in `git log --oneline`. The
`gsd-tools.cjs frontmatter get .planning/STATE.md --field progress` read-only check printed
`"completed_plans": "2"` as required. `git status --short` confirms `.planning/phases/38-companion-surface-backing/`
and the other three unrelated phase directories (`39-*`, `40-*`, `40.1-*`) remain untracked (`??`), never
staged or committed by either task.
