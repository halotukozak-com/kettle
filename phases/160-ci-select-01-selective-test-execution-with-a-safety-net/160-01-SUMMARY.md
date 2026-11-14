---
phase: 160-ci-select-01-selective-test-execution-with-a-safety-net
plan: 01
subsystem: ci
tags: [select_tests.py, tests-first]
requirements: [CI-SELECT-01]
status: merged via PR #39; main CI run not yet confirmed green
completed: 2026-11-14
---

# Phase 160 Plan 01: changed-path test selector Summary

`.github/scripts/select_tests.py` maps changed paths to the jobs they can affect; any doubt selects everything.

## What landed

- Hand-written rule table, first match wins, unioned across paths. Only `pull_request` narrows; push, schedule, dispatch, unknown event, unmapped path and `.github/**` select all.
- Unit tests written first (failing commit precedes the script) including a drift check against the module dependency edges.
