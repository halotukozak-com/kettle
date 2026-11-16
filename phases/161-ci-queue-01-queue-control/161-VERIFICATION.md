---
phase: 161-ci-queue-01-queue-control
verified: 2026-11-16
status: partial
score: 3/3 documented criteria met, 0/1 improvement goal met
---

# Phase 161 Verification (CI-QUEUE-01)

**Goal:** Short jobs never wait behind 13-minute suites (labels, max-parallel, concurrency, scheduler decision).
**Checked against:** origin/main 27f487d3d, PR #50 (merge 2a3f308d8, 2026-11-14T09:45:58Z), live `gh api` on 2026-11-16.
**Decision context:** user decided 2026-11-16 to keep the ci-fast/ci-long split (dashboard decision runner-split-keep-or-drop).

## Success criteria

| # | Criterion | Status | Evidence |
|---|-----------|--------|----------|
| 1 | Runner labels documented and applied (user action recorded) | VERIFIED | `gh api .../actions/runners`: ubuntu-1, ubuntu-2 `ci-long`; ubuntu-3 `ci-fast,ci-long`; ubuntu-4 `ci-fast`; all online. Matches 161-RESULT.md "Applied". Layout differs from plan (4 runners, not 3), documented. |
| 2 | Queue-wait median and p90 before and after in 161-RESULT.md | VERIFIED (recorded), but no improvement | Tables present: before pooled 136 s / 675 s, short 2 s / 135 s; after steady pooled 839 s / 3915 s, short 184 s / 685 s. Method, 99 run ids and caveats listed. |
| 3 | Docs describe the labels | VERIFIED (path moved) | The roadmap says `docs/CI.md`; the file is now `docs/contributing/ci.md` on origin/main. Lines 39-58 cover labels, variables, rollback, max-parallel, concurrency, scheduler decision. |

## Supporting items

| Item | Status | Evidence |
|------|--------|----------|
| Variables set | VERIFIED | `gh api .../actions/variables`: `CI_FAST_RUNNER=ci-fast`, `CI_LONG_RUNNER=ci-long` (set 2026-11-14T09:46Z per RESULT). |
| Workflow routing | VERIFIED | ci.yml on origin/main: `matrix`, `lint`, `build`, `collect-reports` use `vars.CI_FAST_RUNNER \|\| 'self-hosted'`; `test-kt`, `test-plugin`, `test-rest`, `test-gradle-plugin`, `showcase` use `vars.CI_LONG_RUNNER \|\| 'self-hosted'`. |
| max-parallel policy | VERIFIED | `max-parallel: 2` on the five long matrices (ci.yml lines 269, 327, 372, 422, 474). |
| Concurrency policy | VERIFIED | `concurrency: group: workflow-ref, cancel-in-progress: ref != main` (ci.yml 31-33); documented. |
| Scheduler decision recorded | VERIFIED | docs/contributing/ci.md "Scheduler decision": not worth it now (one machine is the limit); revisit condition stated. |
| Rollback documented | VERIFIED | `gh variable delete` commands in RESULT and docs. |

## Requirement

| Req | Status | Note |
|-----|--------|------|
| CI-QUEUE-01 | PARTIAL | Mechanism delivered and measured. Goal sentence "short jobs never wait behind long suites" is NOT demonstrated: short-job median went 2 s -> ~180 s, p90 135 s -> ~700 s. |

## Gaps (honest)

1. **Improvement not achieved or attributable.** The goal asked for shorter short-job waits; the measurement shows the opposite. The data cannot blame the split: After load is ~10x Before (99 runs, 2-day burst of ~20 PRs, 13-run overnight outage, heavier workflow). There is no controlled comparison (variables deleted vs set in a quiet period), and no Before run wall-clock. Short jobs on a short-only runner (ubuntu-4) still waited ~3 min median, so runner availability is not the cause.
2. **Before data is weak.** 10 runs; run ids and per-group sample sizes not recorded; reconstructed from the PR #50 description.
3. **Scheduler revisit condition is met** (short p90 > 2 min); the user chose to keep the split, but no follow-up (second machine or controlled A/B) is scheduled.
4. **Bookkeeping:** roadmap criterion 3 names `docs/CI.md` (stale path). 161-02-SUMMARY says the CI-QUEUE-01 box and the ROADMAP phase were left unticked, though the roadmap lists both plans `[x]`; confirm REQUIREMENTS.md state is deliberate. The 161-02 Task 2 docs sentence and commits were not done in that run, but the docs on main already cover the labels via PR #50.

## Verdict

Status **partial**: every documented criterion (labels applied, variables set, routing, max-parallel, concurrency, docs, scheduler decision, before/after recorded) is met on main and live; the underlying goal (shorter short-job queue wait) was measured as not improved, with no attribution possible.
