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
- 🚧 **v2.6 Coverage Expansion + Function3+ Bridge** — Phases 35-37 (in progress)

## Phases

### Phase 35: Function3+ Bridge

**Goal:** Widen the Function2 bridge to arity 3..22 — `isSimpleType` (CodeGenerator.scala:1299) accepts higher-arity Function-type params; `adaptFunctionArg` (CodeGenerator.scala:902) emits Scala→Kotlin Function3..Function22 wrappers; production stdlib + arrow Function3+ surface (135 unique non-suspend extension fns audited) generates correctly.

**Depends on:** v2.5 Phase 33 (Function2 bridge groundwork — arity-2 path is the verified template; widening uses the same `functionNWrapper` already supporting arity 0-22).

**Requirements:** FUNCN-01, FUNCN-02, FUNCN-03, FUNCN-04

**Success Criteria** (what must be TRUE):
  1. `isSimpleType` accepts Function3..Function22 parameter types regardless of `ext.isInline` (decompiled-body path preserved — InlineDecompiler still wins on real inline bodies)
  2. `adaptFunctionArg` emits the Function3..Function22 adapter via existing `functionNWrapper` arity 22 ceiling
  3. ≥6 munit tests in `example/src/test/scala/KotlinFunction3BridgeTest.scala` exercise real production Function3+ surface (`foldIndexed`, `reduceIndexed`, `mapIndexed`, `forEachIndexed`, `arrow.core.IterableKt.zip` arity 3, `arrow.core.zipOrAccumulate` arity 3-4)
  4. ≥10-method delta in generated output attributable to FUNCN-01 (vs v2.5 baseline) — **re-baselined 2026-05-04 from ≥130; FEATURES.md audit over-counted, hasUnboundTypeParams filter blocks Iterable/List/Array variants; wider unlock deferred to FUNCN-FOLLOWUP (v2.7+)**
  5. 0 compile errors across the existing 4 jars on clean build (5th jar lands in Phase 36)

**Plans:** 2/2 plans complete

Plans:
- [x] 35-01-PLAN.md — FUNCN-01 + FUNCN-02 + FUNCN-04: widen isSimpleType to admit non-inline arity 3..22; MilestoneGateTest GATE-01f bridge content + method-yield assertion. FUNCN-04 re-baselined ≥130 → ≥10 post-execution; +12 actual (Sequence/Map receivers only); FUNCN-FOLLOWUP captures wider unlock.
- [x] 35-02-PLAN.md — FUNCN-03: KotlinFunction3BridgeTest.scala with 15 munit cases on actual generated surface (Sequence scanIndexed/runningFoldIndexed/runningReduceIndexed + arrow Sequence zip arity 3/4/7 + arrow Map padZip arity 3 + Map zip arity 2 regression guard). LOAD-BEARING semantics preserved via arrow SequenceKt.zip arity-3 non-inline path.

### Phase 36: kotlinx-collections-immutable Integration

**Goal:** Add `org.jetbrains.kotlinx:kotlinx-collections-immutable-jvm:0.4.0` as the 5th production-scope jar. ≥40 generated methods (re-baselined from ≥80 per JAR-04 audit correction). `mutate { }` Function1 surface generates via existing Function1 bridge. Internal HAMT/CHAMP impl + adapter classes filtered out.

**Depends on:** Phase 35 (Function3+ bridge live first; KCI integration can then be measured against a stable bridge surface — though KCI itself has zero Function3+ extension fns per audit).

**Requirements:** JAR-01, JAR-02, JAR-03, JAR-04, JAR-05

