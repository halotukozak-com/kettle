---
gsd_state_version: 1.0
milestone: v3.0
milestone_name: TASTy Generation
status: unknown
stopped_at: Completed 41-01-PLAN.md
last_updated: "2026-05-06T09:13:00.000Z"
progress:
  total_phases: 8
  completed_phases: 3
  total_plans: 8
  completed_plans: 6
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-05-04)

**Core value:** Generator NEVER produces code that doesn't compile — any Kotlin jar in, correct Scala extensions out
**Current focus:** Phase 41 — Dual-Emit Wiring in GeneratorMain
go/no-go gate)

## Current Position

Phase: 41 (Dual-Emit Wiring in GeneratorMain) — EXECUTING
Plan: 2 of 3 (41-01 complete; 41-02 next)

## Accumulated Context

### Decisions

Carrying forward all v2.0/v2.1/v2.2/v2.3/v2.4/v2.5/v2.6 decisions.

**v3.0 scope decisions (locked at milestone start):**

- **Source-code generator → legacy, reused.** Existing `CodeGenerator` + `WrapperGenerator` + `InlineDecompiler` +
  `CompileTestHarness` move to `kotlininterop.legacy.*` package marker (same module); remain reachable. NOT deleted.
  Source synthesis remains an internal intermediate even on the TASTy path — only the deliverable shifts from `*.scala`
  to `*.tasty + *.class`.

- **TASTy harvesting (NOT direct emission) — RESEARCH-LOCKED 2026-05-04.** Original framing said "skip Scala source step
  on primary path"; research (4 parallel researchers, HIGH-confidence convergent finding) confirmed no public Scala-3
  TASTy-writer library exists and constructing one is infeasible (3-6 month single-contributor effort to reproduce
  compiler internals). REFRAMED: drive existing `dotty.tools.dotc.Driver.process()` (already used in
  `CompileTestHarness.scala:80,186,253,314`); stop deleting the temp output dir; harvest the `.tasty + .class` pair
  Dotty's own pipeline emits. ~50 LOC new code on top of v2.6 infrastructure.

- **Driver: `dotty.tools.dotc.Driver.process()` (LOCKED).** No new TASTy emitter library. `tasty-core_3:3.8.3` (existing
  transitive; explicit declaration added) for header validation; `ch.epfl.scala:tasty-query_3:1.8.0 % Test` (NEW) for
  round-trip structural validation in tests.

- **Compile-test harness: Driver-emit IS the validator (option d, LOCKED).** Refactor `CompileTestHarness` →
  `DriverEmissionHarness` that captures output instead of deleting it. Same Driver invocation that legacy harness uses
  for compile-test becomes the TASTy emit operation. Failures map to new `SkipReason.TastyEmissionFailed` (parallel to
  existing `CompileTestFailure`); satisfies v2.5 `avoidable == 0` invariant trivially.

- **Backward compat: dual-emit during transition.** Both TASTy and source emitted side-by-side until cutover criteria
  met. Cutover criteria defined as part of v3.0 success gate.

- **Distribution: TASTy + classfile** (Scala 3 + Java interop). Bare-TASTy distribution (Scala 3 only) explicitly out of
  scope for v3.0.

- **Inline expansion semantics.** TASTy preserves inline metadata; source emission compiles inline away. Generated
  `inline def` sites' callsite-rewriting behavior must be evaluated for delta. Existing inline tests (DurationSyntax,
  takeIf/let/run/with, mutate, KotlinFunction2/3BridgeTest) are the regression bar.

- **Permanent hard constraints carry forward** from v2.x: never add
  ULongProgression/UIntProgression/ULongRange/UIntRange to `unsupportedReceiverTypes`; `parallelExecution := true` stays
  deterministic; 0 compile errors invariant; OverloadConflict (28 cases) stays inherent; avoidable-skip == 0 across 5
  production jars.

**Phase 39 decisions (2026-05-05):**

- **Wildcard `import kotlininterop.*` inside each moved file** rather than enumerating 7+ shared-layer types.
  Preserves the mechanical-refactor character and avoids enumerating an open-ended type list.

- **`findOffenders(Path)` exposed as pure helper inside NoLegacyImportsFromTastyTest** — enables self-validation
  against synthetic temp directories without polluting the production tasty/ layout.

