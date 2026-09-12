---
gsd_state_version: 1.0
milestone: v1.5
milestone_name: Engine Gap Closure
status: "v1.5 Engine Gap Closure ROADMAP CREATED 2026-09-12. 6 phases (36-41), 8 requirements
  (ROBUST-01, LENS-01, FBOUND-01, COMPANION-01, COMPANION-02, DEFAULTBRIDGE-01, VARARG-01, EXAMPLE-02),
  100% coverage, zero orphaned requirements. Phase 36 (Per-Unit Derivation Robustness) is next, lands
  first by explicit user decision to de-risk every phase below (turns a throwing derivation unit into a
  graceful located skip instead of an aborted whole-jar derivation). Sequencing: 36 (robustness) -> 37
  (Lens owner=null + FBOUNDED_METHOD_TYPE_PARAMETER erasure, batched -- same pickler/erasure territory
  per unsupported-construct-triage.md buckets A6/A7) -> 38 (Status/Response companion-surface backing,
  batched -- suspected one root cause per bucket A5) -> 39 (kotlinx-datetime $default/OverloadMarker
  bridge exposure, independent) -> 40 (kotlin.Array<T> vararg support for http4k routes(vararg ...),
  independent) -> 41 (milestone acceptance -- examples/consumer-showcase rewritten to use the real,
  idiomatic API for all five original gaps, zero workarounds remaining, matching v1.4 Phase 34's own
  real-library milestone-acceptance precedent; zero Kettle engine src/main expected to be touched this
  phase). Frozen-boundary expectation for the milestone: kettle-model/kettle-mapper/kettle-tasty-emitter/
  kettle-metadata-frontend src/main (the modules v1.4 touched for similar engine-fix work), plus
  kettle-consumer specifically for Phase 36's DerivedJarAssembler fix. Files written this session:
  ROADMAP.md (Phase Details for 36-41 + Progress table rows + v1.5 milestone summary paragraph),
  REQUIREMENTS.md (Traceability table filled, Coverage 8/8 mapped), STATE.md (this file) -- all
  hand-edited per this project's own multi-plan-requirements bookkeeping discipline (no gsd-tools
  state-mutating subcommand invoked).
  // UPDATE 2026-09-12 (36-01 execution, COMPLETE): Task 1 done/committed (db00993, kctfork wired into
  kettle-consumer + working in-process fixture-jar harness). Task 2 was initially BLOCKED (docs commit
  10feb48): measured FOUR LensInjector trigger shapes against the real DerivedJarAssembler.assemble()
  pipeline, all four refused upstream by kettle-mapper's own Phase-31 ENCLOSING_CLASS_TYPE_PARAM_BOUND
  guard (KotlinToScala3Mapper.kt:1620-1644) before reaching the emitter -- LENS-01 is no longer reachable
  at DerivedJarAssembler's emission-time catch site. Further research confirmed every OTHER currently-open
  v1.5 gap (FBOUND-01, COMPANION-01/02, DEFAULTBRIDGE-01, VARARG-01) is likewise mapper-refused or
  non-crashing -- no natural trigger exists today. RE-SCOPED (commit f0ee759, per 36-CONTEXT.md's own
  sanctioned synthetic-fault-injection fallback) to a forged @kotlin.Metadata dangling type-parameter-id
  bound, reaching the identical real Scala3TreePickler.typeRef throw site/IllegalArgumentException shape
  LENS-01 itself exercises. Task 3 (commit 5c4b0c6) implemented the per-unit try/catch(RuntimeException)
  fix exactly as originally specified in DerivedJarAssembler.kt. Full kettle-consumer + kettle-testkit
  suites green, zero regressions, frozen boundary honored (only kettle-consumer touched).
  See .planning/phases/36-per-unit-derivation-robustness/36-01-SUMMARY.md. NEXT STEP: plan 36-02 (full
  blanket gate, 36-GATE-EVIDENCE.md, ROBUST-01 tick in REQUIREMENTS.md).
  // PRIOR: v1.4 Engine Hardening MILESTONE COMPLETE 2026-09-12 -- all 7 phases (30, 31, 32, 33, 34,
  34.1, 35) done, 15/15 requirements Validated. Milestone audit PASSED
  (.planning/v1.4-MILESTONE-AUDIT.md): 15/15 requirements Validated across 3 independent sources, 7/7
  phases independently goal-backward verified, zero critical gaps, zero orphaned requirements, zero
  broken E2E flows. Full v1.4 phase-by-phase history archived in ROADMAP.md's v1.4 Progress-section
  narrative and .planning/milestones/v1.4-ROADMAP.md / v1.4-REQUIREMENTS.md."
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-09-12)

