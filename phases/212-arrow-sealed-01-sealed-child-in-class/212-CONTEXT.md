# Phase 212: Sealed Child Declared Inside Another Class - Context

**Gathered:** 2026-11-15 (planning only; nothing executed)
**Requirements:** ARROW-08
**Depends on:** Phase 206; the closest existing plans are 151-22 and 151-45 (non-public and non-top-level sealed children); whether they cover a child nested in an unrelated class is checked at discussion, otherwise a new plan.

## Goal

`arrow.core.raise.Value` (children `RaiseAccumulate.Error` and `RaiseAccumulate.Ok`) is emitted as a real sealed type, so Scala 3 exhaustiveness applies.

## Decisions already made

- Milestone v0.32 Full Arrow Support is measurement first; the census in `~/gsd-dashboard/arrow-failures.json` (2026-11-15, `origin/main` f62c58ee1) is the starting point and the Arrow dashboard tab becomes the ratchet source.
- Existing Phase 151 plans are referenced, never copied; plans 151-65..69, 189-03 and 200-06 are not edited from this milestone.
- Intended negatives need the user's approval entry by entry.
- Test-first; no full local test runs, push and read CI; never merge PRs or post GitHub comments unasked.

## Open

Plans are written after the discussion of this phase; sizes depend on the Phase 205-206 measurement.
