# Phase 208: Default-Argument JVM-Signature Collision - Context

**Gathered:** 2026-11-15 (planning only; nothing executed)
**Requirements:** ARROW-04
**Depends on:** Phase 206; the work is the existing plan 151-34 (`$default` mask method behind real Scala default parameters), referenced.

## Goal

Functions whose default-argument overload collides with another JVM signature (13 in arrow-fx-coroutines) derive and run.

## Decisions already made

- Milestone v0.32 Full Arrow Support is measurement first; the census in `~/gsd-dashboard/arrow-failures.json` (2026-11-15, `origin/main` f62c58ee1) is the starting point and the Arrow dashboard tab becomes the ratchet source.
- Existing Phase 151 plans are referenced, never copied; plans 151-65..69, 189-03 and 200-06 are not edited from this milestone.
- Intended negatives need the user's approval entry by entry.
- Test-first; no full local test runs, push and read CI; never merge PRs or post GitHub comments unasked.

## Open

Plans are written after the discussion of this phase; sizes depend on the Phase 205-206 measurement.
