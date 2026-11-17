---
phase: 151
plan: 63
subsystem: value-class
tags: [value-class, internal-constructor, privateWithin]
requires: [151-62]
provides: internal value-class constructors derive as a package-qualified companion apply
requirements: [UNSUP-ZERO-01]
completed: 2026-11-16
---

# Phase 151 Plan 63: internal value-class constructor Summary (written 2026-11-17, reconciliation from PR #101)

Written after the fact from PR #101 (merged 2026-11-16 10:56 UTC, merge commit fff46e536), its commits and its body; not an executor report.

## What shipped

- An `internal` value-class constructor derives as a companion `private[<package>] def apply`, per the user's decision of 2026-11-15 (package, not module, semantics). Commits: `d6726fb76` test pins, `71803f028` feature.
- Model: a `privateWithin` carrier in `Scala3Tree.kt` (+23 lines, test in `Scala3TreeTest.kt`); pickler: `PRIVATEqualified` writer in `Scala3TreePickler.kt` (+5, test in `Scala3TreePicklerTest.kt`); mapper: `CompanionSynthesis.kt`.
- `private` constructors and root-package value classes stay refused with a located diagnostic (PR #101 body).
- Docs: `docs/guide/unsupported-constructs.md` updated.

## Evidence

- Plugin-derive fixtures `unsup151-63-*`: same package, sub-package (each with a `-jar` twin), other package rejected by scalac (plugin and jar), and the control `unsup151-63-control-private-ctor`.
- PR #101 check rollup (Scala 3.9.0 legs) all SUCCESS, as listed in 151-62-SUMMARY.md; Scala 3.3.9 and 3.10.1 not checked here.

## Deviations from the plan

- Docs changed in `docs/guide/unsupported-constructs.md`; the plan named `docs/UNSUPPORTED_CONSTRUCTS.md`.
- Delivered in the same PR as plan 62, stacked on #98.

## Requirement bookkeeping

UNSUP-ZERO-01 is not completed by this plan; only plan 39 may complete it.
