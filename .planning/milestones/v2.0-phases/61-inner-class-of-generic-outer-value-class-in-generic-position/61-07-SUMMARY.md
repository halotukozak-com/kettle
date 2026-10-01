---
phase: 61-inner-class-of-generic-outer-value-class-in-generic-position
plan: 07
subsystem: testing, planning-docs
tags: [gate, blanket-gate, frozen-boundary, bookkeeping, closing-plan, kotlin, scala3]

# Dependency graph
requires:
  - phase: 61 (plans 61-01 through 61-06)
    provides: "The full INNER-02 promoted-type-parameter fix, the VALCLASS-06 re-verification, and the
      A10 generic-bridge override-boxing fix, all committed and evidence-backed, for this plan's own
      gate and bookkeeping to judge"
provides:
  - "A both-legs blanket gate run at Phase 61's own final HEAD, with the one failure fully classified
    and source-attributed to a foreign, unrelated CI-fix commit, not any Phase 61 commit"
  - "A frozen-boundary proof confirming Phase 61's own real production footprint is exactly 5
    mapper/model/front-end files, zero pickler/runtime-backing change, zero golden-byte movement"
  - "61-GATE-EVIDENCE.md judging SC1-SC3 PASS and A10 FIXED from committed evidence, with every
    structurally-open residual disclosed, not silently dropped"
  - "REQUIREMENTS.md/ROADMAP.md/STATE.md/61-VALIDATION.md hand-edited to close Phase 61: INNER-02 and
    VALCLASS-06 Validated, a new requirement VALCLASS-08 minted and Validated for the A10 fix, Phase 62
    named next"