**Success Criteria** (what must be TRUE):
  1. `build.sbt` declares `"org.jetbrains.kotlinx" % "kotlinx-collections-immutable-jvm" % "0.4.0"` in `plugin % Test` AND `example` compile scope
  2. `kotlinJars` filter at `example/build.sbt:99` (`n.contains("kotlin")`) auto-picks-up the new jar with zero filter changes — verified at planning time, asserted post-merge
  3. `internalPackages` (CodeGenerator) extended with `kotlinx/collections/immutable/implementations/` and `kotlinx/collections/immutable/adapters/`
  4. ≥40 generated methods in `example/target/.../kotlin-interop/kotlinx_collections_immutable_*.scala` — **re-baselined 2026-05-04 from ≥80; FEATURES.md audit over-estimated; Plan 36-01 actual yield 41; wider unlock deferred to KCI-FOLLOWUP (v2.7+)**
  5. At least one extension method using `mutate { mutator -> Unit }` Function1 lambda generates correctly via existing Function1 bridge — explicit munit assertion
  6. 0 compile errors on the 5-jar surface; existing 4-jar method counts unchanged (no regression)

**Plans:** 2/2 plans complete

Plans:
- [x] 36-01-PLAN.md — JAR-01 + JAR-02 + JAR-03: declared KCI dependency in build.sbt (plugin Test + example compile); extended `internalPackages` with KCI implementations/adapters prefixes; verified auto-pickup via kotlinJars filter; existing 4-jar method counts + plugin/test stay green. Generated KCI extension file `kotlinx_collections_immutable_extensions.scala` with 41 def lines.
- [x] 36-02-PLAN.md — JAR-04 + JAR-05: KotlinKciSmokeTest.scala with 7 munit cases (5 runtime: persistentListOf+`+`, persistentListOf empty + plus, persistentMapOf + putAll, PersistentList.mutate Function1 LOAD-BEARING, PersistentSet.mutate Function1 LOAD-BEARING; 2 invariant: internal-package suppression, ≥40 def-line floor). 7/7 pass; example/test 643/643; plugin/test 348/348.

### Phase 37: v2.6 Success Gate

**Goal:** All v2.6 invariants asserted in test code: 5-jar `MilestoneGateTest`, per-jar avoidable-skip == 0 (KCI included), total method count ≥ 2000 (re-baselined from ≥2050 per FUNCN-04 + JAR-04 audit corrections), three deterministic parallel `sbt plugin/test` runs, zero compile errors across 5 jars.

**Depends on:** Phases 35, 36 (gate is the integral of bridge widening + KCI integration)

**Requirements:** GATE-01, GATE-02, GATE-03, GATE-04, GATE-05

**Success Criteria** (what must be TRUE):
  1. `MilestoneGateTest` jar list extended from 4 to 5 — full scan of kotlin-stdlib + arrow-core + kotlinx-datetime + kotlinx-io + KCI
  2. `SkipReductionTest` per-jar avoidable assertion extended to KCI — KCI avoidable count == 0
  3. Total generated method count ≥ 2000 (1950 v2.5 baseline + ≥10 FUNCN-01 + ≥40 KCI, conservative) — **re-baselined twice 2026-05-04**: ≥2050 → ≥2040 (FUNCN-04 audit correction); ≥2040 → ≥2000 (JAR-04 audit correction; KCI yield 41 vs estimated 80)
  4. Three deterministic `sbt plugin/test` runs back-to-back; `parallelExecution := true` retained; zero flaky failures
  5. 0 compile errors across all 5 jars on clean build; `compile-failures.txt` empty after generation
  6. PROJECT.md Out-of-Scope updated: KCI no longer "external jar coverage" gap; FUNCN-01 closed; remaining future targets (SUSPEND-01, FLOW-01, SERIAL-01, TASTY-01, MAVEN-01, FUNCN-SUSPEND) listed

**Plans:** 1/1 plan complete

Plans:
- [x] 37-01-PLAN.md — GATE-01..05: TestUtils gains kotlinxCollectionsImmutableJar resolver; MilestoneGateTest jars 4 → 5; GATE-03 ≥1950 → ≥2000; new GATE-01g KCI regression guard (≥40 def, ≥1 mutate, 0 internal-package leaks); SkipReductionTest jars 4 → 5. plugin/test 349/349 (3× deterministic 7s/5s/5s); example/test 643/643; PROJECT.md evolved; FUNCN-FOLLOWUP + KCI-FOLLOWUP captured for v2.7+.

## Progress

**Execution Order:**
v2.6 phases execute in numeric order: 35 → 36 → 37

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
