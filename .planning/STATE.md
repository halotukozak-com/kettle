---
gsd_state_version: 1.0
milestone: v3.0
milestone_name: TASTy Generation
status: unknown
stopped_at: Completed 42-02-PLAN.md (WRAP-02 closed; ready for Plan 42-03)
last_updated: "2026-08-01T07:35:32.568Z"
progress:
  total_phases: 8
  completed_phases: 4
  total_plans: 11
  completed_plans: 10
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-05-04)

**Core value:** Generator NEVER produces code that doesn't compile — any Kotlin jar in, correct Scala extensions out
**Current focus:** Phase 42 — Wrapper-Extension Two-Phase Emit
go/no-go gate)

## Current Position

Phase: 42 (Wrapper-Extension Two-Phase Emit) — IN PROGRESS
Plan: 2 of 3 (42-02 complete — WRAP-02 closed; ready for Plan 42-03)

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

**Phase 41-02 decisions (2026-05-06):**

- **TastyEmitter chunking: one-file-per-emit.** Each `validatedFiles` entry → one `DriverEmissionHarness.emit`
  call with `retainOutput=true`. Per-file is the simplest correct strategy; keeps failure mode crisp (one bad
  file → one Left, not a cascade). Phase 44 will optimize once parity surface is proven (per PROJECT.md "v3.0
  correctness > speed"). Phase 42 wrapper-extension two-phase will revise this chunking to the wrapper-then-
  extension two-pass scheme.

- **DivergenceReport frozen output prefix `[KETTLE-DUAL-EMIT] divergence-report` is the Phase 45 grep anchor.**
  Body is a structured 6-line block: source-emit-count, tasty-emit-count, delta, source-skip-categories
  histogram, tasty-skip-categories histogram, categorical-divergence count. Histograms sorted by descending
  count for stable, scannable output.

- **Both-arm runs SourceWriter first, TastyEmitter second; divergence summary printed AFTER both complete.**
  Sequential ordering locked in 41-CONTEXT.md per shared-resource thread-safety (MetadataReader cache,
  CodeGenerator state). No interleaving.

- **Steps 6+ (data classes / sealed mirrors / relays / auto-import) stay outside the emitMode branch in 41-02.**
  Convenience .scala files via local `writeFile` helper fire on ALL three arms — including Tasty mode. Moving
  them inside the branch is a Phase 42+ scope creep concern. Consequence: Tasty mode produces `.scala` files
  for Step 6+ output but skips `validatedFiles → outputDir` (the Step 5 verified-extension cluster). The
  DualEmitWiringTest Tasty case asserts on the `TASTy mode:` log line and absence of the divergence summary,
  NOT on a zero `.scala`-file count. Documented inline in the test.

- **outputRoot parameter on TastyEmitter.emitAll is informational-only in 41-02.** Captured paths come from
  temp dirs created by DriverEmissionHarness; outputRoot is logged but not used to relocate artifacts. Phase 41-03
  (sbt task wiring) and Phase 42 (wrapper-extension two-phase) may revise.

- **v2.5 STATE-01..07 invariant preserved: zero `@volatile var` in GeneratorMain.scala.** emitMode is threaded
  as a local val into the match expression; no global mutable state introduced.

**Phase 41-03 decisions (2026-05-06):**

- **unmanagedClasspath wiring uses static outputDir, not the task value.** The plan's suggested
  `Compile / unmanagedClasspath += (generateKotlinTastyArtifacts.value...)` triggers a cyclic reference:
  unmanagedClasspath ← Compile/dependencyClasspath ← generateKotlinTastyArtifacts (which reads
  dependencyClasspath internally to find Kotlin jars). Replaced with
  `Compile / unmanagedClasspath += Attributed.blank((Compile / target).value / "kotlin-interop-tasty")` —
  points at the *static* outputDir; the task is invoked explicitly when needed, populating the dir.
  Empty dir is permitted in Phase 41-03 per CONTEXT.md "informational, non-gating".

- **GeneratorMain.relocateCaptures stays private.** Walks each `Right(tempDir)` from
  `TastyEmitter.emitAll`, copies regular files into `outputDir` preserving package-relative paths via
  `tempDir.relativize(src)`, deletes the temp dir afterwards via `PathUtil.deleteDirRecursive`. The sbt
  task body returns `Seq[File]` via filesystem walk over `outputDir` — no API exposure needed because
  the task observes the OUTPUT, not the helper.

- **Promoted per-suite `Object()` locks to shared `kotlininterop.testutil.JvmGlobalLock`.** Plan 41-01
  left an explicit escape hatch ("If cross-suite races emerge later, a shared kotlininterop.testutil
  lock can be promoted"). Adding SbtTastyTaskSmokeTest as a 4th suite that swaps `System.err` exposed
  the cross-suite race — DualEmitWiringTest "Both mode" intermittently captured stderr that was
  redirected away by an in-flight SbtTastyTaskSmokeTest case. Fixed by switching all 4 affected
  suites (EmitModeTest, GeneratorMainEmitModeReadTest, DualEmitWiringTest, SbtTastyTaskSmokeTest) to
  the shared lock. Verified: 407/407 across multiple consecutive clean runs.

- **Two-level smoke test strategy (log-line + DriverEmissionHarness direct).** In-process Driver fails
  on the sbt-test classpath due to multiple scala3-library classfile sources (scala3-compiler +
  scala3-library + tasty-query + plugin classes) producing Predef ScalaSignature conflicts. Programmatic
  `GeneratorMain.main` against the kotlin-stdlib jar yields 0 emitted, 37 skipped in-process. Restructured
  smoke test asserts at TWO levels: log-line shape (resilient) + DriverEmissionHarness.emit on a
  classloader-derived cp (mirrors DriverEmissionHarnessTest). Forked-JVM happy path verified out-of-band:
  `sbt show example/generateKotlinTastyArtifacts` returns hundreds of artifacts under
  `example/target/kotlin-interop-tasty/`.
- [Phase 42-01]: emitWithWrappers signature locked-final at 8 params (wrapperFiles, extensionFiles, classpath, outputRoot, retainOutput, typeAliasFallback, inlineClasses, wrapperFileNameFor) so Plan 42-02 activates callbacks without a signature-breaking change
- [Phase 42]: [Phase 42-02]: emitWithWrappers signature stayed byte-for-byte unchanged from 42-01; fallback retry activated purely in the wrapper-failure branch body

### Pending Todos

Phase 41 — Plans 41-01 + 41-02 + 41-03 all complete (DUAL-01, DUAL-02, DUAL-03, DUAL-04 all closed).
Phase 42 — Plan 42-01 complete (WRAP-01 closed) and Plan 42-02 complete (WRAP-02 closed: fallback retry
activated in `DriverEmissionHarness.emitWithWrappers`, `TastyEmitter.emitAll` wrapper-detection dispatcher
wired, `GeneratorMain` Tasty+Both arms pass the `renderTypeAliasFallback`/`fileNameFor` closures,
`WrapperFallbackHarvestTest` 3-case suite green). Ready for Plan 42-03 (round-trip regression guard, WRAP-03).

1 pending todo (see `.planning/todos/pending/`): **Plan v4.0 — Kotlin + Scala compiler plugins, full API
surface**. Captured 2026-08-01 — user wants (post-v3.0 ship) a Kotlin compiler plugin hooking into kotlinc's
own pipeline (still routes through Dotty's `Driver.process()` for TASTy harvest — no from-scratch TASTy
writer), a proper Scala/Dotty `-Xplugin` compiler plugin replacing the current external-invocation harvest
technique, and full top-level API coverage (classes/data classes/sealed classes/objects/top-level
functions/properties) beyond today's extension-methods-only scope. Explicitly sequenced AFTER v3.0
completes — do not pause current phases for this.

### Blockers/Concerns

None. Phase 42 fully green through Plan 42-02: 411 → 414 plugin tests pass (+3 net new across 42-02;
0 regressions), scalafmtCheckAll clean, MilestoneGateTest 11/11 still green (default Source-mode behavior
verbatim; ≥2000 generated methods preserved), NoLegacyImportsFromTastyTest 4/4 still green (Phase 39
boundary preserved — the typeAliasFallback content arrives at tasty/* only as a String via callback
closure, never a legacy import), v2.5 STATE-01..07 invariant preserved. `emitWithWrappers` signature
remained byte-for-byte unchanged from the Plan 42-01 lock — only the wrapper-failure branch body changed.
The known milestone diagnostic noise (UByte/UShort/ULong cyclic-reference Driver-infrastructure Throwables
against the real kotlin-stdlib jar) is now confirmed to correctly short-circuit to
`Left(TastyEmissionFailed(driver infrastructure failure...))` before the fallback logic engages (Throwables
bypass the Diagnostic-based fallback grouping by design) — observed directly in `DualEmitWiringTest`
Tasty/Both-mode runs, which still pass on log-line assertions. TODO(Phase 44 PARITY-02) recorded: the
wrapper-dispatch mode's `Seq(Right(wrapperPath), Right(extensionPath))` unwrapping in `TastyEmitter.emitAll`
doubles tasty-side counts vs source-side in `DivergenceReport`; Phase 44 must adjust `DivergenceReport` to
count `CaptureResult`s rather than per-path `Right`s for parity comparison. The forked-JVM sbt-task case is
unaffected — `sbt show example/generateKotlinTastyArtifacts` returns hundreds of relocated artifacts.

## Performance Metrics

| Phase-Plan | Duration  | Tasks | Files | Tests Added | Completed             |
|-----------|-----------|-------|-------|-------------|-----------------------|
| 41-01     | 6m 54s    | 3     | 6     | 12          | 2026-05-06T09:10:49Z  |
| 41-02     | 8m 19s    | 3     | 6     | 16          | 2026-05-06T09:24:33Z  |
| 41-03     | 14m 17s   | 3     | 7     | 4           | 2026-05-06T09:44:24Z  |
| 42-01     | 15min     | 3     | 3     | 4           | 2026-08-01T09:07:06Z  |
| 42-02     | 11min     | 3     | 4     | 3           | 2026-08-01T09:33:45Z  |

## Session Continuity

Last session: 2026-08-01T07:35:32.561Z
`plan_complete`
Stopped at: Completed 42-02-PLAN.md (WRAP-02 closed; ready for Plan 42-03)
Resume file: None
