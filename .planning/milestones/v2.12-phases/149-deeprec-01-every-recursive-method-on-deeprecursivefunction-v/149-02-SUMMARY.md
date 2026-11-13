---
phase: 149-deeprec-01-every-recursive-method-on-deeprecursivefunction-v
plan: 02
subsystem: testing
tags: [baseline, junit, tsv]
requires: []
provides:
  - 149-junit-tsv.py (dump/diff of JUnit XML as per-testcase TSV)
  - 149-BEFORE/*.tsv per-testcase baseline for 8 modules
key-files:
  created:
    - .planning/phases/149-deeprec-01-every-recursive-method-on-deeprecursivefunction-v/149-junit-tsv.py
    - .planning/phases/149-deeprec-01-every-recursive-method-on-deeprecursivefunction-v/149-BEFORE/
metrics:
  completed: 2026-11-10
---

# Phase 149 Plan 02: Per-testcase baseline Summary

Per-testcase BEFORE baseline (class, method, status) for 8 modules, captured from committed master with a reusable dump/diff script.

## BASE

`c40d4d3f51ba216bef2df4bc8d0773726614ad56` (detached worktree from committed HEAD; the main tree's foreign uncommitted diffs are absent from this base). Default Scala leg (kettleScalaLatestVersion=3.9.0), no matrix override.

## Per-module totals (`./gradlew --no-daemon :MODULE:test --rerun`)

| Module | tests | failures | errors | skipped | BUILD |
|---|---|---|---|---|---|
| kettle-util | 19 | 0 | 0 | 0 | SUCCESSFUL |
| kettle-model | 178 | 0 | 0 | 0 | SUCCESSFUL |
| kettle-mapper | 439 | 0 | 0 | 0 | SUCCESSFUL |
| kettle-metadata-frontend | 152 | 0 | 0 | 0 | SUCCESSFUL |
| kettle-tasty-emitter | 748 | 0 | 0 | 0 | SUCCESSFUL |
| kettle-consumer | 45 | 0 | 0 | 0 | SUCCESSFUL |
| kettle-testkit | 408 | 0 | 0 | 1 | SUCCESSFUL |
| kettle-compiler-plugin | 746 | 0 | 0 | 0 | SUCCESSFUL |

Wall time about 6 minutes (testkit 2m31s, compiler-plugin 2m25s).

## Deviations

Earlier runs at 97b56927 and 456a6a82 were not green (data-stripping regression, fixed by 8810577e and 469409ef); the baseline was retaken on c40d4d3f after the fixes. No source changes in this plan.

## Self-Check: PASSED
