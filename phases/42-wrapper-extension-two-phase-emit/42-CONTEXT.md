# Phase 42: Wrapper-Extension Two-Phase Emit - Context

**Gathered:** 2026-05-06
**Status:** Ready for planning (HIGH-risk: wrapper-extension classpath ordering pitfall — Pitfall 8 from RESEARCH)

<domain>
## Phase Boundary

Port the v2.6 `legacy.CompileTestHarness.validateWithWrappers` two-pass mechanics (lines 143-370) to the harvest path so the new `tasty.DriverEmissionHarness` (Phase 40) supports wrapper-then-extension emission. Wrapper TASTy emits first, wrapper classpath (`tmpWrappersOut`) augments mid-run, extension TASTy emits second against augmented classpath. Add type-alias fallback path under harvest (mirrors legacy `WrapperGenerator.renderTypeAliasFallback`). Add Duration-relay round-trip regression guard via `tasty-query`.

In scope:
- WRAP-01: Two-phase Driver invocation in harvest path. New entry point `kotlininterop.tasty.DriverEmissionHarness.emitWithWrappers(...)` parallel to existing single-pass `emit(...)`. Both temp output dirs (`tmpWrappersOut`, `tmpExtOut`) preserved when `retainOutput=true`. Returns `Either[SkipReason, WrapperCaptureResult]` where `WrapperCaptureResult(wrapperPath: Path, extensionPath: Path)` carries both captures.
- WRAP-02: Type-alias fallback path. When wrapper compile-test fails for an inline class, harvest path retries with `WrapperGenerator.renderTypeAliasFallback(ic)` substitution (mirroring legacy lines 199-258). Resulting type-alias TASTy emits to `tmpWrappersOut` under capture mode. Failure-after-fallback → `SkipReason.WrapperCompileFailed` (existing case from legacy; harvest reuses).
- WRAP-03: Duration-relay round-trip regression guard. New test `DurationRelayTastyRoundTripTest`: emit Duration-relay TASTy via harvest path; load back via `ch.epfl.scala:tasty-query_3:1.8.0`; assert symbol resolution succeeds with NO cyclic-reference exception. Catches any return of the v1.1 Dotty classfile-reader cyclic-reference ICE that motivated the relay pattern.
- TastyEmitter.emitAll integration: when wrappers exist in the corpus, automatically dispatch to `emitWithWrappers`; otherwise stay on single-pass `emit`.
- DualEmitWiringTest extension: add 2 cases asserting wrapper emission count > 0 in Tasty + Both modes when wrappers present.

Out of scope:
- KCI mutate semantics bug fix (Phase 43 KCI-MUTATE-01; MUST land BEFORE Phase 44 parity gate)
- Full 5-jar parity coverage (Phase 44 PARITY-01..05)
- DropInJarUniversalityTest (Phase 44)
- IDE go-to-source on TASTy-only output (Phase 45)
- Cutover (default Source → Tasty) (Phase 45)
- Performance tuning of two-pass emit (post-cutover)
- Replacing `legacy.CompileTestHarness.validateWithWrappers` (kept for ≥2 release cycles per CUTOVER-03)

</domain>

<decisions>
## Implementation Decisions

### Two-phase entry-point: copy-fork (not refactor-extract-shared)

**Locked.** New `DriverEmissionHarness.emitWithWrappers(...)` method copy-derived from `legacy.CompileTestHarness.validateWithWrappers` (lines 143-370). Same justification as Phase 40 single-pass copy-fork: legacy retained ≥2 release cycles per CUTOVER-03; the two harnesses diverge under capture semantics; copy-duplication bounded (~250 LOC) and respects Phase 39 NoLegacyImportsFromTastyTest boundary cleanly.

### Capture shape: `WrapperCaptureResult(wrapperPath: Path, extensionPath: Path)`

**Locked.** New case class under `kotlininterop.tasty.WrapperCaptureResult`. Two-pass capture means TWO output dirs to retain (wrappers + extensions). Plain `Path` from single-pass `emit` insufficient. Return type: `Either[SkipReason, WrapperCaptureResult]`. Caller (TastyEmitter.emitAll) responsible for `Using.resource` cleanup of both paths.

### Type-alias fallback under harvest

**Locked.** When wrapper Driver invocation fails, harvest path retries with `WrapperGenerator.renderTypeAliasFallback(ic)` substituted for the failing wrapper file (mirrors legacy lines 199-258). NoLegacyImportsFromTastyTest boundary: `WrapperGenerator` lives at `kotlininterop.legacy.WrapperGenerator` — DriverEmissionHarness CANNOT import it directly. Resolution: extract `renderTypeAliasFallback` (and minimal supporting helpers if needed) to shared `kotlininterop.WrapperFallbackTemplate` object, OR pass the rendered type-alias content as a callback parameter from caller. Decision: callback parameter approach — `emitWithWrappers(..., typeAliasFallback: InlineClassInfo => String)` lets the caller (which can be in a non-tasty package) inject the fallback content. Avoids any shared-layer extraction. The callback exists in `GeneratorMain` (orchestrator, in shared `kotlininterop.*`) where both legacy and tasty paths can be coordinated.

