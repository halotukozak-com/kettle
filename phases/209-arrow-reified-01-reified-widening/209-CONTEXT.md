# Phase 209: Reified Type Parameters - Context

**Gathered:** 2026-11-15 (planning only; nothing executed)
**Requirements:** ARROW-05
**Depends on:** Phase 206; the work is plans 151-65..69 and `151-RESEARCH-reified-widening.md` (read only, not edited here); PR #79 fixes the 4 throwing ClassTag variants.

## Goal

Inline functions with a reified type parameter either work or are intentionally refused, and no ClassTag variant throws at runtime.

## Decisions already made

- Milestone v0.32 Full Arrow Support is measurement first; the census in `~/gsd-dashboard/arrow-failures.json` (2026-11-15, `origin/main` f62c58ee1) is the starting point and the Arrow dashboard tab becomes the ratchet source.
- Existing Phase 151 plans are referenced, never copied; plans 151-65..69, 189-03 and 200-06 are not edited from this milestone.
- Intended negatives need the user's approval entry by entry.
- Test-first; no full local test runs, push and read CI; never merge PRs or post GitHub comments unasked.

## Open

Plans are written after the discussion of this phase; sizes depend on the Phase 205-206 measurement.
