---
phase: 59-bounds-intersection-type-erasure-fix
plan: 05
subsystem: compiler-internals
tags: [tasty, erasure, dotc, kotlinc, jvm]

requires:
  - phase: 59-bounds-intersection-type-erasure-fix
    provides: "plans 59-01..59-04's fix + real-JVM/javap evidence"
provides:
  - "Phase 59 closing verdict: SC1 PASS, SC2 PARTIAL, SC3 PASS, SC4 PASS"
  - "BOUNDS-01 ticked Validated in REQUIREMENTS.md, with its structurally-open residual named"
  - "BOUNDS-02 left Pending, method-level half status noted, class-level half routed to Phase 60"
affects: [phase-60, phase-61]

tech-stack:
  added: []
  patterns: ["measured, not forced verdict vocabulary (PASS/FAIL/PARTIAL) for closing gates"]

key-files:
  created:
    - .planning/phases/59-bounds-intersection-type-erasure-fix/59-GATE-EVIDENCE.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md
    - .planning/phases/59-bounds-intersection-type-erasure-fix/59-VALIDATION.md

key-decisions:
  - "BOUNDS-01 ticked Validated even though one sub-case (Scala-direct all-interface call/construction with non-lexicographic declaration order) remains structurally open — dotc's erasedGlb is commutative and cannot be influenced by reordering Kettle's emitted intersection type, so this is a genuine, permanent divergence, not a gap Kettle can close; disclosed in full under '## Structurally open', not hidden."
  - "SC2 verdict is PARTIAL, not PASS: kotlin-stdlib's own sorted/maxOf/minOf top-level symbols are not directly reachable from Scala (inherited Java statics on a multi-file part-class aren't visible cross-language, and the part class itself is package-private) — proven via real stdlib bytecode, both legs. The table-stakes half (calling through Kettle-derived F-bounded wrappers) is fully proven."
  - "BOUNDS-02 stays Pending: only its method-level half is closed by this phase; the class-level E046 pickler fix is Phase 60's own scope."

requirements-completed: [BOUNDS-01]

duration: ~4h (across two session continuations, one agent stall recovered by hand-writing this summary)
completed: 2026-09-28
---

# Phase 59: Bounds & Intersection-Type Erasure Fix — Closing Summary

**Both-legs blanket gate green (134/134 tasks), all four ROADMAP success criteria judged from real JVM/javap evidence: SC1/SC3/SC4 PASS, SC2 PARTIAL — BOUNDS-01 ticked Validated with its one structurally-open residual named plainly, BOUNDS-02 left Pending for Phase 60's class-level half.**

## Performance

- **Tasks:** 2 (both-legs gate + GATE-EVIDENCE.md; hand-edited bookkeeping)
- **Completed:** 2026-09-28

## Accomplishments

- Ran `./scripts/blanket-gate.sh` (`KETTLE_GATE_ALLOW_DIRTY=1`, two pre-existing unrelated working-tree edits from a concurrently-executing phase disclosed, not gated): both legs (3.9.0 default, 3.3.8 LTS) `BUILD SUCCESSFUL`, 134/134 actionable tasks, zero failures, zero re-runs needed.
- Judged all four Phase 59 success criteria strictly from committed real-execution evidence (never a paraphrase):
  - **SC1 PASS** — Phase 15's proven-safe pattern (Kotlin-built intersection value dispatched via Scala) plus two Scala-direct calls (aligned declaration order; mixed class+interface, interface-first) all execute correctly on a real JVM, both legs, `IntersectionBoundDispatchAcceptanceTest` 5/5 green including the pinned open-case test.
  - **SC2 PARTIAL** — the table-stakes half (real kotlin-stdlib `sorted`/`maxOf`/`minOf` bytecode executed through Kettle-derived single-bound F-bounded wrappers) is fully proven on both legs; the stdlib's own top-level symbols are NOT directly reachable from Scala (measured, verbatim scalac errors committed) — this is a real, permanent Scala/Java-interop limitation, not a Kettle bug.
  - **SC3 PASS** — `JvmErasure.kt`/`JvmDescriptors.kt` pinned in sync against all five of Phase 57's kotlinc ground-truth descriptor shapes plus two controls, `ERASURE-SYNC-ALL-MATCH: yes`.
  - **SC4 PASS** — frozen-boundary proof shows zero golden/test-resource byte movement; every pre-existing golden/ground-truth test green on both legs.
