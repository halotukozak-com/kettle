# Roadmap: Kettle

## Milestones

- ✅ **v1.0 Universal Generator** — Phases 1-3 (shipped 2026-04-10)
- ✅ **v1.1 Inline Classes** — Phases 4-7 + 5.1 (shipped 2026-04-11)
- ✅ **v2.0 Extended Coverage** — Phases 8-10 (shipped 2026-04-12)
- ✅ **v2.1 Skip Reasons → Zero** — Phases 11-15 (shipped 2026-04-19)
- ✅ **v2.2 Operator Symbols + Arrow Parity** — Phases 16-20 (shipped 2026-04-22)
- ✅ **v2.3 Conversion Refactor + ULR Relay** — Phases 21-24 (shipped 2026-04-27)
- ✅ **v2.4 Code Quality & Cleanup** — Phases 25-28 (shipped 2026-04-28)
- ✅ **v2.5 Empty Skip Reason** — Phases 29-34 (shipped 2026-04-30)
- ✅ **v2.6 Coverage Expansion + Function3+ Bridge** — Phases 35-37 (shipped 2026-05-04)
- 🚧 **v3.0 TASTy Generation** — Phases 38-45 (in progress)

## Phases

### Phase 38: Driver-Harvest Spike + Scope Reframe Lock

**Goal:** Manual end-to-end proof that `dotty.tools.dotc.Driver.process()` produces a `.class + .tasty` pair from at least one generated extension on at least one v2.6 production jar; consuming the output via sbt `unmanagedClasspath` works in `example`; IntelliJ + Metals can navigate generated extensions from TASTy-only output. **HIGH-RESEARCH — milestone go/no-go gate.** If Phase 38 cannot produce a working Driver-harvest end-to-end on at least one of the 5 production jars, the v3.0 milestone re-scopes (potentially abandons direct harvest in favor of staying source-emission-only and revisiting in v3.x).

**Depends on:** Nothing (first v3.0 phase; informs every subsequent phase)

**Requirements:** SPIKE-01, SPIKE-02, SPIKE-03, SPIKE-04

**Success Criteria** (what must be TRUE):
  1. `Driver.process(["-d", spike-out, sourceFile])` writes a `.class + .tasty` pair (matching UUIDs) for ONE generated extension to `spike-out/`
  2. `spike-out/` wired as `unmanagedClasspath` in `example` resolves `import kotlin.interop.*` and runs at example/test runtime end-to-end
  3. Driver-harvest produces TASTy + classfile pair across the full 5-jar ≥2000-method surface without ICE / OOM / deadlock — phase passes if any jar succeeds end-to-end; gaps documented for subsequent phases
  4. IntelliJ Scala plugin + Metals navigate generated extensions from TASTy-only output (no `.scala` source on classpath)
  5. Phase 38 verdict committed: GO (proceed to Phase 39) or NO-GO (re-scope milestone)

**Plans:** 2/2 plans complete

### Phase 39: Module Split + Package Marker

**Goal:** Mechanical refactor — move existing source-emission machinery to `kotlininterop.legacy.*` package, create empty `kotlininterop.tasty.*` skeleton, install lint test that prevents `tasty.*` from depending on `legacy.*` directly. Pure package-name change; content unchanged; all v2.6 tests still pass.

