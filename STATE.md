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

- **Source-code generator → legacy, reused.** Existing `CodeGenerator` + `WrapperGenerator` + `InlineDecompiler` + `CompileTestHarness` move to a legacy module/marker; remain reachable. NOT deleted. Used as fallback / Java interop / dual-emit during transition.
- **TASTy-first primary pipeline.** Read Kotlin `@Metadata` → emit TASTy + classfile pair directly. Skip Scala source emission step on the primary path.
- **Driver / library: TBD via research.** Candidates to investigate: Dotty internal `dotty.tools.dotc.core.tasty.TastyPickler` API, `tasty-query`, `scala3-tasty-inspector`, `scala3-presentation-compiler`, custom TASTy serialization. Research to identify viable driver + maintenance posture.
- **Compile-test harness fate: TBD via research.** Options: (a) keep current source-driver harness for legacy-path validation; (b) replace with TASTy round-trip validator (read TASTy back, compare); (c) replace with classfile-only verifier; (d) hybrid. Decision after research.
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
