---
phase: 147-ci-par-01-parallel-ci-jobs
plan: 03
subsystem: ci
tags: [github-actions, ci, timings, docs]
requires: [147-01, 147-02]
provides: [147-03-TIMINGS.md, docs/CI.md]
key-files:
  created: [docs/CI.md, .planning/phases/147-ci-par-01-parallel-ci-jobs/147-03-TIMINGS.md]
requirements: [CI-PAR-01]
status: complete except the fork-lever trial (needs a push) and user-answer items
---

# Phase 147 Plan 03: measure from CI and document the layout Summary

Measured the split layout from GitHub run 42853684303 against the pre-split runs, recorded the critical path (test-default, plugin `test` task), documented the layout and the report-artifact contract in `docs/CI.md`, and left the `maxParallelForks` lever not attempted because the trial needs a push.

## Results
- Wall: 657 s split vs 2053 s cold single job (34 min); a build-cache-warm single job took 528 s, so the 3x speedup applies to cold or test-source-changing pushes, not to every push (TIMINGS caveat).
- Critical path: test-default 627 s (plugin `test` task about 8.5 min, testkit beside it about 6.8 min); next slowest job is test-kt22 at 331 s.
- No queueing (3 s from creation to first job start).
- Cost: about +31 percent wall minutes (+46 percent billable whole minutes) versus the cold single job.
- Cache: every job restored; read-only jobs restore from restore-key hits; only build and test-default saved.
- Fork lever: not attempted (no push allowed); build script and ci.yml untouched.

## Deviations
- Task 1's precondition (both verdicts PASS) was met by writing the missing 147-01 and 147-02 evidence in this session before this plan.
- Task 2: fork trial skipped for the reason above; docs written per plan.

## Criteria 1-4
The evidence supports: jobs run concurrently (1), canonical artifact with case-list parity (2), showcase out of test-default (3), timings recorded (4). The orchestrator decides whether CI-PAR-01 is ticked; REQUIREMENTS.md was not edited by this plan.

## Open (needs the user)
- GitHub Actions minutes quota versus the roughly +31 percent (cold) to 5x (warm) runner-minute cost.
- Whether to use a larger-runner label for test-default (4 vCPU runner shared by plugin `test` and testkit `test`).
- Branch protection: the required check names changed (`build (Scala 3 ...)` is now compile-only; `test-default`, `lint`, `showcase`, `test-kt*` are new).
- Go-ahead for the `-PkettleTestForks=2` trial and/or the test-default split (plugin `test` vs the rest).
- No ktlint exists in the Gradle build; wiring one is a separate decision.
