---
phase: 202-idiom-04-value-class-ranked-list
plan: 01
subsystem: audit
tags: [value-class, audit, idiom]
requires: []
provides:
  - VALUE-CLASS-AUDIT.md (15-declaration audit, ranked candidate list, pilot choice)
key-files:
  created:
    - .planning/phases/202-idiom-04-value-class-ranked-list/VALUE-CLASS-AUDIT.md
decisions:
  - Pilot stays V4 (MetadataDiagnostic.subject to NonEmptyString), started after the extractor split merges
  - V2 scope shrinks to testkit facts plus AsmClassFacts (about 49 sites); emitter visitor hits are ASM-fixed Bridge overrides
  - V3 (JvmInternalName) measured at 105 declarations; high risk, own plan after the 188 splits
metrics:
  completed: 2026-11-18
  tasks: 2
---

# Phase 202 Plan 01: Value-class audit and ranked list Summary

Audit of all 15 existing value class declarations (all keep) and a ranked candidate list (V4 pilot, V2a, V2b, V3, V7-V9), re-measured on origin/main 0140aee30 with `javap -public` evidence.

## Deviations from Plan

None. The census script was run against a detached worktree because the worktree has no `.planning`; jars were built offline for the `javap` listings.

## Key findings

- inline fun 36 to 12, files 123 to 131, Scala3TreePickler 1774 to 1761 lines, 15 value class declarations unchanged.
- 30 of the V2 emitter hits are private `Bridge` overrides of ASM signatures and cannot change.
- V4 has 19 main call sites, 0 main reads, 47 test reads that compare against String literals.

## Commits

Planning-only; audit and summary committed on the planning branch.

## Self-Check: PASSED
