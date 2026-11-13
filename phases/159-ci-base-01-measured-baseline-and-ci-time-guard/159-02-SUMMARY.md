---
phase: 159-ci-base-01-measured-baseline-and-ci-time-guard
plan: 02
subsystem: ci
tags: [ci, baseline, docs]
requires: [159-01]
provides:
  - "159-BASELINE.md plus both dumps (reproducible offline)"
  - "docs/CI.md Measured timings table; matrix job runs helper unit tests"
key-files:
  created:
    - .planning/phases/159-ci-base-01-measured-baseline-and-ci-time-guard/159-BASELINE.md
    - .planning/phases/159-ci-base-01-measured-baseline-and-ci-time-guard/159-baseline-dump.json
    - .planning/phases/159-ci-base-01-measured-baseline-and-ci-time-guard/159-before-dump.json
  modified:
    - docs/CI.md
    - .github/workflows/ci.yml
metrics:
  completed: 2026-11-13
requirements-completed: []
---

# Phase 159 Plan 02: Baseline and docs Summary

Baseline recorded with the new script: after PR #36 only 2 main runs (N=2) and 0 PR runs exist; before sample recomputed from the 7 audit run ids. Main median wall 20.9 -> 22.8 min, p90 22.3 -> 29.5 min, median runner-minutes 49.3 -> 29.5, PR median wall before 30.2 min, after unavailable.

## Commits

- b96cd809b (branch `ci/159-baseline`, pushed, no PR): ci step "Python helper tests" in `matrix`, docs/CI.md Measured timings table.
- Planning files (159-BASELINE.md, both dumps, both SUMMARYs, ROADMAP tick) are written to disk but NOT committed: the sandbox refused `git -C .planning ...` from the isolated worktree. They need `git -C .planning commit -- <paths>` and push by the caller.

## Evidence

- Recomputing from `159-baseline-dump.json` with `--input` reproduces the tables in 159-BASELINE.md exactly (diff clean); same for the before dump with `--branch master`.
- Dumps contain no `token`, `secret` or `authorization` strings (grep count 0).

## Deviations from Plan

1. [Rule 1] The before push runs are on branch `master` (renamed to `main` later that day). With the default branch they were dropped as other_branch and no jobs were fetched. Re-fetched with `--branch master`; documented in 159-BASELINE.md and docs/CI.md.
2. Push wall median before is 20.9, research A says 21.4; runner-minutes median matches (49.3). Cause (treatment of attempt 2 of 43420717375) not verified.
3. Post-#36 sample is tiny (2 main runs, 0 PR) so the after-PR cell is "unavailable" and p90 is near-max.
4. Planning commit and push not done (see above).

## Unverified

- The new `matrix` step has not run in CI (no PR opened, per instructions).
- CI-BASE-01 is NOT ticked in REQUIREMENTS.md: baseline/dumps uncommitted, CI step unrun, and the after numbers rest on N=2.

## Self-Check: PASSED (files present, branch commit b96cd809b present)
