# Phase 205: Module Census - Context

**Gathered:** 2026-11-15 (planning only; nothing executed)
**Requirements:** ARROW-01
**Depends on:** None to start; Phase 151 plans already executed are the baseline (measure on `origin/main` at the time, record the SHA).

## Goal

Every `io.arrow-kt` module published at the pinned Arrow release is listed from Maven metadata and measured by the consumer lane, so the starting point is a complete count instead of two modules.

## Decisions already made

- Milestone v0.32 Full Arrow Support is measurement first; the census in `~/gsd-dashboard/arrow-failures.json` (2026-11-15, `origin/main` f62c58ee1) is the starting point and the Arrow dashboard tab becomes the ratchet source.
- Existing Phase 151 plans are referenced, never copied; plans 151-65..69, 189-03 and 200-06 are not edited from this milestone.
- Intended negatives need the user's approval entry by entry.
- Test-first; no full local test runs, push and read CI; never merge PRs or post GitHub comments unasked.

## Open

Plans are written after the discussion of this phase; sizes depend on the Phase 205-206 measurement.
