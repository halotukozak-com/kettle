---
gsd_state_version: 1.0
milestone: v2.6
milestone_name: Coverage Expansion + Function3+ Bridge
status: Phase 35 complete (FUNCN-01/02/03 closed; FUNCN-04 partial 12/130 documented); ready for Phase 36 (KCI integration)
stopped_at: Completed 35-02-PLAN.md (FUNCN-03 closed; Phase 35 complete)
last_updated: "2026-05-04T09:47:30.953Z"
last_activity: "2026-05-04 — Plan 35-02 executed: 0181d7e (KotlinFunction3BridgeTest: 15 munit cases for FUNCN-03)"
progress:
  total_phases: 3
  completed_phases: 1
  total_plans: 2
  completed_plans: 2
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-04-30)

**Core value:** Generator NEVER produces code that doesn't compile — any Kotlin jar in, correct Scala extensions out
**Current focus:** v2.6 Phase 35 complete (FUNCN-01/02/03 closed; FUNCN-04 partial); next: Phase 36 (KCI integration — JAR-01..05)

## Current Position

Phase: 35 (Function3+ Bridge) — COMPLETE
Plan: 2 of 2 complete
Status: Phase 35 closed; FUNCN-01, FUNCN-02, FUNCN-03 complete; FUNCN-04 partial (12/130 — audit over-counted, coordinate revision with Phase 37)
Last activity: 2026-05-04 — Plan 35-02 executed: 0181d7e (15 runtime munit cases on Function3+ bridge)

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
- [Phase 35]: Plan 35-01: isSimpleType predicate split admits arity 3..22 (no inline gate) + arity 0/1/2 (inline gate preserved). Arity 3..22 ceiling deviates from plan's 2..22 due to CompileTestHarness Pass-2 Dotty internal duplicate-type-Error assertion when arity 2 is opened.
- [Phase 35]: Plan 35-01: FUNCN-04 actual yield is +12 methods (5 Function3 + 1 each Function4..Function10), not +135 as audit predicted. hasUnboundTypeParams blocks most stdlib arity-3+ fns on Iterable/List/Array receivers; only Sequence receivers slip through. v2.6 milestone GATE-03 (>= 2050 method count) needs coordination with Phase 37.
- [Phase 35]: Plan 35-02: KotlinFunction3BridgeTest test scope adapted from plan's hardcoded Iterable templates to actual generated surface (Sequence + Map receivers only). 15 munit cases ship: 7 stdlib (scanIndexed/runningFoldIndexed/runningReduceIndexed on Sequence) + 6 arrow LOAD-BEARING (SequenceKt.zip arity 3-4-7) + 2 arrow Map (padZip arity-3 + zip arity-2 regression guard). Pattern: selective imports for `kotlin.sequences._ktInterop` resolve `zip` extension ambiguity with `arrow.core._ktInterop` (both export `zip` on Sequence at different arities; Scala 3 cannot disambiguate by arg count alone). Pattern: explicit lambda parameter types `(i: Int, acc: Int, v: Int)` resolve unbound-extension-type-param inference (e.g., `runningReduceIndexed[S, T]` where `S` is constrained only by operation return type).

### Pending Todos

None.

### Blockers/Concerns

None.

## Session Continuity

Last session: 2026-05-04T09:47:30.951Z
Stopped at: Completed 35-02-PLAN.md (FUNCN-03 closed; Phase 35 complete)
Resume file: None