**Depends on:** Phase 38 (don't reorganize until spike proves the architectural premise)

**Requirements:** LEGACY-01, LEGACY-02, LEGACY-03

**Success Criteria** (what must be TRUE):
  1. `CodeGenerator.scala`, `WrapperGenerator.scala`, `CompileTestHarness.scala` (and code-emission-only helpers) live under `package kotlininterop.legacy`; content otherwise unchanged
  2. `kotlininterop.tasty.*` package skeleton exists with placeholder `TastyEmitter.scala` (no-op stub)
  3. `NoLegacyImportsFromTastyTest` lint test fails the build if any file under `kotlininterop.tasty.*` imports from `kotlininterop.legacy.*` directly; both paths consume shared `Model` / `MetadataReader` / `TypeMapper` / `BytecodeVerifier` / `InlineDecompiler` / `SkipReason`
  4. All v2.6 tests pass unchanged: 1266 total, 5-jar `MilestoneGateTest` green, ≥2000 generated methods, 0 compile errors

**Plans:** 1/1 plans complete

Plans:
- [ ] 39-01-PLAN.md — LEGACY-01..03: move 5 emission classes to kotlininterop.legacy, create kotlininterop.tasty.TastyEmitter placeholder, add NoLegacyImportsFromTastyTest lint

### Phase 40: TastyEmitter Skeleton + DriverEmissionHarness

**Goal:** Stand up the new emission path's infrastructure: explicit dependency on `tasty-core_3:3.8.3`, test-only `tasty-query_3:1.8.0`, refactor `legacy.CompileTestHarness` into new `tasty.DriverEmissionHarness` that captures Driver's `.tasty + .class` output instead of deleting it, and add a `SkipReason.TastyEmissionFailed` parallel to existing `CompileTestFailure`.

**Depends on:** Phase 39 (legacy/tasty package boundary in place before adding new code)

**Requirements:** TASTY-01, TASTY-02, TASTY-03, TASTY-04

**Success Criteria** (what must be TRUE):
  1. `tasty-core_3:3.8.3` declared explicitly in `plugin` dependencies; `TastyHeaderUnpickler` / `TastyFormat` reachable in tests
  2. `ch.epfl.scala:tasty-query_3:1.8.0 % Test` declared in `plugin` for round-trip TASTy structural validation
  3. `kotlininterop.tasty.DriverEmissionHarness` exists, derived from `legacy.CompileTestHarness`; flag controls whether the output dir is retained (capture) or deleted (legacy semantics); legacy harness keeps its delete-on-success semantics
  4. `SkipReason.TastyEmissionFailed` case present and classified as inherent (TASTy emit failure = the generated def is invalid); `avoidable_skip == 0` invariant on legacy path preserved

**Plans:** 2/2 plans complete

Plans:
- [x] 40-01-PLAN.md — TASTY-01 + TASTY-02 + TASTY-04: tasty-core to Compile + tasty-query Test + SkipReason.TastyEmissionFailed + extract PathUtil.deleteDirRecursive shared
- [ ] 40-02-PLAN.md — TASTY-03: kotlininterop.tasty.DriverEmissionHarness copy-fork with retainOutput flag returning Either[SkipReason, Path] + 7-case smoke suite

### Phase 41: Dual-Emit Wiring in GeneratorMain

**Goal:** Wire both emission paths into `GeneratorMain` post-verification, expose `kotlinInteropEmitMode=Source|Tasty|Both` toggle (default `Source` until Phase 45 cutover), publish a parallel sbt task `generateKotlinTastyArtifacts` feeding `Compile / unmanagedClasspath`. `Both` mode runs both pipelines and logs (non-gating) divergence for cutover-criterion measurement.

**Depends on:** Phase 40 (DriverEmissionHarness + TastyEmissionFailed skip in place)

**Requirements:** DUAL-01, DUAL-02, DUAL-03, DUAL-04

**Success Criteria** (what must be TRUE):
  1. `GeneratorMain` orchestrator branches at Step 7 (post-verification) → Step 8 (emission); both legacy source path and new TASTy path consume the same verified `KotlinExtensionFunction` corpus
  2. `kotlinInteropEmitMode=Source|Tasty|Both` system-property toggle works; default `Source`
  3. New sbt task `generateKotlinTastyArtifacts` parallel to `generateKotlinExtensions`; output wired into `Compile / unmanagedClasspath`; zinc cache scoped per task
  4. `Both` mode runs both pipelines in one generator invocation; emission counts + skip reasons compared at end-of-run; categorical divergence logged (informational)

**Plans:** 3/3 plans complete

Plans:
- [x] 41-01-PLAN.md — DUAL-02: SourceWriter extraction + EmitMode enum + sys.props read at GeneratorMain entry
- [x] 41-02-PLAN.md — DUAL-01 + DUAL-04: TastyEmitter.emitAll orchestrator + GeneratorMain emitMode branch + DivergenceReport [KETTLE-DUAL-EMIT] summary
- [ ] 41-03-PLAN.md — DUAL-03: generateKotlinTastyArtifacts sbt task + Compile/unmanagedClasspath wiring + relocateCaptures + smoke test

### Phase 42: Wrapper-Extension Two-Phase Emit

**Goal:** Port the v2.6 wrapper-then-extension two-pass mechanics from `legacy.CompileTestHarness.validateWithWrappers` to the harvest path so wrapper TASTy emits first, wrapper classpath augments mid-run, and extension TASTy emits second against the augmented classpath. Add the type-alias fallback path under harvest and a Duration-relay round-trip regression guard via `tasty-query` to catch any return of the v1.1 Dotty classfile-reader cyclic-reference ICE. **HIGH risk: wrapper-extension classpath ordering pitfall (Pitfall 8).**

**Depends on:** Phase 41 (dual-emit infrastructure stable)

**Requirements:** WRAP-01, WRAP-02, WRAP-03

**Success Criteria** (what must be TRUE):
  1. Two-phase Driver invocation in harvest path: wrapper TASTy emitted first; wrapper classpath augmented; extension TASTy emitted second
  2. Type-alias fallback path under harvest: when wrapper compile-test fails, type-alias fallback fires; resulting type-alias TASTy emits
  3. Duration-relay round-trip: emit Duration-relay TASTy via harvest; load back via `tasty-query`; assert no cyclic-reference exception
  4. All v2.6 tests pass against both paths; Duration / UInt / ULong / UByte / UShort relays + Result[T] generic opaque + NEL wrapper compile and emit on the harvest path

**Plans:** 1/3 plans executed

Plans:
- [x] 42-01-PLAN.md — WRAP-01: emitWithWrappers two-phase entry-point + WrapperCaptureResult; copy-fork from legacy.validateWithWrappers lines 143-370 with capture-vs-delete swap; Pitfall 8 APPEND order
- [ ] 42-02-PLAN.md — WRAP-02: type-alias fallback retry in emitWithWrappers + TastyEmitter.emitAll wrapper-detection dispatcher + GeneratorMain renderTypeAliasFallback callback wiring (boundary preserved via callback closure)
- [ ] 42-03-PLAN.md — WRAP-03: DurationRelayTastyRoundTripTest (tasty-query round-trip + multi-relay smoke walking 7 v2.6 relay variants) + DualEmitWiringTest extended 5→7 cases (wrapper-aware dispatch in Tasty + Both modes)

### Phase 43: KCI mutate semantics bug closure (pre-parity)

**Goal:** Close the v2.6 KCI-FOLLOWUP `mutate` semantics bug — `InlineDecompiler` currently loses the `apply(mutator)` chain step, so the generated body is `self.builder.build` instead of `builder().apply(mutator).build()`. Must close BEFORE the TASTy parity gate (Phase 44) — otherwise the bug becomes invisible in pickled bytes and any regression hides until runtime.

**Depends on:** Phase 42 (harvest path proven on wrappers)

**Requirements:** KCI-MUTATE-01

**Success Criteria** (what must be TRUE):
  1. `InlineDecompiler` correctly preserves the `apply(mutator)` chain step so `mutate` body is `self.builder().apply(mutator).build()` (or semantically-equivalent) instead of `self.builder.build`
  2. New munit test asserts `PersistentList.mutate { b => b.add(...) }` actually mutates (caller's mutator IS invoked); existing `KotlinKciSmokeTest` mutate cases still pass
  3. Bug fix lands on legacy source-emission path AND verified against TASTy path via `Both` mode; both paths produce the same corrected body shape
  4. PROJECT.md OOS entry for KCI-FOLLOWUP marked "partial closure: mutate semantics fixed in v3.0 KCI-MUTATE-01"

**Plans:** TBD

### Phase 44: TASTy-Path Parity Coverage on 5 Jars + Drop-in-Jar Universality

**Goal:** The load-bearing milestone phase. Run dual-emit (`Both` mode) across all 5 v2.6 production jars; assert TASTy emit count ≥ source emit count ≥ 2000; 0 categorical skip-reason divergence; tasty-query round-trip succeeds on all inline-body-decompiled methods; all v2.6 munit suites pass against TASTy output. Add `DropInJarUniversalityTest` proving the v1.0 universality invariant — any Kotlin jar dropped into `plugin/src/test/resources/test-jars/` runs through the full TASTy harvest pipeline without code changes. **HIGH risk: full 5-jar parity is the load-bearing phase; GENERIC-01 universality test surface lands here.**

**Depends on:** Phase 43 (KCI mutate semantics bug closed before parity gate)

**Requirements:** PARITY-01, PARITY-02, PARITY-03, PARITY-04, PARITY-05, GENERIC-01, GENERIC-02

**Success Criteria** (what must be TRUE):
  1. Dual-emit `Both` mode runs across all 5 v2.6 production jars; both pipelines produce ≥2000 generated methods; TASTy emit count ≥ source emit count
  2. Per-skip-reason categorization matches across pipelines: 0 categorical divergence; v2.5 `avoidable_skip == 0` invariant preserved on both paths
  3. `tasty-query` round-trip validation succeeds on all inline-body-decompiled methods (sumOf, takeIf/let/run/with, mutate, FunctionN bridges)
  4. All v2.6 munit suites pass against TASTy output: `KotlinFunction2BridgeTest`, `KotlinFunction3BridgeTest`, `KotlinKciSmokeTest`, `DurationSyntaxTest`, `ULongRangeRelayTest`, `ArrowExtendedTest`, `KtorArrowDemo`. 1266+ tests green; 0 regressions
  5. `plugin/src/test/resources/test-jars/` directory + `DropInJarUniversalityTest` exists; test scans directory for `*.jar`, runs full TASTy harvest pipeline against each, asserts (a) no throw, (b) ≥1 extension method emits, (c) per-jar avoidable_skip == 0 OR justified categorized failure. Empty directory is no-op pass
  6. README / contributing doc snippet documents the drop-in-jar test surface

**Plans:** TBD

### Phase 45: IDE Verification + Cutover + Ship

**Goal:** Persist synthesized `.scala` files alongside `.tasty + .class` so IntelliJ + Metals can navigate go-to-source from TASTy output (always-on; cost ≈ 0). Confirm `example/test` runs unchanged on TASTy-only output. Flip `kotlinInteropEmitMode` default `Source` → `Tasty`. Land new `GATE-07` for TASTy parity. Pin sunset timeline: legacy source-emission path retained for ≥2 release cycles after v3.0 ship; never deleted in v3.0 itself. Ship v3.0.

**Depends on:** Phase 44 (parity proven on all 5 jars before cutover)

**Requirements:** IDE-01, IDE-02, CUTOVER-01, CUTOVER-02, CUTOVER-03

**Success Criteria** (what must be TRUE):
  1. Synthesized `.scala` files persisted alongside `.tasty + .class`; IntelliJ Scala plugin + Metals navigate go-to-source from TASTy artifacts (always-on)
  2. `example/test` runs unchanged on TASTy-only output (no `.scala` source on test classpath)
  3. `kotlinInteropEmitMode` default flipped from `Source` to `Tasty`; legacy source path still selectable via override
  4. New `GATE-07` in `MilestoneGateTest`: asserts TASTy emit count ≥ 2000, ≥ source emit count, 0 categorical divergence, 3 deterministic runs. Replaces / supplements GATE-03 for v3.0 scope
  5. Sunset timeline pinned in MILESTONES.md / CHANGELOG.md: legacy source-emission path retained for ≥2 release cycles after v3.0 ship; deletion candidate phase scheduled for v3.2 or later. Never deleted in v3.0 (per STATE.md)
  6. v3.0 ship gate: 3 deterministic `sbt plugin/test` runs; 0 compile errors on clean build of `example` against TASTy-only output; KotlinFunction2/3BridgeTest + KotlinKciSmokeTest + DurationSyntaxTest + KtorArrowDemo all pass against TASTy-only output; cutover criterion verified across all 5 jars

**Plans:** TBD

## Progress

**Execution Order:**
v3.0 phases execute in numeric order: 38 → 39 → 40 → 41 → 42 → 43 → 44 → 45.
Phase 38 is HIGH-RESEARCH milestone go/no-go gate; downstream phases predicated on Phase 38 GO verdict.

| Phase | Milestone | Plans Complete | Status | Completed |
|-------|-----------|----------------|--------|-----------|
| 1. Type Safety | v1.0 | 2/2 | Complete | 2026-04-09 |
| 2. Validation + Architecture | v1.0 | 2/2 | Complete | 2026-04-09 |
| 3. Universal Coverage | v1.0 | 2/2 | Complete | 2026-04-10 |
| 4. Detection + Registry | v1.1 | 2/2 | Complete | 2026-04-10 |
| 5. Wrapper Generation | v1.1 | 2/2 | Complete | 2026-04-10 |
| 5.1. Code Quality Review | v1.1 | 5/5 | Complete | 2026-04-11 |
| 6. Extension Generation | v1.1 | 2/2 | Complete | 2026-04-11 |
| 7. Coverage + Validation | v1.1 | 2/2 | Complete | 2026-04-11 |
| 8. Result<T> Support | v2.0 | 2/2 | Complete | 2026-04-12 |
| 9. Chained Call Decompilation | v2.0 | 2/2 | Complete | 2026-04-12 |
| 10. Comparison Conditional + Regression | v2.0 | 2/2 | Complete | 2026-04-12 |
| 11. Foundation | v2.1 | 4/4 | Complete | 2026-04-14 |
| 12. Type System Boxing | v2.1 | 1/1 | Complete | 2026-04-15 |
| 13. Facade Closure + Detection Wiring | v2.1 | 2/2 | Complete | 2026-04-15 |
| 14. InlineClassMangledMethod Proxy | v2.1 | 1/1 | Complete | 2026-04-18 |
| 15. Success Gate | v2.1 | 2/2 | Complete | 2026-04-18 |
| 16. Operator Symbol Verification | v2.2 | 1/1 | Complete | 2026-04-19 |
| 17. Duration Scala-side UX | v2.2 | 1/1 | Complete | 2026-04-19 |
| 18. Arrow NEL/NSet Wrapper Fix | v2.2 | 2/2 | Complete | 2026-04-19 |
| 19. ULong/UInt Range Receiver Extensions | v2.2 | 2/2 | Complete | 2026-04-19 |
| 19.1. Skip Reason Reduction | v2.2 | 4/4 | Complete | 2026-04-19 |
| 20. @volatile Refactor + Success Gate | v2.2 | 3/3 | Complete | 2026-04-22 |
| 21. Collection Givens Removal | v2.3 | 1/1 | Complete | 2026-04-27 |
| 22. KotlinScalaConversion Typeclass | v2.3 | 2/2 | Complete | 2026-04-27 |
| 23. ULR Relay Emission | v2.3 | 2/2 | Complete | 2026-04-27 |
| 24. v2.3 Success Gate | v2.3 | 1/1 | Complete | 2026-04-27 |
| 25. TypeMapper classNameMap Rule | v2.4 | 1/1 | Complete | 2026-04-27 |
| 26. Boxing Ceremony Removal | v2.4 | 1/1 | Complete | 2026-04-28 |
| 27. Using.resource Refactor | v2.4 | 1/1 | Complete | 2026-04-28 |
| 28. v2.4 Success Gate | v2.4 | 1/1 | Complete | 2026-04-28 |
| 29. WrapperGenerator Relay Extension | v2.5 | 6/6 | Complete | 2026-04-29 |
| 30. Runtime Array Shims | v2.5 | 2/2 | Complete | 2026-04-29 |
| 31. Null-Aware With-Args Extensions | v2.5 | 3/3 | Complete | 2026-04-29 |
| 32. Inline Body Decomp Expansion | v2.5 | 3/3 | Complete | 2026-04-29 |
| 33. Function2 Bridge | v2.5 | 2/2 | Complete | 2026-04-29 |
| 34. v2.5 Success Gate | v2.5 | 1/1 | Complete | 2026-04-29 |
| 35. Function3+ Bridge | v2.6 | 2/2 | Complete | 2026-05-04 |
| 36. kotlinx-collections-immutable Integration | v2.6 | 2/2 | Complete | 2026-05-04 |
| 37. v2.6 Success Gate | v2.6 | 1/1 | Complete | 2026-05-04 |
| 38. Driver-Harvest Spike + Scope Reframe Lock | v3.0 | Complete    | 2026-05-05 | - |
| 39. Module Split + Package Marker | 1/1 | Complete    | 2026-05-05 | - |
| 40. TastyEmitter Skeleton + DriverEmissionHarness | 2/2 | Complete    | 2026-05-05 | - |
| 41. Dual-Emit Wiring in GeneratorMain | 3/3 | Complete    | 2026-05-06 | - |
| 42. Wrapper-Extension Two-Phase Emit | 1/3 | In Progress | 2026-08-01 | - |
| 43. KCI mutate semantics bug closure | v3.0 | 0/? | Not started | - |
| 44. TASTy-Path Parity Coverage on 5 Jars + Drop-in-Jar Universality | v3.0 | 0/? | Not started | - |
| 45. IDE Verification + Cutover + Ship | v3.0 | 0/? | Not started | - |
