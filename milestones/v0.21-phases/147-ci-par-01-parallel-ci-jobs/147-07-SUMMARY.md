---
phase: 147-ci-par-01-parallel-ci-jobs
plan: 07
subsystem: ci
tags: [github-actions, gradle, parallel-ci]
requires: [147-03]
provides: ["test-default split into test-plugin + test-rest", "parity script and CI evidence"]
affects: [.github/workflows/ci.yml, docs/CI.md]
key-files:
  modified:
    - .github/workflows/ci.yml
    - docs/CI.md
    - .planning/phases/147-ci-par-01-parallel-ci-jobs/147-07-parity.sh
  created:
    - .planning/phases/147-ci-par-01-parallel-ci-jobs/147-07-EVIDENCE.md
decisions:
  - "Split is functionally correct (parity, artifacts, cache discipline) but the 540 s / 600 s timing gate is NOT MET on the evaluated cold run: VERDICT FAIL (split correct but did not pay off on the gate as written); keep-or-revert is the user's decision"
metrics:
  completed: 2026-11-10
---

# Phase 147 Plan 07: test-default split into test-plugin and test-rest Summary

The single test-default job is now two jobs (test-plugin runs `:kettle-compiler-plugin:test`, test-rest runs `build` minus that task). CI run 42860121301 shows parity and cache discipline hold, but the timing gate fails on a cold run: max job 994 s and run wall 1030 s against 540 s / 600 s.

## Commits

- 80448dd9 ci(147-07): split test-default into test-plugin and test-rest (Task 1)
- f96f34e5 docs(147-07): CI.md for the split jobs and artifact parity script (Task 2)
- Task 3: evidence, summary and the parity.sh fix (see git log)

## Result (details in 147-07-EVIDENCE.md)

- VERDICT: FAIL, on criterion (c) alone.
- (a) parity: 7438 cases old and new, none disappeared, 18 module:task dirs identical. MET.
- (b) all 13 jobs green incl. collect-reports; no test-default job; all expected artifacts present. MET.
- (d) cache: build, test-plugin, test-rest save (distinct keys, no duplicate-key or reservation warnings); lint, showcase, test-kt19..24 read-only. MET.
- (c) timing: test-plugin 334 s, test-rest 994 s, run wall 1030 s. NOT MET. The run was cold for tests (4c95b765 changed kettle-util, invalidating the test build cache), the 627/657 s baseline was warm; cold-vs-cold is 2053 s to 1030 s (-50 percent).
- Next split candidate (measured): `:kettle-gradle-plugin:test` (about 808 s window, the pole of test-rest), then `:kettle-testkit:test` (about 402 s, not on the critical path). Moving gradle-plugin to its own job would bring the critical path from 994 s to about 850 s; reaching 540 s needs splitting the gradle-plugin tests internally.

## Deviations from Plan

**1. [Rule 1 - Bug] 147-07-parity.sh found zero cases**
- Issue: `find -mindepth 4 -maxdepth 4` never matched `<module>/build/reports/tests/<task>` (depth 5), so the script compared nothing and printed PARITY: OK vacuously.
- Fix: depth 5; rerun compares 7438 cases each.
- Files: 147-07-parity.sh

**2. [Rule 3 - Blocking] `gh run download -n test-reports-scala-3.9.0` fails**
- The merged artifact zip contains a duplicated entry (same in old and new run); fetched via `gh api .../zip` and `unzip -o` instead. No repo change.

## Known Stubs

None.

## Self-Check: PASSED