affects: [62 (Value-Class Deep-Cut, already executing concurrently as of this plan's own close)]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Regenerating a leftover evidence file from a crashed prior attempt, rather than trusting it
      as-is, once the gate's own tested HEAD had moved past the point that file was computed at"
    - "Classifying a gate failure as foreign-commit-attributed (rule c) via direct git show/diff
      reading of the failing stack trace's own root cause, rather than a re-run, when the bug is
      already deterministically reproduced twice (once per leg) within a single gate invocation"

key-files:
  created:
    - .planning/phases/61-inner-class-of-generic-outer-value-class-in-generic-position/evidence/61-07-blanket-gate.txt
    - .planning/phases/61-inner-class-of-generic-outer-value-class-in-generic-position/61-GATE-EVIDENCE.md
    - .planning/phases/61-inner-class-of-generic-outer-value-class-in-generic-position/61-07-SUMMARY.md
  modified:
    - .planning/phases/61-inner-class-of-generic-outer-value-class-in-generic-position/evidence/61-07-frozen-boundary.txt
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md
    - .planning/phases/61-inner-class-of-generic-outer-value-class-in-generic-position/61-VALIDATION.md

key-decisions:
  - "Regenerated (not reused as-is) the leftover evidence/61-07-frozen-boundary.txt from the crashed
    prior attempt, since it was computed at HEAD 966ab161 — one foreign commit short of a460f0a6, the
    HEAD this run's own gate actually tested"
  - "Ran the blanket gate ONCE, not twice, for its one failure — the failure is foreign-commit-attributed
    (rule c), not pre-existing/environmental (rule b); the two legs' own independent, identical failures
    already supply the 'reproduced twice' evidence a re-run would otherwise exist to provide"
  - "Minted VALCLASS-08 for A10, not VALCLASS-07 — VALCLASS-07 was already claimed mid-phase by a
    concurrent Phase 62-04 commit (b8c91389) for an unrelated value-class-member-bridging concern"
  - "Used +7 plans (not this plan's own literal '+6') for STATE.md's total_plans/completed_plans delta —
    Phase 61 genuinely executed 7 plans, matching Phase 60's own precedent of counting its own closing
    plan in its own total"

patterns-established: []

requirements-completed: [INNER-02, VALCLASS-06]

# Metrics
duration: ~2h10min
completed: 2026-09-29
---

# Phase 61 Plan 07: Closing — Blanket Gate, Gate Evidence, Bookkeeping Summary

**Both-legs blanket gate at Phase 61's own final HEAD found exactly one failure, fully classified and source-attributed (via `git show`) to a single foreign, unrelated CI-fix commit's own deterministic `--no-daemon` CLI-argument-placement bug — every one of the 14 SC-critical test classes this plan names stayed green with zero failures/skips on both legs (28/28); INNER-02 and VALCLASS-06 are ticked Validated, and a new requirement `VALCLASS-08` is minted and immediately ticked for the A10 generic-bridge override-boxing fix.**

## Performance

- **Duration:** ~2h10min (dominated by the ~76-minute both-legs gate run itself, plus a prior network
  429-recovery check)
- **Started:** 2026-09-29T13:00:00Z (approx.)
- **Completed:** 2026-09-29T16:46:00Z
- **Tasks:** 3/3 completed
- **Files modified:** 8 (2 new evidence files, 1 new gate-evidence doc, 1 new summary, 1 regenerated
  evidence file, 4 hand-edited planning docs)

## Accomplishments

- Confirmed the Maven Central 429 rate-limit (which had failed a prior, crashed attempt at this same
  plan) had cleared before committing to a full gate run (`curl -sI` → `200`, not `429`).
- Regenerated `evidence/61-07-frozen-boundary.txt` (the leftover from the crashed prior attempt was
  computed at HEAD `966ab161`, one foreign commit short of `a460f0a6`, the HEAD this run's own gate
  actually tested) — 31 total commits in `BASE..a460f0a6`, 17 Phase 61's own, 14 foreign (8 planning-doc,
  5 Phase 62 source, 1 unrelated CI fix), production footprint confirmed exactly 5 mapper/model/
  front-end files, zero pickler/runtime-backing change, zero golden-byte movement.
- Ran the full both-legs blanket gate (`KETTLE_GATE_ALLOW_DIRTY=1` disclosed — the dirty tree belonged
  entirely to the concurrent Phase 62-04 session, never actually tested since ephemeral worktrees check
  out from HEAD, not the dirty working copy). `lts` FAIL / `latest` CANCELLED, both independently hitting
  the identical 4-test failure in `kettle-gradle-plugin`'s `ConsumerTransformCachingTest`, root-caused by
  reading the failing stack trace and the commit diff to a single, named, foreign commit (`a460f0a6`)
  appending `--no-daemon` AFTER the task-name vararg in `GradleRunner.withArguments(...)` — Gradle's own
  CLI parser treats it as an unrecognized task-level option, failing before the nested build starts. Not
  a re-run (the bug's determinism was already independently confirmed twice, once per leg, within this
  one invocation).
- Every one of the 14 SC-critical test classes this plan's own action step names is GREEN with zero
  failures/skips on both legs (28/28 leg-class combinations), read from each leg's own real JUnit XML —
  including `ValueClassAcceptanceTest` (now 12/12, closing 61-06's own disclosed residual now that the
  concurrent Phase 62 work that caused it has landed).
- Cleaned up both gate worktrees after harvesting their JUnit XML (`git worktree list` after cleanup:
  main worktree only, a cleaner result than the pre-run state, which itself carried two stale leftover
  worktrees from the crashed prior attempt).
- Wrote `61-GATE-EVIDENCE.md`: SC1/SC2/SC3 all PASS from committed evidence, A10 FIXED with full (not
  same-module-only) cross-jar detection scope, a `## Structurally open` section naming every residual
  (the deeper type-reshaping interface chain 61-06 explicitly left unmeasured for A10; `List<UserId>`'s
  continued, deliberate refusal, owned by VALCLASS-03/Phase 62), and a `## Bookkeeping call` minting
  `VALCLASS-08` (not `VALCLASS-07`, already claimed mid-phase by a concurrent Phase 62-04 commit for an
  unrelated concern).
- Hand-edited `REQUIREMENTS.md` (INNER-02 and VALCLASS-06 ticked Validated, VALCLASS-06's own imprecise
  `List<UserId>` wording clarified in place, `VALCLASS-08` minted and ticked, traceability table and
  Coverage block updated 13/23), `ROADMAP.md` (Phase 61's own stale Goal text corrected to describe the
  real mapper-only mechanisms built, mirroring Phase 60's own precedent; top checklist and all 7 plans
  ticked; Progress row updated), `STATE.md` (phase closed, Phase 62 next, two new Pending Todos), and
  `61-VALIDATION.md` (`wave_0_complete: true`, 16 real task IDs replacing every `61-0X-0Y`/`TBD`
  placeholder, Wave 0 checklist ticked) — all by hand, zero `gsd-tools` mutating subcommand invoked.

## Task Commits

1. **Task 1: Both-legs blanket gate and frozen boundary** - `fc51a8e6` (docs)
2. **Task 2: 61-GATE-EVIDENCE.md** - `42c63d7c` (docs)
3. **Task 3: Hand-edited bookkeeping** - `b0d10182` (docs)

## Files Created/Modified

- `.planning/phases/61-.../evidence/61-07-blanket-gate.txt` - new: full gate command/env/summary,
  failure classification (foreign-commit-attributed), 14-class per-leg JUnit XML table, cleanup proof
- `.planning/phases/61-.../evidence/61-07-frozen-boundary.txt` - regenerated at the gate's own tested
  HEAD (`a460f0a6`, not the crashed prior attempt's `966ab161`): full commit log, per-file per-commit
  disaggregation, main-tree HEAD-drift disclosure
- `.planning/phases/61-.../61-GATE-EVIDENCE.md` - new: SC1-SC3 verdicts, A10 status, Structurally open,
  Gate, Frozen boundary, New findings, What this phase did NOT do, Bookkeeping call
- `.planning/REQUIREMENTS.md` - INNER-02/VALCLASS-06 ticked Validated; new `VALCLASS-08` minted and
  ticked; traceability rows, Coverage block, footer updated
- `.planning/ROADMAP.md` - Phase 61 Goal text corrected; top checklist and all 7 plans ticked; Progress
  row updated
- `.planning/STATE.md` - frontmatter (`milestone_name`, `status`, `stopped_at`, `last_updated`,
  `last_activity`, `progress`) and body (`## Current Position`, `### Pending Todos`) updated, Phase 61
  closed, Phase 62 next
- `.planning/phases/61-.../61-VALIDATION.md` - `wave_0_complete: true`, 16 real task-ID rows, Wave 0
  checklist ticked
- `.planning/phases/61-.../61-07-SUMMARY.md` - this file

## Decisions Made

- **Regenerated the leftover frozen-boundary evidence file** rather than reusing it as-is: it was
  computed at HEAD `966ab161`, one foreign commit short of `a460f0a6` (the CI-fix commit explicitly named
  in this plan's own prompt, and the HEAD this run's own gate actually checked out and tested). Reusing
  the stale version would have understated the frozen boundary's own foreign-commit disclosure by one
  entry and, more importantly, would not have covered the exact commit whose own bug this gate's failure
  is attributed to.
- **One gate attempt, not two**, for the one classified failure: this plan's own classification rule
  reserves a mandatory re-run for a pre-existing/environmental classification (rule b); this failure is a
  fully understood, deterministic, source-diff-attributed bug in a named foreign commit (rule c) —
  already independently reproduced twice (once per leg) within this single invocation, which supplies the
  same evidentiary value a re-run would exist to provide.
- **`VALCLASS-08`, not `VALCLASS-07`**, for A10's new requirement ID: a concurrent Phase 62-04 commit
  (`b8c91389`) had already minted `VALCLASS-07`/`VALUE_CLASS_MEMBER_BRIDGE` mid-phase for an entirely
  unrelated value-class-member-bridging concern, discovered only by checking `REQUIREMENTS.md`'s own
  current state before minting — using `VALCLASS-07` here would have collided with that already-reserved
  code-level ID.
- **`+7` plans, not this plan's own literal `+6`**, for STATE.md's `total_plans`/`completed_plans` delta:
  Phase 61 genuinely executed 7 plans (61-01 through 61-07, each with a committed `SUMMARY.md` — verified
  by listing the phase directory), matching Phase 60's own precedent of counting its own closing plan
  (60-04) in its own total (4/4, not 3/4). The plan's own action text and acceptance criteria both say
  "+6," which appears to be a copy-paste undercount from this plan's own authoring rather than a real
  measurement; documented explicitly in `STATE.md`'s own `last_activity` narrative rather than silently
  followed or silently overridden.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] This plan's own literal "+6 plans" bookkeeping instruction undercounts by 1**
- **Found during:** Task 3, while computing the `total_plans`/`completed_plans` delta for STATE.md.
- **Issue:** the plan's own action text ("total_plans +6, completed_plans +6") and acceptance criteria
  ("completed_plans increased by 6") both assume 6 plans, but Phase 61 has 7 (`61-01-PLAN.md` through
  `61-07-PLAN.md`, all 7 with a committed `SUMMARY.md` by the end of this plan's own execution).
- **Fix:** used the real, measured count (+7) instead of the plan's own literal (and incorrect) +6,
  documented explicitly as a disclosed deviation in `STATE.md`'s own narrative and this summary, rather
  than silently propagating an undercount into the project's own permanent bookkeeping record.
- **Files modified:** `.planning/STATE.md` (progress block: `total_plans: 29`, `completed_plans: 29`,
  `percent: 43`, computed from `completed_phases: 6` / `total_phases: 14`).
- **Verification:** `ls .planning/phases/61-.../` shows exactly 7 `*-PLAN.md` files, 7 `*-SUMMARY.md`
  files (this plan's own `61-07-SUMMARY.md` being the 7th, created by this same plan).
- **Committed in:** `b0d10182`.

### Disclosed, not auto-fixed: this gate's own one classified failure

Already covered in full detail above and in `61-GATE-EVIDENCE.md`'s own `## Gate` section — a
deterministic bug in a foreign, unrelated CI-fix commit (`a460f0a6`), not any Phase 61 commit, not in
Phase 61's own frozen-boundary footprint. Not fixed by this plan (out of scope — belongs to whoever owns
that commit next); named as a new Pending Todos entry in `STATE.md` for future routing.

### Disclosed, not auto-fixed: main-tree HEAD drift during the gate's own run window

The main working tree's own HEAD moved from `a460f0a6` to `2c1c9692` during this gate's own ~76-minute
run window, from a different, concurrently-executing session (Phase 62 plans 62-04/62-05 continuing to
commit). This did NOT affect the gate itself, which tested a frozen, detached-HEAD copy of `a460f0a6` in
each ephemeral worktree — disclosed in full, commit-by-commit, in
`evidence/61-07-frozen-boundary.txt`'s own "Main-tree HEAD drift" section, per this plan's own explicit
instruction to disclose, not conflate, any Phase 62 commit observed landing mid-gate.

---

**Total deviations:** 1 auto-fixed (a plan-authoring undercount corrected to the real, measured value); 2
disclosed, not auto-fixed (a foreign-commit gate failure; concurrent-session HEAD drift during the gate's
own run window).
**Impact on plan:** None on correctness of this plan's own deliverables — every acceptance criterion this
plan itself states was verified to pass (see below), except the one literal "+6" text in the plan's own
acceptance criteria, which is superseded by the corrected, measured "+7" value for the reasons stated
above.

## Issues Encountered

- The dirty working tree at gate-start time (from the concurrent Phase 62-04 session) required
  `KETTLE_GATE_ALLOW_DIRTY=1`, exactly as this plan's own prompt anticipated and pre-authorized.
- Two stale `.gate-worktrees/*` entries, left over from the crashed prior attempt at this same plan, were
  cleanly handled by `scripts/blanket-gate.sh`'s own idempotent `setup_worktree()` — no manual
  intervention needed before the gate itself ran.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 61 is fully CLOSED: SC1, SC2, and SC3 all PASS from real, measured, committed evidence; INNER-02
  and VALCLASS-06 are Validated in `REQUIREMENTS.md`; A10 is FIXED and recorded as a new, immediately-
  Validated requirement (`VALCLASS-08`).
- Two genuine residuals are named and routed for future work, not silently dropped: a deeper,
  type-reshaping interface-chain sub-shape for A10's own override detection (unmeasured, `STATE.md`
  Pending Todos), and a foreign `kettle-gradle-plugin` CLI-argument-placement bug this gate's own run
  found (unmeasured before, now disclosed with a concrete one-line fix suggestion).
- `List<UserId>`'s own representability remains explicitly VALCLASS-03's/Phase 62's own scope — Phase 62
  (Value-Class Deep-Cut) is already executing concurrently (plans 62-01 through 62-05 have landed as of
  this plan's own close) and is named as NEXT in `STATE.md`/`ROADMAP.md`.

## Self-Check: PASSED

- FOUND: `.planning/phases/61-.../evidence/61-07-blanket-gate.txt`
- FOUND: `.planning/phases/61-.../evidence/61-07-frozen-boundary.txt`
- FOUND: `.planning/phases/61-.../61-GATE-EVIDENCE.md`
- FOUND: `.planning/phases/61-.../61-07-SUMMARY.md`
- FOUND commit: `fc51a8e6`
- FOUND commit: `42c63d7c`
- FOUND commit: `b0d10182`
- `grep -c "^### Verdict:" 61-GATE-EVIDENCE.md` = 3
- `grep -n "milestone_name: Deferred-to-v2 Closure (Phase 61 closed" STATE.md` matches
- `node gsd-tools.cjs frontmatter get STATE.md --field progress` shows `completed_plans: 29` (up from 22,
  a +7 delta — see Decisions Made for why +7, not the plan's own literal +6)

---
*Phase: 61-inner-class-of-generic-outer-value-class-in-generic-position*
*Completed: 2026-09-29*
