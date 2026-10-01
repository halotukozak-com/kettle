---
phase: 58-contained-mapper-consumer-path-fixes
plan: 07
subsystem: gate/bookkeeping (no code)
tags: [closing, blanket-gate, gate-evidence, bookkeeping, defarg-04, extract-07, fidelity-15, doctor-01]

requires:
  - phase: 58-contained-mapper-consumer-path-fixes
    plans: ["58-01", "58-02", "58-03", "58-04", "58-05", "58-06"]
    provides: "DEFARG-04/EXTRACT-07/FIDELITY-15/DOCTOR-01 implementations and their own committed evidence"
provides:
  - "58-GATE-EVIDENCE.md: SC1-SC4 all PASS, judged on real JVM/javap/subprocess evidence only"
  - "Phase 58 CLOSED: DEFARG-04/EXTRACT-07/FIDELITY-15/DOCTOR-01 all Validated in REQUIREMENTS.md"
affects: ["Phase 59 (Bounds & Intersection-Type Erasure Fix) — next phase"]

tech-stack:
  added: []
  patterns:
    - "Attribution-filtered frozen-boundary proof (union of per-commit diff-trees) when raw commit range is polluted by concurrent phases, mirroring 47/57-GATE-EVIDENCE.md's own precedent"

key-files:
  created:
    - .planning/phases/58-contained-mapper-consumer-path-fixes/58-GATE-EVIDENCE.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md
    - .planning/phases/58-contained-mapper-consumer-path-fixes/58-VALIDATION.md

key-decisions:
  - "kettle-gradle-plugin:test's ConsumerTransformCachingTest failure (2/69) on the latest leg classified transient/environmental (JUnit5 extension-context temp-dir cleanup race, every embedded nested build itself BUILD SUCCESSFUL) after a clean 4/4 re-run in the kept worktree, not a Phase 58 regression"
  - "Frozen boundary computed attribution-filtered to Phase 58's own 26 commits (diff-tree union), not the raw BASE..HEAD range, since Phases 57/59/60 executed concurrently on the same branch throughout this plan's own gate-run window"
  - "All four requirements ticked: each SC verdict rests on real JVM execution, javap, or real sbt/Mill/Gradle subprocess evidence, never typecheck-only"

requirements-completed: [DEFARG-04, EXTRACT-07, FIDELITY-15, DOCTOR-01]

duration: "~4h (dominated by the ~1h11m both-legs gate + a 6min targeted re-run)"
completed: 2026-09-28
---

# Phase 58 Plan 07: Closing — Both-Legs Blanket Gate, Gate Evidence, Bookkeeping Summary

**Both-legs blanket gate run for real (LTS clean 134/134; latest leg's one failure classified transient and
confirmed clean on re-run), independently verifying Phase 59's fix for the Phase-57-disclosed bound-ordering
regression, closing Phase 58 with all four requirements (DEFARG-04, EXTRACT-07, FIDELITY-15, DOCTOR-01)
Validated on real evidence.**

## What Was Built

**Task 1 — Both-legs blanket gate, frozen boundary, `58-GATE-EVIDENCE.md`:**

- Confirmed no partial state existed on disk or in git history from the prior interrupted session (no
  `58-GATE-EVIDENCE.md`, no `58-07-SUMMARY.md`, no `58-07` commits) — started completely fresh.
- Stashed three pre-existing, unrelated dirty evidence files (Phase 57's own junit-temp-path regeneration
  noise) so `./scripts/blanket-gate.sh` ran its clean-tree pre-flight without needing
  `KETTLE_GATE_ALLOW_DIRTY=1`.
- Ran `./scripts/blanket-gate.sh` (HEAD `e05af262`, both legs cut from the same commit). LTS leg (3.3.8):
  `BUILD SUCCESSFUL in 1h 10m 14s`, 134/134 actionable tasks, zero failures. Latest leg (3.9.0): `BUILD
  FAILED in 1h 11m 7s`, 134/134 actionable tasks, exactly one failing task
  (`kettle-gradle-plugin:test`, 2/69 tests failed).
- Both failures were `org.junit.platform.commons.JUnitException: Failed to close extension context` /
  `DirectoryNotEmptyException` inside `ConsumerTransformCachingTest` — a JUnit5 extension-context temp-dir
  cleanup race (every embedded nested `GradleTestKit` build itself reported `BUILD SUCCESSFUL`), not an
  assertion failure and not caused by any Phase 58 file (that test class predates Phase 58 by 35 phases).
  Re-ran the failing test class once, standalone, in the kept `latest` worktree: all 4/4 tests, including
  the two that previously failed, PASSED cleanly (`BUILD SUCCESSFUL in 6m 7s`) — confirming the failure was
  transient/environmental.