**Core value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` typechecks it
directly from Kettle-generated TASTY, no Java-interop fallback needed.
**Current focus:** Phase 36 — Per-Unit Derivation Robustness (v1.5 Engine Gap Closure)

## Current Position

Phase: 36 of 41 (Per-Unit Derivation Robustness)
Plan: 01 of 2 in current phase — COMPLETE (all 3 tasks done); 36-02 (full blanket gate, ROBUST-01 tick) next
Status: 36-01 COMPLETE. Per-unit try/catch(RuntimeException) isolation implemented in DerivedJarAssembler,
  proven against a real fixture (synthetic @kotlin.Metadata fault injection re-scope, see
  .planning/phases/36-per-unit-derivation-robustness/36-01-SUMMARY.md), full kettle-consumer +
  kettle-testkit suites green, frozen boundary honored. Ready for plan 36-02.
Last activity: 2026-09-12 — 36-01 Task 2 re-scoped from the no-longer-reachable LENS-01 trigger to a
  synthetic @kotlin.Metadata dangling-type-parameter-id fault injection (commit f0ee759, RED confirmed:
  IllegalArgumentException: type-parameter reference 'T999' has no enclosing class to qualify it), then
  Task 3's GREEN per-unit try/catch fix implemented exactly as originally specified (commit 5c4b0c6).

Progress: [█░░░░░░░░░] ~8% (v1.5; v1.0-v1.4 all previously shipped, see MILESTONES.md; plan 36-01 of
  Phase 36's 2 plans complete)

## Performance Metrics

**Velocity (cumulative, v1.0-v1.4):**
- Total plans completed: 216 (68 + 29 + 36 + 22 + 41 + 8 across 34.1, folded into the 41)
- v1.5: 1 plan completed so far (36-01)

**By Milestone:**

| Milestone | Phases | Plans | Status |
|-----------|--------|-------|--------|
| v1.0 | 10 | 68 | Shipped 2026-08-28 |
| v1.1 | 8 | 29 | Shipped 2026-09-04 |
| v1.2 | 6 | 36 | Shipped 2026-09-06 |
| v1.3 | 5 | 22 | Shipped 2026-09-09 |
| v1.4 | 7 | 41 | Shipped 2026-09-12 |
| v1.5 | 6 | TBD | In progress |

**Recent Trend:**
- v1.4 ran 2026-09-09 → 2026-09-12 (4 days, 7 phases) — no v1.5 plans executed yet, no trend data.

*Updated after each plan completion*

## Accumulated Context

### Decisions

Decisions are logged in PROJECT.md Key Decisions table.
Recent decisions affecting current work:

- v1.5 scope confirmed 2026-09-12 (locked during v1.4 close-out, reconfirmed at `/gsd:new-milestone`
  time): fix the five real, still-open engine gaps navigated around in `examples/consumer-showcase`
  during v1.4, plus two closely-related already-diagnosed items (LENS-01, FBOUND-01), then rewrite
  `examples/consumer-showcase` to remove every workaround.
- Phase 36 (ROBUST-01) lands first, ahead of any other fix — de-risks every subsequent phase by turning
  a throwing derivation unit into a graceful skip.
- Phase 37 batches LENS-01 + FBOUND-01 (same pickler/erasure territory); Phase 38 batches COMPANION-01 +
  COMPANION-02 (suspected shared root cause); Phase 39 (DEFAULTBRIDGE-01) and Phase 40 (VARARG-01) are
  each independent root-cause investigations; Phase 41 is the milestone's closing acceptance phase.

### Pending Todos

None yet for v1.5 — see `.planning/todos/pending/` if any exist from prior milestones.

### Blockers/Concerns

**RESOLVED (36-01, 2026-09-12):** Plan 36-01's Task 2 regression fixture could not reproduce LENS-01 (the
`Lens owner=null` emission-time throw) at `DerivedJarAssembler`'s catch site — `kettle-mapper`'s
`KotlinToScala3Mapper.kt:1620-1644` (Phase 31's `ENCLOSING_CLASS_TYPE_PARAM_BOUND` refuse) already
intercepts every measured `LensInjector`-shaped trigger upstream of the emitter. Further research confirmed
no natural, currently-open construct throws at this catch site at all (every other v1.5 gap is likewise
mapper-refused or non-crashing). Re-scoped per CONTEXT.md's own sanctioned synthetic-fault-injection
fallback: a forged `@kotlin.Metadata` dangling type-parameter-id bound reaches the identical real throw
site/exception shape. Plan 36-01 is now COMPLETE (all 3 tasks). Full trace:
`.planning/phases/36-per-unit-derivation-robustness/evidence/36-01-red-before-fix.txt` (current, re-scoped
measurement), `evidence/36-01-red-before-fix-v1-lens01-superseded.txt` (original 4-shape measurement,
preserved), and `.planning/phases/36-per-unit-derivation-robustness/36-01-SUMMARY.md`.

Carried awareness from v1.4 research (non-blocking, informational): `okio.ByteString`'s
A1-family status remains deliberately unmeasured (not in v1.5 scope); A8/A9/A10 (`Wildcard` stale
`toString`, `Sorter` cyclic-reference, `AppliedIntRepo` `NoSuchMethodError`) explicitly deferred past v1.5.

## Session Continuity

Last session: 2026-09-12 — Completed 36-01-PLAN.md: Task 1 (db00993), Task 2 re-scoped RED (f0ee759,
  synthetic @kotlin.Metadata fault injection after confirming LENS-01 is no longer reachable), Task 3
  GREEN (5c4b0c6, per-unit try/catch(RuntimeException) fix). Full kettle-consumer + kettle-testkit suites
  green, zero regressions.
Stopped at: 36-01 COMPLETE — see .planning/phases/36-per-unit-derivation-robustness/36-01-SUMMARY.md
  "Next Phase Readiness". Next: plan 36-02 (full blanket gate, 36-GATE-EVIDENCE.md, ROBUST-01 tick).
Resume file: .planning/phases/36-per-unit-derivation-robustness/36-01-SUMMARY.md
