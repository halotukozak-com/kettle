# Phase 213: Extension Property - Context

**Gathered:** 2026-11-15 (planning only; nothing executed)
**Requirements:** ARROW-09
**Depends on:** Phase 206. Check first whether the diagnostic is an extension property in general or one shape (for example a generic receiver); the first plan measures that.

## Goal

The extension property `errorOrNull` (1 front-end diagnostic) derives and is callable from Scala. No plan exists yet.

## Decisions already made

- Milestone v0.32 Full Arrow Support is measurement first; the census in `~/gsd-dashboard/arrow-failures.json` (2026-11-15, `origin/main` f62c58ee1) is the starting point and the Arrow dashboard tab becomes the ratchet source.
- Existing Phase 151 plans are referenced, never copied; plans 151-65..69, 189-03 and 200-06 are not edited from this milestone.
- Intended negatives need the user's approval entry by entry.
- Test-first; no full local test runs, push and read CI; never merge PRs or post GitHub comments unasked.

## Open

Plans are written after the discussion of this phase; sizes depend on the Phase 205-206 measurement.