- Independently confirmed the Phase-57-disclosed `DifferentialEquivalenceTest`/`NestedClassifierDifferentialTest`
  bound-ordering failure is GONE on both legs of this gate (`kettle-compiler-plugin:test`: 540 tests, 0
  failures on the latest leg; LTS leg's own zero-failure `check` covers it too) — real, independent
  verification that Phase 59 plan 59-01's fix (commit `442bd7fc`) resolved it.
- Computed the frozen boundary attribution-filtered to Phase 58's own 26 commits (union of per-commit
  diff-trees), since the raw `BASE..HEAD` range was heavily polluted by concurrent Phase 57/59/60 execution
  on the same branch (mirroring `47-GATE-EVIDENCE.md`/`57-GATE-EVIDENCE.md`'s own established precedent).
  Confirmed exactly 13 production `src/main` files touched, matching the plan's own expected-changes list;
  `kettle-compiler-plugin/src/main` untouched by any Phase 58 commit (one already-disclosed out-of-phase
  line from commit `8ff33b52`, not Phase 58's own); zero golden/test-resource byte movement even in the raw,
  unfiltered range.
- Wrote `58-GATE-EVIDENCE.md`: SC1-SC4 each judged PASS on real JVM execution, `javap`, or real subprocess
  evidence (never typecheck-only), with `## Gate`, `## Frozen boundary`, `## New findings`, `## What this
  phase did NOT do`, and `## Bookkeeping call` sections.
- Cleaned up the kept `latest` worktree after extracting its evidence (`git worktree remove --force`);
  `git worktree list` now shows only the main worktree plus two pre-existing, unrelated worktrees this plan
  never touched (`kettle-lts`, `.claude/worktrees/agent-a11cad7520f52a5f4`).

**Task 2 — Hand-edited bookkeeping:**

- `.planning/REQUIREMENTS.md`: ticked `[x]`/Validated for DEFARG-04, EXTRACT-07, FIDELITY-15, DOCTOR-01
  (each citing `58-GATE-EVIDENCE.md` and its own SC), flipped all four traceability-table rows to
  `Validated`, updated the Coverage block (Validated 5→9, Pending 17→13), and prepended a new `*Last
  updated:*` footer line demoting the prior one to `*Previously:*`.
- `.planning/ROADMAP.md`: top checklist line ticked with the SC1-SC4/requirement summary; all seven
  `58-0N-PLAN.md` plan-list entries ticked with `COMPLETE 2026-09-28`; the Progress table row flipped to
  `7/7`/`Complete`/`2026-09-28`; the closing-narrative paragraph mentioning Phase 58 appended with the
  closure sentence.
- `.planning/STATE.md`: `milestone_name`/`status`/`stopped_at`/`last_updated`/`last_activity` all updated
  (each prior value demoted with a `Previously:` prefix, per this file's own established convention);
  `progress` counters advanced (`completed_phases` 2→3, `total_plans`/`completed_plans` 6→13, `percent`
  14→21); `## Current Position` given a new bold lead naming Phase 59 next, prior lead demoted; the body
  `Stopped at:`/`Resume file:` pair (a pre-existing, corrupted mid-paragraph fragment from an earlier
  `gsd-tools` STATE.md-mangling incident, located by its unique `Resume file: .../58-CONTEXT.md` content)
  updated in place, `Resume file:` set to `None`; two `### Pending Todos` entries added for the
  Scala-implementor `<name>$` forwarder gap and the `blanket-gate.sh` worktree-auto-removal process finding.
  Verified via the read-only `gsd-tools frontmatter get --field progress` (never a mutating subcommand).
- `.planning/phases/58-contained-mapper-consumer-path-fixes/58-VALIDATION.md`: `wave_0_complete: false` →
  `true`; every `58-0X-0Y`/`TBD` row in the Per-Task Verification Map replaced with the real task ID, plan,
  wave, and a measured `✅ green` status against a real command; all six Wave 0 checkboxes ticked with a
  one-line "DONE" pointer to the real artifact.
- Committed all five files explicitly by path (`git add <5 files> && git commit`) — never `git add -A`;
  confirmed two unrelated, concurrently-modified Phase 59 test files (`IntersectionBoundDispatchAcceptanceTest.kt`,
  `StdlibComparableAcceptanceTest.kt`) stayed untouched and unstaged throughout.

## SC Verdicts

| SC | Requirement | Verdict | Key evidence |
|----|-------------|---------|---------------|
| SC1 | DEFARG-04 | PASS | Real JVM at jvmTarget 1.8/21, javap-verified interface-flagged `INVOKESTATIC`, both Scala legs; Scala-implementor sub-case disclosed as pre-existing, out-of-scope limitation |
| SC2 | EXTRACT-07 | PASS | Real http4k-core JVM-21 bytecode measurement (8/8 sealed classes agree, 0 disagreements), explicit tested precedence rule against ASM-patched fixtures |
| SC3 | FIDELITY-15 | PASS | Real JVM execution on both front-end paths, javap-verified `GETFIELD`/`PUTFIELD` + `getDoubled()` `INVOKEVIRTUAL` passthrough |
| SC4 | DOCTOR-01 | PASS | Real three-tool (Gradle/sbt/Mill) subprocess proof, `DOCTOR-SHAPE-IDENTICAL: yes`, Gradle's `cache=TOOL_MANAGED` disclosed as a same-shape design difference |

## Task Commits

1. **Task 1 (58-GATE-EVIDENCE.md)** — no separate commit; committed together with Task 2's bookkeeping in
   one atomic commit per the plan's own step 5 instruction.
2. **Task 2 (hand-edited bookkeeping)** — `132a4018` (docs)

## Deviations from Plan

None beyond the classification work the plan itself anticipated (Task 1 step 2's own instructions for a
failing leg). The `ConsumerTransformCachingTest` failure required exactly the disclose-and-reclassify
process the plan describes; no code was touched, no architectural question arose.

## Issues Encountered

- `scripts/blanket-gate.sh` auto-removed the LTS leg's worktree immediately upon its PASS verdict (by
  design), before this plan could harvest its own per-module JUnit XML for the gate-evidence doc. Worked
  around by citing the leg's own authoritative console summary (`134/134 actionable tasks, BUILD
  SUCCESSFUL`) plus each plan's own already-committed real LTS-leg execution evidence. Recorded as a
  `### Pending Todos` entry in STATE.md for future closing-plan authors.

## New findings

Carried forward into `58-GATE-EVIDENCE.md`'s own `## New findings` section: the Phase-57 bound-ordering
failure confirmed fixed by Phase 59's `59-01`; a new instance of this project's "concurrent
filesystem/daemon contention" failure class (`ConsumerTransformCachingTest`); the
`KETTLE_GATE_KEEP_WORKTREES` process gap; plus each of 58-01..58-06's own carried-forward findings (the
Scala-implementor forwarder gap, the real-library PermittedSubclasses measurement, the
`nestedClassifierFixture` pre-existing-unbacked finding, the Mill `runClasspath`/`compile()` dispatch bug,
and the already-fixed kettle-sbt-plugin Scala 2.12 regression).

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

Phase 58 is fully closed: 7/7 plans, all four requirements (DEFARG-04, EXTRACT-07, FIDELITY-15, DOCTOR-01)
Validated on real evidence. Phase 59 (Bounds & Intersection-Type Erasure Fix) is next —
`/gsd:plan-phase 59` (though Phase 59 was already observed executing concurrently during this plan's own
gate-run window; its own context/research/validation docs and several execution commits already exist on
`master`).

---
*Phase: 58-contained-mapper-consumer-path-fixes*
*Completed: 2026-09-28*

## Self-Check: PASSED

- FOUND: `.planning/phases/58-contained-mapper-consumer-path-fixes/58-GATE-EVIDENCE.md`
- FOUND: `.planning/REQUIREMENTS.md` (DEFARG-04/EXTRACT-07/FIDELITY-15/DOCTOR-01 all `[x]`/Validated)
- FOUND: `.planning/ROADMAP.md` (Phase 58 row `7/7 Complete`)
- FOUND: `.planning/STATE.md` (progress `completed_plans: 13`, Phase 59 named next)
- FOUND: `.planning/phases/58-contained-mapper-consumer-path-fixes/58-VALIDATION.md` (`wave_0_complete: true`, zero `58-0X-0Y` rows)
- FOUND: commit `132a4018` (docs(58): close phase 58 — contained mapper and consumer-path fixes)
- Missing items: none.
