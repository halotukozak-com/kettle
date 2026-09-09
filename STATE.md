---
gsd_state_version: 1.0
milestone: v1.4
milestone_name: Engine Hardening
status: ROADMAP.md created 2026-09-09 — 5 phases (30-34), 11/11 requirements mapped, zero orphaned
  requirements. Ready to plan Phase 30.
stopped_at: Roadmap creation complete — ROADMAP.md/STATE.md written, REQUIREMENTS.md traceability updated.
last_updated: "2026-09-09T16:00:00.000Z"
last_activity: "2026-09-09 — /gsd:new-project roadmapper created .planning/ROADMAP.md's v1.4 section (Phases
  30-34), rewrote .planning/STATE.md fresh for the new milestone (prior file had grown to 1000+ lines of
  archived v1.3 per-plan session logs — trimmed per STATE.md's own 'digest, not archive' size discipline;
  full v1.3 history remains in git log and .planning/milestones/v1.3-*.md), and updated
  .planning/REQUIREMENTS.md's traceability table (11/11 mapped, 0 unmapped)."
progress:
  total_phases: 5
  completed_phases: 0
  total_plans: 0
  completed_plans: 0
  percent: 0
---

# Project State

## Project Reference

See: `.planning/PROJECT.md` (updated 2026-09-09 — v1.3 shipped; v1.4 scoped).

**Core value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` typechecks it directly
from Kettle-generated TASTY, no Java-interop fallback needed.

**Current focus:** v1.4 (Engine Hardening) — fix five real, already-root-caused Kettle engine gaps found via
`examples/consumer-showcase/` during v1.3 (`data object` derivation crash, kotlinx-datetime multi-file-class
merge, `ByteArray` overload-poisoning, wrongly-abstract TASTY flags, a corrupted derived classfile). The
frozen-engine boundary (`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-metadata-frontend`
`src/main`) is deliberately LIFTED this milestone — the first time since v1.2 Phase 22 — since that's exactly
where all five bugs live. Every other module's `src/main` stays frozen: no delivery-layer changes are in
scope. `SCALACLI-02`/`METALS-01`/`DOCTOR-01`/plugin-publishing remain deferred, not part of v1.4.

## Current Position

Phase: none started — Phase 30 (Corrupted Classfile — Root-Cause & Fix) ready to plan
Plan: none — awaiting `/gsd:plan-phase 30`
Status: ROADMAP.md created. 5 phases (30-34), 11/11 requirements mapped, zero orphaned requirements:
  CORRUPT-01/02 → Phase 30; DATAOBJ-01/02 → Phase 31; BYTEARRAY-01/02 + ABSTRACT-01/02 → Phase 32;
  MULTIFILE-01/02 → Phase 33; EXAMPLE-01 → Phase 34 (the milestone's closing acceptance phase, depends on all
  four preceding fix phases). Phase 30 scheduled first per the milestone's own root-cause-first
  recommendation (most severe finding — genuine bytecode corruption, not just a TASTY-representation gap).
Last activity: 2026-09-09 — roadmap created (see `last_activity` in frontmatter for full detail).

Progress: [░░░░░░░░░░] 0% (0/5 phases, 0 plans — plan counts are TBD until each phase is planned)

## Performance Metrics

**Velocity (v1.0-v1.3 cumulative):** 155 plans across 29 phases (v1.0: 68, v1.1: 29, v1.2: 36, v1.3: 22).
v1.4 metrics reset; will populate after Phase 30's first plan completes.

## Accumulated Context

### Decisions

Full decision log lives in `.planning/PROJECT.md`'s Key Decisions table. v1.4-specific decisions made during
roadmap creation:

- Frozen-engine boundary lifted for exactly 4 modules (`kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`,
  `kettle-metadata-frontend`) — all 5 delivery-layer modules (`kettle-consumer`, `kettle-gradle-plugin`,
  `kettle-consumer-support`, `kettle-sbt-plugin`, `kettle-mill-plugin`) remain frozen; v1.4 is exclusively
  engine-correctness work.
- BYTEARRAY-01/02 and ABSTRACT-01/02 combined into one phase (32) since both are independently diagnosed but
  share the same real triggering library/class shape (`okhttp3.RequestBody`).
- MULTIFILE-01/02 given its own dedicated phase (33), scheduled after the other three independent fixes,
  since it requires a genuinely new metadata-extraction capability (multi-classfile merging), not just a
  validation-check relaxation.
- CORRUPT-01/02 scheduled first (Phase 30) among the five fixes per the milestone brief's own recommendation —
  most severe finding, real bytecode corruption, root-causing it first may inform the other fixes.
- EXAMPLE-01 is the milestone's sole closing phase (34), depending on all four fix phases — cannot run
  standalone or early.

### Pending Todos

None yet.

### Blockers/Concerns

None yet — Phase 30 not yet planned.

## Session Continuity

Last session: 2026-09-09T16:00:00.000Z
Resume file: None
Stopped at: ROADMAP.md/STATE.md written, REQUIREMENTS.md traceability updated. Next: `/gsd:plan-phase 30`.
