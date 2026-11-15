# Phase 210: Kotlin Annotation Classes - Context

**Gathered:** 2026-11-15 (planning only; nothing executed)
**Requirements:** ARROW-06
**Depends on:** Phase 206. A design step (plan 01) comes first: the representation of a Kotlin annotation class in Scala 3 (a class extending `scala.annotation.Annotation` or a StaticAnnotation, retention and target mapping, repeatable and parameterised annotations) is a decision, taken from the measured usage.

## Goal

Kotlin annotation classes (9 skipped by the front end today: `DelicateRaiseApi`, `ExperimentalRaiseAccumulateApi`, `RaiseDSL`, ...) are derived and usable from Scala. No plan exists yet.

## Decisions already made

- Milestone v0.32 Full Arrow Support is measurement first; the census in `~/gsd-dashboard/arrow-failures.json` (2026-11-15, `origin/main` f62c58ee1) is the starting point and the Arrow dashboard tab becomes the ratchet source.
- Existing Phase 151 plans are referenced, never copied; plans 151-65..69, 189-03 and 200-06 are not edited from this milestone.
- Intended negatives need the user's approval entry by entry.
- Test-first; no full local test runs, push and read CI; never merge PRs or post GitHub comments unasked.

## Open

Plans are written after the discussion of this phase; sizes depend on the Phase 205-206 measurement.