- **TastyEmitter is `object TastyEmitter` (no body)** rather than a trait — symmetric with legacy emitters
  (CodeGenerator, WrapperGenerator, etc. are also objects).

**Phase 40-01 decisions (2026-05-05):**

- **PathUtil at parent-package layer (`kotlininterop.PathUtil`).** Hosting the shared `deleteDirRecursive`
  at `kotlininterop.*` (not `legacy.*` and not `tasty.*`) trivially satisfies the Phase 39
  NoLegacyImportsFromTastyTest invariant for both consumers (legacy.CompileTestHarness now + tasty.DriverEmissionHarness
  in Plan 40-02). Picked over per-package duplication for hygiene.

- **Explicit `case _: TastyEmissionFailed => false` arm in SkipReason.isAvoidable.** Catch-all already covers it,
  but the explicit arm is grep-friendly + accident-resistant in future SkipReason refactors. Mirrors the existing
  inherent-classification convention used for `OperatorName`, `NullableReceiver`, etc.

- **TastyEmissionFailed mirrors CompileTestFailure shape (single `detail: String`).** Both inherent (isAvoidable=false)
  by the same reasoning: a failure here means the synthesized def is structurally invalid and Driver could not
  pickle it. Preserves v2.5 `avoidable_skip == 0` invariant.

- **tasty-query_3:1.8.0 stays `% Test`.** Production code never imports it; round-trip structural validation
  is test-only. tasty-core promoted to Compile because DriverEmissionHarness (Plan 40-02) needs TastyHeaderUnpickler
  / TastyFormat references in main code.

- **Unqualified `PathUtil.X` form at call sites; no `import kotlininterop.PathUtil.deleteDirRecursive` shortcut.**
  Short-qualified is more grep-friendly per kettle convention. Reachable as-is because `import kotlininterop.*`
  already exists at top of legacy.CompileTestHarness.

**v3.0 roadmap structure (ratified 2026-05-04):**

