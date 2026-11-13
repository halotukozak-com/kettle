---
phase: 158-repository-settings-parity-with-the-sibling-repositories
plan: 02
requirements-completed: []
requirements-partial: [REPO-SETTINGS-01]
completed: 2026-11-13
---
# Phase 158 Plan 02: Merge settings and master to main Summary

Both points ran only after the user's explicit ack; the record is `158-LIVE-RUN.md`.

- **Merge settings:** merge commit only (squash and rebase off), delete branch on merge on, update branch on, Projects off.
  `allow_auto_merge=true` is accepted by the PATCH but reads back `false` on the private free plan; recorded as blocked.
- **master to main:** gated on CI run 43448289536 (`success`, rewritten master 252ebffb). `POST /branches/master/rename`,
  local branch renamed, upstream and `origin/HEAD` set to `main`. PR #34 (`ci/branch-main`) made `ci.yml` and `docs/CI.md`
  name only `main`.
- **Open:** delete `origin/master` once PR #34 is merged and green.

## Deviations from Plan

- Plan 158-01 (`158-MEASUREMENT.md`, read-only measurement and rollback values) was never produced, so the plan's
  `depends_on: [158-01]` was not satisfied; the live run proceeded on the user's acks.
