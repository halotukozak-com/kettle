---
gsd_state_version: 1.0
milestone: v3.0
milestone_name: TASTy Generation
status: defining_requirements
stopped_at: ""
last_updated: "2026-05-04T16:35:00.000Z"
progress:
  total_phases: 0
  completed_phases: 0
  total_plans: 0
  completed_plans: 0
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-05-04)

**Core value:** Generator NEVER produces code that doesn't compile — any Kotlin jar in, correct Scala extensions out
**Current focus:** v3.0 TASTy Generation — defining requirements

## Current Position

Phase: Not started (defining requirements)
Plan: —
Status: Defining requirements
Last activity: 2026-05-04 — Milestone v3.0 started

## Accumulated Context

### Decisions

Carrying forward all v2.0/v2.1/v2.2/v2.3/v2.4/v2.5/v2.6 decisions.

**v3.0 scope decisions (locked at milestone start):**

- **Source-code generator → legacy, reused.** Existing `CodeGenerator` + `WrapperGenerator` + `InlineDecompiler` + `CompileTestHarness` move to `kotlininterop.legacy.*` package marker (same module); remain reachable. NOT deleted. Source synthesis remains an internal intermediate even on the TASTy path — only the deliverable shifts from `*.scala` to `*.tasty + *.class`.
- **TASTy harvesting (NOT direct emission) — RESEARCH-LOCKED 2026-05-04.** Original framing said "skip Scala source step on primary path"; research (4 parallel researchers, HIGH-confidence convergent finding) confirmed no public Scala-3 TASTy-writer library exists and constructing one is infeasible (3-6 month single-contributor effort to reproduce compiler internals). REFRAMED: drive existing `dotty.tools.dotc.Driver.process()` (already used in `CompileTestHarness.scala:80,186,253,314`); stop deleting the temp output dir; harvest the `.tasty + .class` pair Dotty's own pipeline emits. ~50 LOC new code on top of v2.6 infrastructure.
- **Driver: `dotty.tools.dotc.Driver.process()` (LOCKED).** No new TASTy emitter library. `tasty-core_3:3.8.3` (existing transitive; explicit declaration added) for header validation; `ch.epfl.scala:tasty-query_3:1.8.0 % Test` (NEW) for round-trip structural validation in tests.
- **Compile-test harness: Driver-emit IS the validator (option d, LOCKED).** Refactor `CompileTestHarness` → `DriverEmissionHarness` that captures output instead of deleting it. Same Driver invocation that legacy harness uses for compile-test becomes the TASTy emit operation. Failures map to new `SkipReason.TastyEmissionFailed` (parallel to existing `CompileTestFailure`); satisfies v2.5 `avoidable == 0` invariant trivially.
- **Backward compat: dual-emit during transition.** Both TASTy and source emitted side-by-side until cutover criteria met. Cutover criteria defined as part of v3.0 success gate.
- **Distribution: TASTy + classfile** (Scala 3 + Java interop). Bare-TASTy distribution (Scala 3 only) explicitly out of scope for v3.0.
- **Inline expansion semantics.** TASTy preserves inline metadata; source emission compiles inline away. Generated `inline def` sites' callsite-rewriting behavior must be evaluated for delta. Existing inline tests (DurationSyntax, takeIf/let/run/with, mutate, KotlinFunction2/3BridgeTest) are the regression bar.
- **Permanent hard constraints carry forward** from v2.x: never add ULongProgression/UIntProgression/ULongRange/UIntRange to `unsupportedReceiverTypes`; `parallelExecution := true` stays deterministic; 0 compile errors invariant; OverloadConflict (28 cases) stays inherent; avoidable-skip == 0 across 5 production jars.

### Pending Todos

None.

### Blockers/Concerns

None at milestone-start time.

## Session Continuity

Last session: 2026-05-04 — milestone v3.0 started
Stopped at: —
Resume file: None
