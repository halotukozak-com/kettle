# Phase 211: Non-Public Value-Class Constructor - Context

**Gathered:** 2026-11-15 (planning only; nothing executed)
**Requirements:** ARROW-07
**Depends on:** Phase 207 (changes the model, so after the value-class lane). The work is existing plan 151-63 (`private[pkg] def apply` on the companion). Nothing else blocks it.

## Goal

A `@JvmInline value class` with an `internal` constructor (NonEmptyList, NonEmptySet) keeps a factory in Scala.

## Decisions already made

- Milestone v0.32 Full Arrow Support is measurement first; the census in `~/gsd-dashboard/arrow-failures.json` (2026-11-15, `origin/main` f62c58ee1) is the starting point and the Arrow dashboard tab becomes the ratchet source.
- Existing Phase 151 plans are referenced, never copied; plans 151-65..69, 189-03 and 200-06 are not edited from this milestone.
- DECIDED by the user 2026-11-15: a Kotlin `internal` value-class constructor is mapped to `private[pkg]`, where `pkg` is the package of the declaring module. `private[pkg]` is package-scoped while `internal` is module-scoped, so a same-package Scala caller in another module can still construct the value; the approximation is documented in `docs/UNSUPPORTED_CONSTRUCTS.md`. `private` constructors stay refused (plan 151-63 measured `constructor-impl` as private static).
- Intended negatives need the user's approval entry by entry.
- Test-first; no full local test runs, push and read CI; never merge PRs or post GitHub comments unasked.

## Open

Plans are written after the discussion of this phase; sizes depend on the Phase 205-206 measurement.