8 phases, numbered 38..45 (continuing v2.6's 35-37):

| Phase | Name                                                            | Risk                               | Reqs                          |
|-------|-----------------------------------------------------------------|------------------------------------|-------------------------------|
| 38    | Driver-Harvest Spike + Scope Reframe Lock                       | HIGH-RESEARCH (milestone go/no-go) | SPIKE-01..04                  |
| 39    | Module Split + Package Marker                                   | LOW                                | LEGACY-01..03                 |
| 40    | TastyEmitter Skeleton + DriverEmissionHarness                   | MEDIUM                             | TASTY-01..04                  |
| 41    | Dual-Emit Wiring in GeneratorMain                               | MEDIUM                             | DUAL-01..04                   |
| 42    | Wrapper-Extension Two-Phase Emit                                | HIGH                               | WRAP-01..03                   |
| 43    | KCI mutate semantics bug closure (pre-parity)                   | MEDIUM                             | KCI-MUTATE-01                 |
| 44    | TASTy-Path Parity Coverage on 5 Jars + Drop-in-Jar Universality | HIGH (load-bearing)                | PARITY-01..05, GENERIC-01..02 |
| 45    | IDE Verification + Cutover + Ship                               | LOW-MEDIUM                         | IDE-01..02, CUTOVER-01..03    |

**Coverage:** 31 / 31 v3.0 requirements mapped to phases (no orphans; no duplicates).

**Phase 38 failure mode (explicit):** if Phase 38 cannot produce a working Driver-harvest end-to-end on at least one of
the 5 production jars, the v3.0 milestone re-scopes (potentially abandons direct harvest in favor of staying
source-emission-only and revisiting in v3.x).

**Phase 40-02 decisions (2026-05-05):**

- **DriverEmissionHarness copy-fork from legacy.CompileTestHarness.validate (lines 43-127).** Single-pass path
  only — wrapper two-phase path (143-370) deferred to Phase 42 WRAP-01..03. Per-CONTEXT.md "Harness derivation
  strategy: copy-fork (not extract-shared base)".

- **Always-clean tmpSrcDir, conditional-clean tmpOutDir on success path; unconditional-clean tmpOutDir on
  failure paths.** Source temp dir has no retain semantics (inputs ephemeral); only output dir benefits from
  the retainOutput flag because that's where .tasty + .class artifacts land. Failure-path cleanup always runs
  regardless of retainOutput because no .tasty + .class pair exists worth retaining when emit fails.

- **Failure detail caps at top-3 errors with grep-able prefixes.** "driver reported N error(s): msg1; msg2; msg3"
  for compile-error path; "driver infrastructure failure: <msg>" for Throwable path. Bounded SkipReason.detail
  length without losing leading-cause signal.

- **Test 7 demonstrates Using.Releasable[Path] given pattern for caller-cleanup.** Proves the documented
  "caller responsible for cleanup when retainOutput=true" contract from CONTEXT.md is mechanically enforceable
  via stdlib scala.util.Using API. Future call sites (Phase 41 GeneratorMain wiring) will use this pattern.

**Phase 41-01 decisions (2026-05-06):**

- **EmitMode placed under `kotlininterop.tasty.*`.** The toggle exists FOR the new path; legacy treats Source
  as default. NoLegacyImportsFromTastyTest 4/4 still green — EmitMode.scala has zero imports from `legacy.*`.

- **Stderr capture in tests via `System.setErr(ps)`, not `Console.withErr(ps)`.** Production code uses
  `System.err.println` (consistent with existing `[kotlin-interop]` log lines in GeneratorMain). `Console.withErr`
  only redirects scala-stdlib `Console.err`, leaving `System.err` untouched. Discovered RED-side in Task 1
  (Rule 1 bug fix folded into the same RED→GREEN cycle); pattern proactively applied to GeneratorMainEmitModeReadTest.

- **Per-suite `Object()` lock guards JVM-global state swaps (sys.props + System.err).** Munit runs cases in
  parallel by default. Each test file holds its own private lock guarding the synchronized capture region.
  Cross-suite contention not a concern in current usage; if it emerges, promote to shared `kotlininterop.testutil`.

- **SourceWriter re-implements PrintWriter loop internally rather than calling `GeneratorMain.writeFile`.**
  Peer-package convention: peers don't depend on each other's privates. The 5-LOC PrintWriter+println pattern
  is trivial; duplicating it preserves the boundary while keeping `writeFile` private (Steps 6/7/7b/7c/8 still use it).

- **Branch on emitMode deferred to Plan 41-02.** Plan 41-01 only wires the read + extracts the Source-arm sink.
  `emitMode` is read once, logged once, and otherwise unused. Plan 41-02 owns the `match { case Source =>
  SourceWriter.writeAll; case Tasty => TastyEmitter.emitAll; case Both => both + divergence-log }` fork.

### Pending Todos

Phase 41 — Plan 41-01 complete (DUAL-02). Remaining:
- **Plan 41-02 (DUAL-01 + DUAL-04):** Fill `tasty.TastyEmitter.emitAll(...)` orchestrator + GeneratorMain
  branch on `emitMode` + divergence logger for Both mode. The `emitMode` read is already wired at entry;
  Plan 41-02 just needs to insert `emitMode match { ... }` at the existing `SourceWriter.writeAll` call site.
- **Plan 41-03 (DUAL-03):** New sbt task `generateKotlinTastyArtifacts` + `Compile / unmanagedClasspath +=`
  wiring + DualEmitWiringTest 5-case suite. Independent of 41-02 (can run in parallel).

### Blockers/Concerns

None. Phase 41-01 fully green: 375 → 387 plugin tests pass (+12 net new across 41-01, 0 regressions),
scalafmtCheckAll clean, MilestoneGateTest 11/11 still green (default Source-mode behavior verbatim;
≥2000 generated methods preserved), NoLegacyImportsFromTastyTest 4/4 still green (Phase 39 boundary
preserved; EmitMode.scala lives in tasty/ with zero legacy imports), v2.5 STATE-01..07 invariant
preserved (no `@volatile var`; emitMode is a local val ready to be threaded as a parameter in 41-02).

## Performance Metrics

| Phase-Plan | Duration  | Tasks | Files | Tests Added | Completed             |
|-----------|-----------|-------|-------|-------------|-----------------------|
| 41-01     | 6m 54s    | 3     | 6     | 12          | 2026-05-06T09:10:49Z  |

## Session Continuity

Last session: 2026-05-06T09:10:49Z
`plan_complete`
Stopped at: Completed 41-01-PLAN.md
Resume file: None
