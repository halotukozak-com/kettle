---
gsd_state_version: 1.0
milestone: v1.0
milestone_name: Kotlin-to-Scala 3 TASTY Bridge
status: shipped
stopped_at: v1.0 milestone complete — all 10 phases, 68/68 plans, audit passed
last_updated: "2026-08-28T21:30:00.000Z"
progress:
  total_phases: 10
  completed_phases: 10
  total_plans: 68
  completed_plans: 68
  percent: 100
---

# Project State

## Project Reference

See: `.planning/PROJECT.md` (updated 2026-08-28 after v1.0 milestone).

**Core value:** A Scala 3 project can add a Kotlin library built with Kettle as a dependency, and `scalac`
resolves and typechecks it directly from the generated TASTY — extension methods, data classes, sealed class
hierarchies, `Mirror` derivation, and context parameters behave as native Scala 3 constructs, no Java-interop
fallback needed. **Validated in v1.0.**

**Current focus:** v1.0 is shipped (tag `v1.0`, archived to `.planning/milestones/v1.0-*`). No v1.1 roadmap
exists yet — `PROJECT.md`'s Active requirements section lists candidate scope pulled from
`.planning/FEATURE-PARITY.md`'s Extended Fidelity table (FIDELITY-01..06, FUTURE-05/06/07/11 in particular).
Run `/gsd:new-milestone` to turn that into a committed roadmap, or continue ad-hoc TDD gap-closure work
directly against `FEATURE-PARITY.md` per the user's own established preference this session.

## Current Position

v1.0 complete. All 10 phases shipped 2026-08-28 (see `.planning/MILESTONES.md` for the full summary and
`.planning/milestones/v1.0-ROADMAP.md`/`v1.0-REQUIREMENTS.md` for the archived phase-by-phase record).
Full per-phase execution history (plan-by-plan) lives in git log and each phase's own `SUMMARY.md`/
`VERIFICATION.md` files under `.planning/phases/`.

Milestone audit: `.planning/v1.0-MILESTONE-AUDIT.md` (also archived to `.planning/milestones/`) —
**status: passed**, 31/31 requirements satisfied, 867/867 tests green on a forced fresh re-run, zero broken
cross-phase wiring.

## Performance Metrics

See `.planning/milestones/v1.0-ROADMAP.md` and individual phase `SUMMARY.md` files for per-plan duration/task/
file-count metrics accumulated during v1.0. Not re-summarized here to keep this file lean for the next
milestone — this section resets per milestone.

## Accumulated Context

### Established Project-Wide Disciplines (carry forward into every future milestone)

- **"Measured, not assumed"**: every new TASTY/JVM shape is verified against real dotc/scalac/kotlinc output
  (javap, TASTY byte dumps, tasty-query) before being implemented. Founding discipline since Phase 1,
  reconfirmed every phase through Phase 10.
- **Rung-3 evidence bar**: a requirement is only tickable with real kotlinc → real Kettle plugin → real scalac
  → real JVM EXECUTION, not typecheck-only success. Typecheck-only success has historically hidden real gaps
  (the `MODULE$` bug, FIDELITY-09/10/11).
- **Multi-plan-requirements bookkeeping**: only a phase's designated CLOSING plan may mark that phase's
  requirement IDs `[x]` Complete in REQUIREMENTS.md. A real past bug (an executor ticking early) is why this
  is enforced — held across every multi-plan phase in v1.0 (3, 4, 5, 6, 8, 10), verified at milestone audit.
- **Concurrent-Gradle-build hazard**: never run two full Gradle builds against the same non-worktree checkout
  concurrently (documented occurrences at 08-05, 08-10). Plan execution within a phase runs fully sequential
  for this reason.
- **"Skip with warning, never abort"**: an unrepresentable Kotlin construct is refused via the
  `UnsupportedFeature`/`UnsupportedConstruct` registry with a located, categorized diagnostic — the module
  still compiles, nothing is silently mis-emitted.

### Open Items Carried Into Next Milestone

- Candidate v1.1 scope: see `PROJECT.md`'s Active requirements section (FIDELITY-01..06, FUTURE-05/06/07/11,
  in a roughly prioritized order the user and I discussed at v1.0's close).
- Non-blocking tech debt (documented, not regressing): parameterized enum cases remain typecheck-only, not
  execution-proven (Phase 4); a pre-existing flaky multi-module parallel-test-execution race unrelated to
  Kettle's own code (Phase 3). See `.planning/v1.0-MILESTONE-AUDIT.md` for full detail.
- `Raise` DSL's own context-receiver-shaped surface (FUTURE-02) remains unaddressed — CTXREC-01 delivered the
  underlying context-parameter mechanism it would need, but Arrow's `Raise` DSL usage itself was not attempted.

## Session Continuity

Last session: 2026-08-28T21:30:00.000Z
Resume file: None
Stopped at: v1.0 milestone shipped and archived; tag `v1.0` created.
