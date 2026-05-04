---
gsd_state_version: 1.0
milestone: v2.6
milestone_name: Coverage Expansion + Function3+ Bridge
status: ready_to_plan
stopped_at: ""
last_updated: "2026-05-04T00:00:00.000Z"
progress:
  total_phases: 3
  completed_phases: 0
  total_plans: 0
  completed_plans: 0
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-04-30)

**Core value:** Generator NEVER produces code that doesn't compile — any Kotlin jar in, correct Scala extensions out
**Current focus:** v2.6 Coverage Expansion + Function3+ Bridge — REQUIREMENTS + ROADMAP defined; ready to plan Phase 35

## Current Position

Phase: 35 (Function3+ Bridge) — Not started
Plan: —
Status: Ready to plan Phase 35
Last activity: 2026-05-04 — REQUIREMENTS.md (14 reqs) + ROADMAP.md (3 phases) defined

## Accumulated Context

### Decisions

Carrying forward all v2.0/v2.1/v2.2/v2.3/v2.4/v2.5 decisions.

**v2.6 scope decisions (locked at milestone start):**

- **Production-scope jar count: 4 → 5.** Add `kotlinx-collections-immutable-jvm` 0.4.0 — clean transitive (kotlin-stdlib only); zero coroutines / zero kotlin-reflect / zero atomicfu pull-in.
- **Skip floor invariant: avoidable == 0 across all 5 jars.** Same gate as v2.5 (hard 0). Per-handler / per-skip-classification work scales with the new jar surface.
- **kotlinx-serialization explicitly dropped** — compiler-plugin dependency, listed in Out-of-Scope; stays out.
- **Suspend / Flow interop continues Out-of-Scope** — major arch (Continuation bridge); not in v2.6.
- **Function3+ bridge is HARD requirement (FUNCN-01).** Production jars (kotlin-stdlib + arrow-core + kotlinx-io) already expose 135 unique non-suspend Function3+ extension fns per `javap -p` audit — no synthetic Kotlin fixture needed. Bridge infra latent at `CodeGenerator.scala:902-908` (functionNWrapper supports arity 0-22 — gated by `isSimpleType` line 1299 + `adaptFunctionArg` line 902).
- **MilestoneGateTest extended to 5-jar scan** — production reality match.
- **KCI itself has zero Function3+ extension fns** per audit — KCI integration and FUNCN-01 are independent. Phase ordering: 35 (FUNCN-01) → 36 (KCI) → 37 (Gate) per FEATURES.md MVP recommendation (Function3+ first, isolates regressions before KCI noise).
- **Permanent hard constraints carry forward:** never add ULongProgression/UIntProgression/ULongRange/UIntRange to `unsupportedReceiverTypes`; `parallelExecution := true` stays deterministic; 0 compile errors invariant; OverloadConflict (28 cases) stays inherent.

### Pending Todos

None.

### Blockers/Concerns

None.

## Session Continuity

Last session: 2026-05-04 — requirements + roadmap defined; pre-existing scalafmt drift cleaned
Stopped at: ready to plan Phase 35
Resume file: None
