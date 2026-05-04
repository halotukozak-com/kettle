---
gsd_state_version: 1.0
milestone: v2.6
milestone_name: Coverage Expansion + Function3+ Bridge
status: unknown
stopped_at: Completed 36-01-PLAN.md (JAR-01/02/03 closed; KCI baseline 41 methods captured for Plan 36-02 handoff)
last_updated: "2026-05-04T10:26:03.758Z"
progress:
  total_phases: 3
  completed_phases: 1
  total_plans: 4
  completed_plans: 3
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-04-30)

**Core value:** Generator NEVER produces code that doesn't compile — any Kotlin jar in, correct Scala extensions out
**Current focus:** Phase 36 — kotlinx-collections-immutable Integration

## Current Position

Phase: 36 (kotlinx-collections-immutable Integration) — EXECUTING
Plan: 2 of 2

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
- [Phase 36]: Plan 36-01: KCI dependency wired (build.sbt +2 lines, plugin Test + example compile scopes, `-jvm` artifact suffix per Pitfall 1). internalPackages extended with `kotlinx/collections/immutable/implementations/` + `kotlinx/collections/immutable/adapters/` (trailing-slash discipline). Pitfall 9 (Dotty ICE) and Pitfall 11 (4→5 jar InlineClassMangledMethod regression) both cleared — 348 plugin/test + 636 example/test pass; existing 4-jar def-counts unchanged (kotlin_collections_extensions = 439). KCI baseline def-count is **41**, well below the FEATURES.md F yield estimate (84-100) — Plan 36-02 must reconcile (likely candidates: hasUnboundTypeParams filter, Pitfall 12 nested-`$` Builder receivers, PersistentMap.mutate K vs K² type-param mismatch in compile-failures.txt). 8-jar log line (was 7) confirms KCI auto-pickup via kotlinJars filter (JAR-02). `mutate` Function1 emission verified at 2 sites (PersistentList, PersistentSet); PersistentMap.mutate is in compile-failures.txt as the lone KCI failure. Pre-existing scalafmt violation in KotlinFunction3BridgeTest.scala (from Phase 35-02 commit 0181d7e) auto-fixed in commit 6004690 (Rule 3 blocking). Generated KCI extension landed as `kotlinx_collections_immutable_extensions.scala` (single file, `package kotlinx.collections.immutable`, `object _ktInterop`).

### Pending Todos

None.

### Blockers/Concerns

None.

## Session Continuity

Last session: 2026-05-04T10:26:03.757Z
Stopped at: Completed 36-01-PLAN.md (JAR-01/02/03 closed; KCI baseline 41 methods captured for Plan 36-02 handoff)
Resume file: None
