---
phase: 159-ci-base-01-measured-baseline-and-ci-time-guard
plan: 01
subsystem: ci
tags: [ci, python, timing, tdd]
requires: []
provides:
  - ".github/scripts/ci_timing.py: fetch (gh), parse, aggregate, render of run and job timings"
key-files:
  created:
    - .github/scripts/ci_timing.py
    - .github/scripts/test_ci_timing.py
    - .github/scripts/fixtures/ci_timing_runs.json
    - .github/scripts/fixtures/ci_timing_jobs.json
metrics:
  completed: 2026-11-13
requirements-completed: []
---

# Phase 159 Plan 01: CI timing script Summary

Unit-tested `ci_timing.py` that computes median and p90 of run wall-clock, runner-minutes per run, job queue wait and per-job duration from `gh` JSON, split by event (push to main, pull_request), with runner type per job, an injectable gh runner, and offline `--dump`/`--input`.

## Commits (branch `ci/159-baseline`, pushed, no PR)

- 14b4fc293 test: failing tests for the CI timing script (RED: 40 errors, test_scala_legs still green)
- 7288dd1e1 feat: CI timing script for per-job and per-run wall-clock, queue wait and runner-minutes (GREEN: 79 tests OK, 39 existing + 40 new)

## Verification

`python3 -I -m unittest discover -s .github/scripts -p 'test_*.py'`: 79 tests, OK. Read-only smoke run `ci_timing.py --limit 5` against the real repo printed tables. Fixture expected values are hand-computed literals in the test file.

## Deviations from Plan

- Default repo is not read via `gh repo view`; `gh api` fills `{owner}/{repo}` itself, and `--repo` overrides. Simpler, same effect.
- A malformed dump (valid JSON without `runs`/`jobs`) returns exit code 2; added after a smoke run showed a traceback (no dedicated test).
- Run 100 in the fixtures exists only to exercise `--since`.

## Known Stubs

None.

## Self-Check: PASSED

Files and both commits exist on `ci/159-baseline`.
