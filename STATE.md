---
gsd_state_version: 1.0
milestone: v1.4
milestone_name: Engine Hardening
status: Phase 30 in progress — 30-01 (Wave-0 scaffolding) complete; CorruptedClassfileFixtureTest RED by
  design (root-caused AIOOBE reproduced). Next: 30-02-PLAN.md.
stopped_at: Completed 30-01-PLAN.md — corruptFixture source set, okhttpProbe config, DerivedTastyInspector,
  CorruptEvidence, CorruptedClassfileFixtureTest (documented Wave-0 RED).
last_updated: "2026-09-09T19:00:00.000Z"
last_activity: "2026-09-09 — executed 30-01-PLAN.md: built the synthetic corruptFixture (kettle.corrupt.*)
  whose Kettle-derived AbstractNoCompanion.tasty (214 bytes) ends its ASTs section on the TASTY ABSTRACT
  tag 0x09; added DerivedTastyInspector / CorruptEvidence / okhttpProbe; CorruptedClassfileFixtureTest
  lands the documented Wave-0 RED (real scalac 3.8.4: ArrayIndexOutOfBoundsException Index 214 out of
  bounds for length 214; shape-guard test PASSED). Commits 0971c0c, f880b45, b3021b1."
progress:
  total_phases: 5
  completed_phases: 0
  total_plans: 4
  completed_plans: 1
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

Phase: 30 (Corrupted Classfile — Root-Cause & Fix) — in progress, 1/4 plans complete
Plan: 30-01 complete → next is 30-02-PLAN.md (OkHttpConsumerProofTest, real okhttp-jvm derivation + SC4 sweep)
Status: 30-01 built all Wave-0 test scaffolding that does not need the real okhttp jar. The synthetic
  `corruptFixture` (`kettle.corrupt.AbstractNoCompanion` / `ConcreteImpl`) reproduces 30-RESEARCH.md's
  root-caused shape: the Kettle-derived `AbstractNoCompanion.tasty` is 214 bytes, single section `[ASTs]`,
  last byte `0x09` (`TastyFormat.ABSTRACT`). `CorruptedClassfileFixtureTest` is RED by design — its
  shape-guard passes, its three fix-guards fail, and its real-scalac guard fails with
  `ArrayIndexOutOfBoundsException: Index 214 out of bounds for length 214` (N == the .tasty's own length).
  The fix is 30-03's job (`kettle-tasty-emitter/src/main` only).
Last activity: 2026-09-09 — executed 30-01-PLAN.md (see `last_activity` in frontmatter for full detail).

Progress: [░░░░░░░░░░] 0% (0/5 phases complete; Phase 30 at 1/4 plans)

## Performance Metrics

**Velocity (v1.0-v1.3 cumulative):** 155 plans across 29 phases (v1.0: 68, v1.1: 29, v1.2: 36, v1.3: 22).

**v1.4:**

| Phase | Plan  | Duration | Tasks | Files | Notes |
|-------|-------|----------|-------|-------|-------|
| 30    | 30-01 | ~40 min  | 3     | 7     | Wave-0 scaffolding; CorruptedClassfileFixtureTest RED by design (AIOOBE 214/214) |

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

- 30-01 deviation (Rule 3): `ConcreteImpl` needed one constructor `val` so the corruptFixture jar emits a
  `*.kettle-backing` sidecar (`DerivedJarAssembler` step 5 hard-checks this). `AbstractNoCompanion.kt` — the
  actual reproduction — is byte-for-byte untouched. Non-blocking; documented in `30-01-SUMMARY.md`.
- The phase's `evidence/` dir now holds `30-01-fixture-consumer-scala-3.8.4.txt` which embeds a volatile
  JUnit @TempDir path; expect it to churn on reruns until 30-03 turns the test green.

## Session Continuity

Last session: 2026-09-09T19:00:00.000Z
Resume file: None
Stopped at: Completed 30-01-PLAN.md (commits 0971c0c, f880b45, b3021b1). Next: execute 30-02-PLAN.md.
