# Phase 213: Extension Property - Context

**Gathered:** 2026-11-15 (planning only; nothing executed)
**Requirements:** ARROW-09
**Depends on:** Phase 206. Check first whether the diagnostic is an extension property in general or one shape (for example a generic receiver); the first plan measures that.

## Goal

Kotlin extension properties in general (widened by the user 2026-11-17 from the single `errorOrNull` diagnostic) derive as Scala 3 `extension` members (getter `def value`, setter `def value_=` for a `var`, generic receivers such as `Atomic<T>.value` included) and are callable from Scala. `errorOrNull`, arrow-atomic `value` and arrow-fx-stm `value` are the known cases.

## Decisions already made

- Milestone v0.32 Full Arrow Support is measurement first; the census in `~/gsd-dashboard/arrow-failures.json` (2026-11-15, `origin/main` f62c58ee1) is the starting point and the Arrow dashboard tab becomes the ratchet source.
- Existing Phase 151 plans are referenced, never copied; plans 151-65..69, 189-03 and 200-06 are not edited from this milestone.
- Intended negatives need the user's approval entry by entry.
- Test-first; no full local test runs, push and read CI; never merge PRs or post GitHub comments unasked.

## Open

Plans 213-01..05 are written (2026-11-17); plan 01 measures the shapes first and later plans narrow to what it proves.