- Disclosed the one structurally-open residual in its own `## Structurally open` section: a Scala-direct call or construction whose declared interface order does NOT match dotc's own lexicographic `erasedGlb` tie-break fails at real JVM link time with a measured, pinned `NoSuchMethodError` — this is Phase 15's original "Problem A", a genuine dotc/kotlinc divergence that cannot be fixed by reordering Kettle's emitted intersection type, since dotc's `erasedGlb` is commutative regardless of operand order. One untried idea (an object-forwarder facade/host descriptor split) is named as a candidate future spike, not a recommendation.
- Hand-edited bookkeeping: `REQUIREMENTS.md` (BOUNDS-01 ticked `[x]`/Validated with its residual named in the bullet text, 10/22 total; BOUNDS-02 left `[ ]`/Pending with a method-level-half status note), `ROADMAP.md` (Phase 59 marked 5/5 Complete, all five plan entries ticked), `STATE.md` (Phase 59 CLOSED, Phase 60 named next, progress counters advanced to 4/14 phases, 18/18 plans, 29%), `59-VALIDATION.md` (real task IDs, all rows green, Wave 0 complete).

## Task Commits

1. **Task 1: Both-legs blanket gate, frozen boundary, and 59-GATE-EVIDENCE.md** — `2d95d8a3` (docs)
2. **Task 2: Hand-edited bookkeeping (REQUIREMENTS, ROADMAP, STATE, VALIDATION)** — `6175d1ad` (docs)

**Plan metadata:** this file (written directly after the executing agent stalled with a 600s no-progress watchdog timeout immediately after Task 2's commit had already landed cleanly — both task commits, the gate run, and all bookkeeping content were independently spot-checked as complete and correct before writing this summary; only the plan's own final metadata commit was missing).

## Files Created/Modified

- `.planning/phases/59-bounds-intersection-type-erasure-fix/59-GATE-EVIDENCE.md` — SC1-SC4 verdicts, gate summary, frozen boundary, structurally-open section, bookkeeping call.
- `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, `.planning/STATE.md`, `.planning/phases/59-bounds-intersection-type-erasure-fix/59-VALIDATION.md` — hand-edited bookkeeping, direct Edit/Write only, no `gsd-tools` mutating subcommand ever run.

## Decisions Made

See `key-decisions` in frontmatter above (BOUNDS-01 Validated-with-disclosed-residual; SC2 PARTIAL; BOUNDS-02 stays Pending for Phase 60).

## Deviations from Plan

None in the plan's own substantive work — followed as written. One process deviation: the executing agent stalled (harness watchdog: "no progress for 600s") after Task 2's commit had already landed but before it wrote this plan's own SUMMARY.md. Verified independently (via `git log`, `git show --stat`, and reading `59-GATE-EVIDENCE.md`/`REQUIREMENTS.md`/`ROADMAP.md` directly) that both task commits are complete, correct, and consistent with the plan's own rules before writing this file by hand rather than re-running the plan.

## Issues Encountered

Agent stall (see above) — recovered by direct verification and manual SUMMARY authorship rather than a wasteful full re-run, since all substantive commits already existed and were confirmed correct.

## Next Phase Readiness

Phase 59 is fully closed. Phase 60 (F-Bounded Class-Level Type Parameter Pickler Fix) was already underway concurrently and is unaffected by this closing (disjoint file sets, confirmed in this gate's own frozen-boundary check). No blockers for Phase 60 or Phase 61.

---
*Phase: 59-bounds-intersection-type-erasure-fix*
*Completed: 2026-09-28*
