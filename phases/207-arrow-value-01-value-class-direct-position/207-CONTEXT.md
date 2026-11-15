# Phase 207: Value Class in Direct Position - Context

**Gathered:** 2026-11-15 (planning only; nothing executed)
**Requirements:** ARROW-03
**Depends on:** Phase 206 for the proof harness; the work itself is the existing plans 151-62 (direct positions) and 151-64 (lane closure, retires VALUE_CLASS_MEMBER_BRIDGE). They are referenced, not duplicated, and run in Phase 151's own order (60-63 before 64).

## Goal

A generic `@JvmInline value class` (NonEmptyList, NonEmptySet) is usable as a parameter, return, receiver and property type, which clears the largest cluster (104 consumer refusals, 92 in the source lane).

## Decisions already made

- Milestone v0.32 Full Arrow Support is measurement first; the census in `~/gsd-dashboard/arrow-failures.json` (2026-11-15, `origin/main` f62c58ee1) is the starting point and the Arrow dashboard tab becomes the ratchet source.
- Existing Phase 151 plans are referenced, never copied; plans 151-65..69, 189-03 and 200-06 are not edited from this milestone.
- Intended negatives need the user's approval entry by entry.
- Test-first; no full local test runs, push and read CI; never merge PRs or post GitHub comments unasked.

## Open

Plans are written after the discussion of this phase; sizes depend on the Phase 205-206 measurement.
