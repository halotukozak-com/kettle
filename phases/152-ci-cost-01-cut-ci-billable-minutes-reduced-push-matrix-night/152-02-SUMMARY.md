---
phase: 152
plan: 02
subsystem: ci
tags: [ci, baseline, paths-filter]
requirements: [CI-COST-01]
key-files:
  created:
    - .planning/phases/152-ci-cost-01-cut-ci-billable-minutes-reduced-push-matrix-night/152-BASELINE.md
    - .planning/phases/152-ci-cost-01-cut-ci-billable-minutes-reduced-push-matrix-night/152-PATHS-AUDIT.md
    - .planning/phases/152-ci-cost-01-cut-ci-billable-minutes-reduced-push-matrix-night/152-PUSH-PATHS-READ.txt
---

# Phase 152 Plan 02: Baseline and push-paths audit Summary

Baseline over the latest 5 green push runs on main (38 jobs each): median wall-clock 36m28s, median active wall 30.7 min,
median job minutes 36.7; plus a delta-only push filter audit in which only `renovate.json` and `.gitignore` are provably unread.

## Numbers (details in 152-BASELINE.md)

- Runs: 44627184552, 44624177340, 44618500639, 44614143115, 44578812214.
- Wall-clock createdAt to updatedAt: 40m20s, 36m28s, 49m26s, 34m18s, 36m06s; median 36m28s. Includes up to 18 min of
  concurrency-group waiting for the previous main run; active wall (first job start to last end) median 30.7 min (21.3 to 40.8).
- Queue: median of per-run mean job queue 10m09s, median of per-run max 25.9 min (the long pool is the bottleneck).
- Job minutes (secondary): 34.4 / 35.5 / 75.2 / 36.7 / 59.7; high values come from slow `plugin on Kotlin` jobs, not more work.
- Critical path: resolve, build/lint/detekt, test jobs queued on the long pool, 18 `plugin on Kotlin` jobs, collect-reports. Queue-bound.

## Deviations from Plan

1. **[Scope] 43416897582 and the post-PR-50 table replaced** by 5 recent green runs, per the caller's instruction (main
   grew to 38 jobs and already has runner routing; no pre/post split exists).
2. **[Scope] READ list is not in `.github/scripts/`** (the caller's instruction was planning-only, no code PR). It is
   `152-PUSH-PATHS-READ.txt` in the phase directory; plan 04 must copy it to `.github/scripts/push_paths_read.txt`.
3. Audit candidates differ from the plan text: `arrow-showcase` no longer exists; `LICENSE`/`NOTICE` turned out READ (jar
   packaging), contradicting the selector's NOTHING rows; recorded as findings, not fixed.

## Auth gates

None.

## Self-Check: PASSED
