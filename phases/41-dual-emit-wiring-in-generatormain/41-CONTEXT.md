# Phase 41: Dual-Emit Wiring in GeneratorMain - Context

**Gathered:** 2026-05-05
**Status:** Ready for planning (MEDIUM-risk wiring phase — 4 reqs DUAL-01..04)

<domain>
## Phase Boundary

Wire the new TASTy emission path into `GeneratorMain` so both pipelines (legacy source-emission + Phase-40 DriverEmissionHarness) consume the same verified `KotlinExtensionFunction` corpus. Expose `kotlinInteropEmitMode=Source|Tasty|Both` system-property toggle (default `Source`). Add new sbt task `generateKotlinTastyArtifacts` parallel to existing `generateKotlinExtensions`; output → `Compile / unmanagedClasspath` so the `example` project can resolve TASTy-only artifacts. `Both` mode runs both pipelines in a single generator invocation and logs categorical divergence (informational, NOT gating — Phase 45 cutover criterion uses these logs).

In scope:
- DUAL-01: Branch `GeneratorMain` post-verification (after Step 5b compile-test validation) into a fork that consumes `verified` corpus into TWO emission outcomes — legacy file-write path and TASTy-harvest path. The fork is a function of `emitMode`. Existing Steps 5–8 (legacy emission + post-processing) become the `emitMode == Source` arm; new sibling arm calls `kotlininterop.tasty.DriverEmissionHarness` per extension and aggregates `Either[SkipReason, Path]` results.
- DUAL-02: Read `sys.props.getOrElse("kotlinInteropEmitMode", "Source")` once at `GeneratorMain.run` entry; parse to a `EmitMode` enum (`Source | Tasty | Both`). Invalid values → log warning + fall back to `Source` (do NOT fail the build — preserves backward compatibility for callers passing typos).
- DUAL-03: Add sbt `taskKey` `generateKotlinTastyArtifacts` (Seq[File] return — list of `.tasty + .class` files captured). Wire `Compile / unmanagedClasspath += generateKotlinTastyArtifacts.value`. zinc cache scoped per task (sbt's default per-task caching honors this — no manual `Compile / managedClasspath` plumbing needed, just keep the task definition and `unmanagedClasspath +=` separate).
- DUAL-04: When `emitMode == Both`, run BOTH pipelines sequentially in one invocation. At end-of-run, compute: source-emission count, tasty-emission count, source-skip-reason histogram, tasty-skip-reason histogram. Log a single end-of-run divergence summary table. NOT a gate; categorical divergence ≠ build failure in this phase. Phase 45 owns the gating criterion.
- One smoke test: invoke `GeneratorMain` programmatically (the way `MilestoneGateTest` does today) with `kotlinInteropEmitMode=Both` set on a single jar; assert: (a) source files are written (existing assertion holds); (b) at least one captured TASTy directory exists post-run; (c) divergence summary appears in stderr/stdout.

Out of scope:
- Wrapper-extension two-phase emit under TASTy capture (Phase 42 WRAP-01..03)
- KCI mutate semantics bug fix (Phase 43)
- Cutover gate / divergence becoming gating (Phase 45)
- IDE smoke (Phase 45 IDE-01..02)
- Eventual deletion of legacy emission path — v3.2+ per CUTOVER-03
- Tasty-query round-trip parity tests (Phase 44 PARITY-04)
- Modifying `kotlininterop.tasty.TastyEmitter.scala` placeholder; Phase 41 uses `DriverEmissionHarness` directly. Substantive `TastyEmitter` API may not even land in v3.0 (the Driver harness IS the emitter).

</domain>

<decisions>
## Implementation Decisions

### EmitMode encoding: enum + system-property single-read

**Locked.** New `kotlininterop.tasty.EmitMode` (under `tasty.*` package — both pipelines reference it; lives in tasty-package because the legacy path treats `Source` mode as default and the toggle exists FOR the new path). Enum: `case Source, Tasty, Both`. Single read at GeneratorMain entry; passed downstream as parameter. NO global mutable state (preserves v2.5 STATE-01..07 invariant).

### Branch point: AFTER Step 5b (compile-test validation), BEFORE Step 5 file-write

**Locked.** Re-reading GeneratorMain: actual structure is Step 5 (Generate code as strings) → Step 5b (Compile-test validation = `validate(...)` call to legacy.CompileTestHarness on rendered package files) → Step 6/7/7b/7c (data classes, sealed classes, relay files) → Step 8 (auto-import convenience). The "verified KotlinExtensionFunction corpus" referenced by ROADMAP success-criterion #1 = the post-Step-5b filtered corpus. Branch sits between the legacy file-write (currently inside Step 5) and the TASTy-emit (new sibling). Decision: extract the legacy file-write into `legacy.SourceWriter.writeAll(...)` (or equivalent extracted helper) so the branch is `match emitMode { case Source => legacy.SourceWriter.writeAll(verified); case Tasty => tasty.TastyEmitter.emitAll(verified); case Both => legacy.SourceWriter.writeAll(verified); tasty.TastyEmitter.emitAll(verified); compareDivergence(...) }`.

### TastyEmitter.emitAll signature

**Locked.** Phase 39 created `kotlininterop.tasty.TastyEmitter` as an empty placeholder. Phase 41 fills it with a thin orchestrator: `def emitAll(verified: Seq[VerifiedExtension], outputRoot: Path): Seq[Either[SkipReason, Path]]`. Internally calls `DriverEmissionHarness` (from Phase 40) per package-grouped chunk of extensions, aggregating per-extension results. NO direct Driver invocation here — DriverEmissionHarness owns the harness mechanics; TastyEmitter is the orchestrator that knows how to chunk + accumulate.

### sbt task wiring: separate task, not flag-conditional

**Locked.** New task `generateKotlinTastyArtifacts` is a SEPARATE sbt taskKey from `generateKotlinExtensions`. Both can run in one build; the latter returns `Seq[File]` of `.scala` files (existing behavior), the former returns `Seq[File]` of `.tasty + .class` artifact paths. `Compile / unmanagedClasspath += generateKotlinTastyArtifacts.value` exposes TASTy artifacts to downstream `Compile`. `Compile / sourceGenerators += generateKotlinExtensions.taskValue` retains existing wiring. Both run; consumers of the example project see both worlds.

### Divergence logging: end-of-run summary table

**Locked.** `Both` mode appends to a `divergenceReport: StringBuilder` during emit; at end-of-run, prints a single fenced summary:
```
[KETTLE-DUAL-EMIT] divergence-report (informational, non-gating):
  source-emit-count: N
  tasty-emit-count: M
  delta: N - M
  source-skip-categories: { ... }
  tasty-skip-categories: { ... }
  categorical-divergence: K reasons differ between paths
```
Phase 45 cutover criterion reads this; here it's purely observational. Format frozen (Phase 45 will grep these lines).

### Default mode: Source (unchanged user-facing behavior)

**Locked.** Until Phase 45 flips the default, `kotlinInteropEmitMode` unset → `Source`. Existing `MilestoneGateTest` passes unchanged because `Source` mode = current behavior verbatim.

### Sequential, not parallel, in Both mode

**Locked.** Both modes run sequentially in one generator invocation: legacy first, then TASTy. Reason: shared resources (`MetadataReader` cache, `CodeGenerator` state, etc.) are not (yet) thread-safe across parallel emit pipelines. Performance cost is acceptable for divergence-logging mode; cutover (Phase 45) flips to TASTy-only and the question becomes moot.

### Invalid emitMode handling: warn + fallback

**Locked.** `kotlinInteropEmitMode=Banana` → log `WARN [kettle] unknown kotlinInteropEmitMode='Banana', falling back to Source` to stderr, proceed in `Source` mode. NO exception; preserves backward compatibility.

### Smoke test scope: 4-5 cases per kettle generous-coverage rule

**Locked.** `plugin/src/test/scala/kotlininterop/DualEmitWiringTest.scala`:
1. Default (no system-property set) → Source mode, source files written, no TASTy capture dir
2. `emitMode=Source` explicit → same as default
3. `emitMode=Tasty` → no .scala files written; ≥1 captured `.tasty + .class` pair under outputRoot
4. `emitMode=Both` → BOTH .scala files AND ≥1 captured TASTy pair; divergence summary appears in captured logs
5. `emitMode=Banana` (invalid) → falls back to Source; warning line emitted to stderr

Plus: a smoke pass for the new sbt task (run `sbt 'plugin/clean' 'plugin/generateKotlinTastyArtifacts'` in a CI-friendly subset; assert task returns non-empty `Seq[File]`).

</decisions>

<code_context>
## Existing Code Insights

### GeneratorMain structure (8 logical steps)

`plugin/src/main/scala/kotlininterop/GeneratorMain.scala` — Steps 1 (read metadata) → 1.5 (register inline classes) → 1.7 (wrapper files) → 2 (verify bytecode) → 3 (decompile) → 4 (filter to verified) → 4b (hand-template inline) → 5 (generate code strings + write .scala files) → 5b (compile-test) → 6 (data class extractors) → 7 (sealed mirrors) → 7b (relay files) → 7c (operator relay files) → 8 (auto-import convenience). Step 5 currently mixes "render strings" and "write .scala files"; the file-write portion needs extraction into `legacy.SourceWriter` so the branch is clean.

### sbt task pattern (build.sbt:83-141)

- Line 83: `val generateKotlinExtensions = taskKey[Seq[File]]("Generate Scala extension methods from Kotlin jars")`
- Line 103: `generateKotlinExtensions := { ... }` definition (forks JVM, runs `kotlininterop.GeneratorMain`)
- Line 141: `Compile / sourceGenerators += generateKotlinExtensions.taskValue` (wires output as source generator)
- New parallel task: `val generateKotlinTastyArtifacts = taskKey[Seq[File]](...)` + `:=` body that runs same JVM with `-DkotlinInteropEmitMode=Tasty -DoutputRoot=...` + `Compile / unmanagedClasspath += generateKotlinTastyArtifacts.value`
- No new sbt plugins needed; no version overrides

### Phase 40 deliverables ready to consume

- `kotlininterop.tasty.DriverEmissionHarness` — `Either[SkipReason, Path]` capture-mode harness
- `kotlininterop.tasty.TastyEmitter` — empty placeholder, fill with `emitAll(...)` orchestrator
- `kotlininterop.SkipReason.TastyEmissionFailed` — failure categorization
- `kotlininterop.PathUtil` — shared cleanup utility

### Phase 39 boundary still enforced

- `NoLegacyImportsFromTastyTest` lint runs each test cycle. New `tasty.TastyEmitter.emitAll` and `tasty.EmitMode` must NOT import from `kotlininterop.legacy.*`. Use shared layer (Model, MetadataReader, SkipReason) only. Branch coordination lives in `GeneratorMain` (in shared `kotlininterop.*`), which CAN import both.

### MilestoneGateTest invariants to preserve

- 11/11 cases must remain green
- GATE-03 ≥2000 generated methods (legacy source path; should be unchanged in `Source` mode)
- avoidable_skip == 0 across 5 production jars (legacy path invariant from v2.5)

</code_context>

<canonical_refs>
## Canonical References

### Phase 38..40 prior locks
- `.planning/phases/38-driver-harvest-spike/38-VERDICT.md` — GO premise
- `.planning/phases/39-module-split-+-package-marker/39-CONTEXT.md` — package boundary
- `.planning/phases/40-tastyemitter-skeleton-driveremissionharness/40-CONTEXT.md` — DriverEmissionHarness contract

### Source-of-truth files
- `plugin/src/main/scala/kotlininterop/GeneratorMain.scala` — orchestrator, Step 5 file-write target for extraction
- `build.sbt:83-141` — sbt task pattern reference
- `plugin/src/main/scala/kotlininterop/tasty/DriverEmissionHarness.scala` — capture-mode entry point
- `plugin/src/main/scala/kotlininterop/tasty/TastyEmitter.scala` — placeholder to fill

### Project invariants
- `.planning/PROJECT.md` — `avoidable_skip == 0` across 5 jars; v2.5 STATE-01..07 (no `@volatile var`)
- `plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala` — gate definitions

</canonical_refs>

<specifics>
## Specific Ideas

3 plans suggested:
- Plan 41-01: Extract `legacy.SourceWriter` from GeneratorMain Step 5; introduce `EmitMode` enum + sys.props read (DUAL-02 foundation)
- Plan 41-02: Fill `tasty.TastyEmitter.emitAll(...)` orchestrator + GeneratorMain branch + divergence logger (DUAL-01 + DUAL-04)
- Plan 41-03: New sbt task `generateKotlinTastyArtifacts` + `unmanagedClasspath` wiring + DualEmitWiringTest 5-case suite (DUAL-03)

Pre-commit gate: `sbt scalafmtCheckAll` + `sbt plugin/test` + `sbt plugin/Test/runMain example` smoke. MilestoneGateTest ≥2000 methods preserved in Source mode (default).

</specifics>

<deferred>
## Deferred Ideas

- Wrapper-extension two-phase emit under capture — Phase 42 WRAP-01..03
- Tasty-query round-trip parity on inline-decompiled methods — Phase 44 PARITY-04
- Cutover (flip default Source → Tasty) — Phase 45
- Divergence logging becomes gating — Phase 45
- IDE go-to-source on TASTy-only output — Phase 45 IDE-01..02
- Parallel emit (Source + Tasty concurrently) — v3.x post-cutover
- Eventual deletion of legacy emission path — v3.2+

</deferred>
