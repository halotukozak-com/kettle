---
phase: 160-ci-select-01-selective-test-execution-with-a-safety-net
plan: 02
subsystem: ci, docs
tags: [ci.yml, schedule, workflow_dispatch]
requirements: [CI-SELECT-01]
status: merged via PR #39; main CI run not yet confirmed green
completed: 2026-11-14
---

# Phase 160 Plan 02: wire the selector into ci.yml Summary

`ci.yml` consumes the selector on pull requests only; helper tests run in CI; nightly and manual triggers run everything.

## What landed

- Job-level `if` gates, a step running the helper unit tests, `schedule` and `workflow_dispatch` triggers, `docs/CI.md`.
- Unverified until CI ran: select-step plumbing, `fetch-depth: 0` diff on the merge ref, skipped-dependency behaviour, the schedule trigger. The PR touched `.github/**`, so it ran everything. Plan 160-03 proves narrowing with PRs of different scope.