### Failure classification: TastyEmissionFailed for emit failures, WrapperCompileFailed for fallback exhaustion

**Locked.** Single-extension Driver failure under harvest → `SkipReason.TastyEmissionFailed(detail)` (Phase 40 case). Wrapper compile failure that exhausts type-alias fallback → `SkipReason.WrapperCompileFailed(className, detail)` (existing pre-Phase-42 case from legacy). Both classified as inherent. Preserves `avoidable_skip == 0` invariant on harvest path.

### tasty-query usage in WRAP-03

**Locked.** `ch.epfl.scala:tasty-query_3:1.8.0` was added to `% Test` scope in Phase 40 (TASTY-02). WRAP-03 test loads emitted Duration-relay TASTy via tasty-query's `Classpaths.fromPaths(...)` API, walks the package symbol tree, asserts at least one extension method symbol resolves WITHOUT throwing `CyclicReference`. Test is the regression guard for the v1.1 ICE pattern — fails the build if Duration relay reverts to direct emission.

### Duration-relay smoke scope

**Locked.** Test pattern in `plugin/src/test/scala/kotlininterop/tasty/DurationRelayTastyRoundTripTest.scala`:
1. Generate Duration-relay extension via existing `legacy.WrapperGenerator` (no Phase-42 changes to legacy)
2. Emit via harvest path (`DriverEmissionHarness.emit`, NOT `emitWithWrappers` — relay isn't a 2-pass case but exercises the same Duration classfile-encoding pitfall)
3. Load output via tasty-query
4. Assert: ≥1 method symbol resolves; no `CyclicReference` thrown
5. Cleanup via `PathUtil.deleteDirRecursive`

PLUS: a multi-relay smoke (Duration + UInt + ULong + UByte + UShort + Result[T] + NEL) covering all v2.6 relay-pattern variants — but as ONE munit test that walks each relay rather than 7 separate cases (test-execution time concern; Driver invocation is ~10s per test).

### Wrapper classpath augmentation: `tmpWrappersOut` ONLY (mirror legacy line 305)

**Locked.** Extension Driver invocation gets classpath = `effectiveCp + File.pathSeparator + tmpWrappersOut.toString` (legacy line 305 verbatim). Captures of wrapper TASTy go into `tmpWrappersOut`; extension reads them via classpath augmentation. CRITICAL: Pitfall 8 from RESEARCH — wrapper classpath MUST be appended (not prepended) to avoid shadowing scala3 stdlib classes that wrappers depend on.

### Single-pass dispatcher in TastyEmitter.emitAll

**Locked.** `TastyEmitter.emitAll(files, classpath, outputRoot)` signature (Phase 41) gains internal dispatch:
- if `files` contains wrapper sources (detected via filename heuristic from `WrapperGenerator.WrapperFileSuffix` or content scan for `extension (self: ...)` plus `opaque type` declarations) → call `emitWithWrappers` for that subset
- else → call existing `emit` per file

Files-input partitioning logic encapsulated inside TastyEmitter; GeneratorMain caller doesn't need to know the difference.

### Test count target

**Locked.** Per kettle generous-coverage rule:
- WRAP-01: 4 emitWithWrappers cases (positive 2-pass capture, retain=true preserves both dirs, retain=false deletes both, classpath augmentation honored) in `DriverEmissionHarnessWrappersTest`
- WRAP-02: 3 type-alias fallback cases (fallback fires on wrapper compile fail, type-alias TASTy emits, exhaustion → WrapperCompileFailed)
- WRAP-03: 1 Duration-relay round-trip + 1 multi-relay smoke (counts as 2 munit cases)
- DualEmitWiringTest extension: 2 new cases for wrapper presence in Tasty + Both modes

Net: ~10 new munit cases.

</decisions>

<code_context>
## Existing Code Insights

### Reference template — legacy.CompileTestHarness.validateWithWrappers (lines 143-370)

- Line 158-161: 4 temp dirs created
- Line 167-186: wrapper sources written + first Driver.process invocation
- Line 199-258: wrapper compile-error fallback path (type-alias substitution + retry)
- Line 294-310: extension sources written + classpath augmentation + second Driver.process
- Line 305: critical line — `effectiveCp + File.pathSeparator + tmpWrappersOut.toString` augmentation
- Line 367-370: cleanup (deleted under retainOutput=false; preserved under retainOutput=true in harvest fork)

### WrapperGenerator.renderTypeAliasFallback (legacy)

- `kotlininterop.legacy.WrapperGenerator.renderTypeAliasFallback(ic: InlineClassInfo): String` — produces type-alias substitute when opaque-type wrapper fails to compile (v1.1 Type alias fallback decision from PROJECT.md)
- DriverEmissionHarness CANNOT import `WrapperGenerator` directly (NoLegacyImportsFromTastyTest). Resolution: callback-injected from GeneratorMain (which can import both packages)

### tasty-query 1.8.0 API (already on Test classpath from Phase 40 TASTY-02)

- `ch.epfl.scala.tasty.query.Classpaths` — entry point for loading TASTy from filesystem paths
- `ch.epfl.scala.tasty.query.Contexts` — context for symbol resolution
- WRAP-03 uses `Classpaths.fromPaths(List(extensionPath))` + walks `Symbol` tree asserting resolution

### Phase 41 emitMode + dispatcher integration

- `TastyEmitter.emitAll(files: Map[String, String], classpath: String, outputRoot: Path): Seq[Either[SkipReason, Path]]` (Phase 41)
- Phase 42 widens internal dispatch but keeps signature stable; Phase 41 callers (GeneratorMain Tasty/Both arms) do not change

### NoLegacyImportsFromTastyTest boundary preservation

- Critical for Phase 42: `tasty.DriverEmissionHarness.emitWithWrappers` adds significant new code under tasty/ — every line must be checked for `import kotlininterop.legacy` substring. Type-alias fallback callback is the cleanest boundary preservation.

### Duration relay specifics

- `runtime/src/main/scala/kotlin/time/DurationSyntax.scala` — hand-written runtime relay (v2.2 DUR-01..05)
- Generator-side relay file rendered by WrapperGenerator
- v1.1 ICE root cause: `kotlin.time.Duration.class` triggers fatal Scala 3 classfile-reader error when scanned

</code_context>

<canonical_refs>
## Canonical References

### Phase 38..41 prior locks
- `.planning/phases/40-tastyemitter-skeleton-driveremissionharness/40-CONTEXT.md` — DriverEmissionHarness contract
- `.planning/phases/41-dual-emit-wiring-in-generatormain/41-CONTEXT.md` — TastyEmitter.emitAll signature
- `.planning/phases/41-dual-emit-wiring-in-generatormain/41-02-SUMMARY.md` — TastyEmitter orchestrator behavior

### Source-of-truth files
- `plugin/src/main/scala/kotlininterop/legacy/CompileTestHarness.scala:143-370` — validateWithWrappers (port template)
- `plugin/src/main/scala/kotlininterop/tasty/DriverEmissionHarness.scala` — single-pass capture entry (Phase 40)
- `plugin/src/main/scala/kotlininterop/tasty/TastyEmitter.scala` — orchestrator (Phase 41)
- `plugin/src/main/scala/kotlininterop/legacy/WrapperGenerator.scala` — `renderTypeAliasFallback` source
- `plugin/src/main/scala/kotlininterop/SkipReason.scala` — TastyEmissionFailed + WrapperCompileFailed cases
- `runtime/src/main/scala/kotlin/time/DurationSyntax.scala` — Duration relay impl

### Project invariants
- `.planning/PROJECT.md` v1.1 "Relay pattern for conflicting classes" decision
- `.planning/PROJECT.md` Active scope — `avoidable_skip == 0` invariant
- `plugin/src/test/scala/kotlininterop/NoLegacyImportsFromTastyTest.scala` — build-time boundary

</canonical_refs>

<specifics>
## Specific Ideas

3 plans suggested:
- Plan 42-01: `emitWithWrappers` two-pass entry-point + WrapperCaptureResult (WRAP-01) — copy-fork from validateWithWrappers + capture semantics
- Plan 42-02: Type-alias fallback callback injection + GeneratorMain wiring (WRAP-02) — fallback content rendered by legacy.WrapperGenerator, passed as callback into harvest path
- Plan 42-03: Duration-relay round-trip + multi-relay smoke (WRAP-03) + DualEmitWiringTest extension — tasty-query integration

Pre-commit gate: `sbt scalafmtCheckAll` + `sbt plugin/test` 407+ green + MilestoneGateTest 12/12 + NoLegacyImportsFromTastyTest 4/4 + new ~10 cases all green.

</specifics>

<deferred>
## Deferred Ideas

- KCI mutate semantics bug — Phase 43 (must close before parity gate)
- Full 5-jar parity coverage — Phase 44
- DropInJarUniversalityTest — Phase 44
- IDE go-to-source verification — Phase 45
- Cutover (default → Tasty) — Phase 45
- Eventual deletion of validateWithWrappers — v3.2+

</deferred>
