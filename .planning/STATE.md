---
gsd_state_version: 1.0
milestone: v2.6
milestone_name: Coverage Expansion + Function3+ Bridge
status: defining_requirements
stopped_at: ""
last_updated: "2026-04-30T00:00:00.000Z"
progress:
  total_phases: 0
  completed_phases: 0
  total_plans: 0
  completed_plans: 0
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-04-30)

**Core value:** Generator NEVER produces code that doesn't compile — any Kotlin jar in, correct Scala extensions out
**Current focus:** v2.6 Coverage Expansion + Function3+ Bridge — defining requirements

## Current Position

Phase: Not started (defining requirements)
Plan: —
Status: Defining requirements
Last activity: 2026-04-30 — Milestone v2.6 started

## Accumulated Context

### Decisions

Carrying forward all v2.0/v2.1/v2.2/v2.3/v2.4/v2.5 decisions.

**v2.6 scope decisions (locked at milestone start):**

- **Production-scope jar count: 4 → 5.** Add `kotlinx-collections-immutable` (Persistent collections — likely zero suspend, lots of generics, real Function3+ candidates in zip/fold variants).
- **Skip floor invariant: avoidable == 0 across all 5 jars.** Same gate as v2.5 (hard 0). Per-handler / per-skip-classification work scales with the new jar surface.
- **kotlinx-serialization explicitly dropped** — compiler-plugin dependency, listed in Out-of-Scope; stays out.
- **Suspend / Flow interop continues Out-of-Scope** — major arch (Continuation bridge); not in v2.6.
- **Function3+ bridge is HARD requirement (FUNCN-01)** — ship even if `kotlinx-collections-immutable` does not surface real Function3+ cases. Build via synthetic test fixtures if needed. Bridge infra latent at `CodeGenerator.scala:903` (Function2+ supported up to arity 22 — gated by `isSimpleType` + `adaptFunctionArg`).
- **MilestoneGateTest extended to 5-jar scan** — production reality match.
- **Permanent hard constraints carry forward:** never add ULongProgression/UIntProgression/ULongRange/UIntRange to `unsupportedReceiverTypes`; `parallelExecution := true` stays deterministic; 0 compile errors invariant; OverloadConflict (28 cases) stays inherent.

### Pending Todos

None.

### Blockers/Concerns

None at milestone-start time.

## Session Continuity

Last session: 2026-04-30 — milestone v2.6 started
Stopped at: —
Resume file: None
