---
phase: 15-complex-type-parameter-bounds
plan: 03
subsystem: planning
tags: [closing-plan, descope, bookkeeping]

requires:
  - phase: 15-02
    provides: the ANDtype emission (committed) + the erasure-divergence finding that forced the descope
provides:
  - BOUNDS-01 recorded deferred-to-v2 in REQUIREMENTS.md (emission-half shipped, rung-3 runtime → v2)
  - FEATURE-PARITY.md — new "Multiple upper bounds" Extended Fidelity row + dated 2026-09-03 footer
  - Phase 15 closed
affects: [phase-16, phase-18, v2 planning]

tech-stack:
  added: []
  patterns: []

key-files:
  created: []
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/FEATURE-PARITY.md

key-decisions:
  - "15-03-PLAN.md (written for the BOUNDS-01 tick scenario) was SUPERSEDED by the user's descope decision.
    Closing done as orchestrator bookkeeping: no requirement tick, BOUNDS-01 → v2, regression guard re-run
    on the committed 15-02 emission code."

patterns-established: []

requirements-completed: []

duration: ~20min (orchestrator bookkeeping)
completed: 2026-09-03
---

# Phase 15 Plan 03: Closing (descope path) Summary

**Phase 15 closed. BOUNDS-01 deferred to v2 by user decision — the `ANDtype` intersection-bound *emission*
shipped in 15-02 and stays in the tree; the rung-3 runtime round-trip is blocked by a Kotlin↔Scala JVM
erasure divergence (documented in v2+ requirements). No requirement ID ticked this phase.**

## Context

`15-03-PLAN.md` was written assuming 15-02 would deliver a green rung-3 `MultipleUpperBoundsAcceptanceTest`
and this plan would tick BOUNDS-01. 15-02 instead STOPPED and reported an erasure-divergence finding
(`15-02-SUMMARY.md` § "Why the rung-3 acceptance test was blocked"). The orchestrator put the scope call to
the user, who chose: **descope BOUNDS-01 to v2, keep the emission code.** So this closing is orchestrator
bookkeeping, not an execution of `15-03-PLAN.md` as written.

## What was done

1. **Regression guard** — full fast-leg gate (`./gradlew build --continue -PscalaTestVersion=3.8.4`) re-run
   at HEAD after the descope decision: BUILD SUCCESSFUL, 0 failures, 24 tasks executed. Confirms 15-02's
   committed emission code (`3c0ab0d`, `a88c035`, `7882e48`) is regression-free — golden bytes,
   `TastyQueryReadBackTest`, `MirrorAcceptanceTest`, `IntersectionBoundGroundTruthTest`, the Arrow suite all
   green and byte-unmoved (already verified per-module by 15-02).
2. **`REQUIREMENTS.md`** — BOUNDS-01 checkbox → `[~]` with a dated deferred-to-v2 note (emission-half shipped,
   rung-3 runtime blocked by the erasure divergence, original text preserved). Traceability row →
   `Deferred to v2 (emission shipped)`. VALID-01's showcase list — BOUNDS-01 removed. Two residuals added to
   the `## v2+ Requirements` list (all-interface `new` erasure divergence; Kettle's `JvmErasure` bounded-param
   → `Object` forwarder bug). Coverage block → "24 total (23 tickable — BOUNDS-01 deferred v2)". A mapping
   note added.
3. **`FEATURE-PARITY.md`** — a new "Multiple upper bounds (`where T : A, T : B`)" Extended Fidelity row
   (🚧 Partial — emission shipped, BOUNDS-01 deferred) + a dated 2026-09-03 footer with the full mechanism,
   the Problem A / B / C detail, and what round-trips today vs what's v2.
4. **`STATE.md`** — Current Position → "Phase 15 closed (BOUNDS-01 → v2). Next: Phase 16"; a
   "Phase 15 close (descope)" accumulated-context note; metrics rows.
5. **`ROADMAP.md`** — Phase 15 marked complete (goal partially met: emission shipped, BOUNDS-01 formally
   deferred, not a failure); progress row fixed after the tool garbled it.
6. **`15-VERIFICATION.md`** — status `passed_with_descope`.

## Not done (deliberately)

- No `MultipleUpperBoundsAcceptanceTest` committed — its emission-regression role is already covered by
  `IntersectionBoundShapeAcceptanceTest` (211 lines, committed in `a88c035`); the rung-3 runtime variants it
  drafted are backed up in scratchpad and belong to the v2 BOUNDS-01 follow-up.
- No `JvmErasure` / `RuntimeBackingSpec` changes (Problem B) — that's v2 scope per the user's "descope" choice.

---
*Phase: 15-complex-type-parameter-bounds*
*Completed: 2026-09-03*
