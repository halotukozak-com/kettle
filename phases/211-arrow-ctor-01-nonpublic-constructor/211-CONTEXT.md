# Phase 211: Non-Public Value-Class Constructor - Context

**Gathered:** 2026-11-15 (planning only; nothing executed)
**Requirements:** ARROW-07
**Depends on:** Phase 207 (changes the model, so after the value-class lane). The work is existing plan 151-63 (`private[pkg] def apply` on the companion). PENDING USER DECISION: `private[pkg]` is package-scoped, Kotlin `internal` is module-scoped, so the lifted factory is visible to the whole package in every module; the plan's recommendation is to accept and document it. The phase must not start until the user decides.

## Goal

A `@JvmInline value class` with an `internal` constructor (NonEmptyList, NonEmptySet) keeps a factory in Scala.

## Decisions already made

- Milestone v0.32 Full Arrow Support is measurement first; the census in `~/gsd-dashboard/arrow-failures.json` (2026-11-15, `origin/main` f62c58ee1) is the starting point and the Arrow dashboard tab becomes the ratchet source.
- Existing Phase 151 plans are referenced, never copied; plans 151-65..69, 189-03 and 200-06 are not edited from this milestone.
- Intended negatives need the user's approval entry by entry.
- Test-first; no full local test runs, push and read CI; never merge PRs or post GitHub comments unasked.

## Open

Plans are written after the discussion of this phase; sizes depend on the Phase 205-206 measurement.
