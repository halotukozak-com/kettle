---
phase: 216-perf-census-01-census-of-superlinear-sites
plan: 01
subsystem: perf-census
tags: [census, static-analysis, planning-tool]
requires: []
provides:
  - static census of eight areas (CENSUS.md, unmeasured)
  - .planning/tools/perf_census.py candidate finder with tests
affects: [217, 218]
key-files:
  created:
    - .planning/tools/perf_census.py
    - .planning/tools/test_perf_census.py
    - .planning/phases/216-perf-census-01-census-of-superlinear-sites/CENSUS.md
metrics:
  completed: 2026-11-18
---

# Phase 216 Plan 01: Static census Summary

Static census of origin/main (`04b01d17c`) with a test-first candidate finder: 62 candidate rows over eight areas, 12 marked superlinear-suspect, each with a measurement method for the next plan.

## What was done

- Task 1: `perf_census.py` (reuses `strip` and `kotlin_files` from `kotlin_census.py`) written test-first; 13 tests in `test_perf_census.py` run red (import error) then green.
- Task 2: ran the tool on a tree at origin/main (the worktree itself was identical to origin/main, so no extra scratch worktree was needed), triaged the 291 raw nominations by reading the sites, wrote CENSUS.md.

## Findings worth noting

- Recursion counts: 80 textual mentions of `DeepRecursiveFunction` (49 real uses) and 77 textual `callRecursive` (65 real call sites) over 14 files; the roadmap's "190 over 13" is not reproduced.
- Strongest static suspect: `ClasspathIndex.readBytes` reopens a `ZipFile` (central directory read) for every class read and never closes it.
- No parallelism exists in production code (no coroutines, executors or threads); per-unit emission is a sequential loop.
- `RuntimeBackingSpec.allFor` is computed twice per unit (assembler guard and `writeTo`).

## Deviations from Plan

- [Rule 3 - Blocking] The kettle repo's `.planning` is in the shared checkout outside this agent's worktree, and writes there were refused by the sandbox. Files were written under the worktree's own `.planning` (gitignored in the repo), and copied to the scratchpad. They must be copied into the shared `.planning` by the caller. No repository file changed, no PR opened (nothing in the plan lives in the repo).
- The tool's `parallelism` area is a weak heuristic (mutable collections), 32 raw rows were triaged to 4 rows.
- No scratch worktree of origin/main was created: the agent worktree was at origin/main already.

## Known stubs

None.

## Self-Check: PASSED (files exist, 13 tests green, eight area sections present)
