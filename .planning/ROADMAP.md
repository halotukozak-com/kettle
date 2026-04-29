# Roadmap: Kettle

## Milestones

- ✅ **v1.0 Universal Generator** — Phases 1-3 (shipped 2026-04-10)
- ✅ **v1.1 Inline Classes** — Phases 4-7 + 5.1 (shipped 2026-04-11)
- ✅ **v2.0 Extended Coverage** — Phases 8-10 (shipped 2026-04-12)
- ✅ **v2.1 Skip Reasons → Zero** — Phases 11-15 (shipped 2026-04-19)
- ✅ **v2.2 Operator Symbols + Arrow Parity** — Phases 16-20 (shipped 2026-04-22)
- ✅ **v2.3 Conversion Refactor + ULR Relay** — Phases 21-24 (shipped 2026-04-27)
- ✅ **v2.4 Code Quality & Cleanup** — Phases 25-28 (shipped 2026-04-28)
- 🚧 **v2.5 Empty Skip Reason** — Phases 29-34 (in progress)

## Phases

<details>
<summary>✅ v1.0 Universal Generator (Phases 1-3) — SHIPPED 2026-04-10</summary>

- [x] Phase 1: Type Safety (2/2 plans) — completed 2026-04-09
- [x] Phase 2: Validation + Architecture (2/2 plans) — completed 2026-04-09
- [x] Phase 3: Universal Coverage (2/2 plans) — completed 2026-04-10

See: `.planning/milestones/v1.0-ROADMAP.md` for full details.

</details>

<details>
<summary>✅ v1.1 Inline Classes (Phases 4-7) — SHIPPED 2026-04-11</summary>

- [x] Phase 4: Detection + Registry (2/2 plans) — completed 2026-04-10
- [x] Phase 5: Wrapper Generation (2/2 plans) — completed 2026-04-10
- [x] Phase 5.1: Code Quality Review (5/5 plans) — completed 2026-04-11
- [x] Phase 6: Extension Generation (2/2 plans) — completed 2026-04-11
- [x] Phase 7: Coverage + Validation (2/2 plans) — completed 2026-04-11

See: `.planning/milestones/v1.1-ROADMAP.md` for full details.

</details>

<details>
<summary>✅ v2.0 Extended Coverage (Phases 8-10) — SHIPPED 2026-04-12</summary>

- [x] Phase 8: Result<T> Support (2/2 plans) — completed 2026-04-12
- [x] Phase 9: Chained Call Decompilation (2/2 plans) — completed 2026-04-12
- [x] Phase 10: Comparison Conditional + Regression (2/2 plans) — completed 2026-04-12

See: `.planning/milestones/v2.0-ROADMAP.md` for full details.

</details>

<details>
<summary>✅ v2.1 Skip Reasons → Zero (Phases 11-15) — SHIPPED 2026-04-19</summary>

- [x] Phase 11: Foundation (4/4 plans) — completed 2026-04-14
- [x] Phase 12: Type System Boxing (1/1 plan) — completed 2026-04-15
- [x] Phase 13: Facade Closure + Detection Wiring (2/2 plans) — completed 2026-04-15
- [x] Phase 14: InlineClassMangledMethod Proxy (1/1 plan) — completed 2026-04-18
- [x] Phase 15: Success Gate (2/2 plans, 1 gap-closure) — completed 2026-04-18

See: `.planning/milestones/v2.1-ROADMAP.md` for full details.

</details>

<details>
<summary>✅ v2.2 Operator Symbols + Arrow Parity (Phases 16-20) — SHIPPED 2026-04-22</summary>

- [x] Phase 16: Operator Symbol Verification (1/1 plan) — completed 2026-04-19
- [x] Phase 17: Duration Scala-side UX (1/1 plan) — completed 2026-04-19
- [x] Phase 18: Arrow NEL/NSet Wrapper Fix (2/2 plans) — completed 2026-04-19
- [x] Phase 19: ULong/UInt Range Receiver Extensions (2/2 plans) — completed 2026-04-19
- [x] Phase 19.1: Skip Reason Reduction (4/4 plans, INSERTED mid-milestone) — completed 2026-04-19
- [x] Phase 20: @volatile Refactor + Success Gate (3/3 plans) — completed 2026-04-22

See: `.planning/milestones/v2.2-ROADMAP.md` for full details.

</details>

<details>
<summary>✅ v2.3 Conversion Refactor + ULR Relay (Phases 21-24) — SHIPPED 2026-04-27</summary>

- [x] Phase 21: Collection Givens Removal (1/1 plan) — completed 2026-04-27
- [x] Phase 22: KotlinScalaConversion Typeclass (2/2 plans) — completed 2026-04-27
- [x] Phase 23: ULR Relay Emission (2/2 plans) — completed 2026-04-27
- [x] Phase 24: v2.3 Success Gate (1/1 plan) — completed 2026-04-27

See: `.planning/milestones/v2.3-ROADMAP.md` for full details.

</details>

<details>
<summary>✅ v2.4 Code Quality & Cleanup (Phases 25-28) — SHIPPED 2026-04-28</summary>

- [x] Phase 25: TypeMapper classNameMap Rule (1/1 plan) — completed 2026-04-27
- [x] Phase 26: Boxing Ceremony Removal (1/1 plan) — completed 2026-04-28
- [x] Phase 27: Using.resource Refactor (1/1 plan) — completed 2026-04-28
- [x] Phase 28: v2.4 Success Gate (1/1 plan) — completed 2026-04-28

See: `.planning/milestones/v2.4-ROADMAP.md` for full details.

</details>

### 🚧 v2.5 Empty Skip Reason (In Progress)

**Milestone Goal:** Drive avoidable skip floor from 36 to 0 across all 4 production jars (kotlin-stdlib + arrow-core + kotlinx-datetime + kotlinx-io). Every Kotlin extension method either generates correctly or is documented as inherently structural.

- [~] **Phase 29: WrapperGenerator Relay Extension** — UArray + Arrow inline-class operator statics (`get`/`set`/`-impl`) generated via WrapperGenerator relay (initial 4 plans completed 2026-04-28; 2 gap-closure plans pending per 29-VERIFICATION.md Gaps A + B)
- [x] **Phase 30: Runtime Array Shims** — Hand-written nullable `Array[X] | Null` content equality extensions in `runtime/.../kotlin/collections/` (completed 2026-04-29)
- [x] **Phase 31: Null-Aware With-Args Extensions** — CodeGenerator filter refined; UArray + CharSequence `contentEquals` emit as null-aware extension blocks (completed 2026-04-29)
- [x] **Phase 32: Inline Body Decomp Expansion** — InlineDecompiler handles `inputStream`/`elementAt`/`sumOf` inline-only patterns (completed 2026-04-29)
- [x] **Phase 33: Function2 Bridge** — Scala lambda → `kotlin.jvm.functions.Function2` bridge generator wired into WrapperGenerator; zip/zipWithNext generate (completed 2026-04-29)
- [x] **Phase 34: v2.5 Success Gate** — Avoidable skip count == 0 enforced; 0 compile errors; deterministic parallel run (completed 2026-04-29)

## Phase Details

### Phase 29: WrapperGenerator Relay Extension
**Goal**: 13 OperatorName-mangled inline-class operator statics (8 UArray + 5 Arrow) generate as Scala extensions via the existing WrapperGenerator relay path with `setAccessible(true)` reflection dispatch.
**Depends on**: Nothing (first v2.5 phase; relay codepath is independent)
**Requirements**: OPUARR-01, OPUARR-02, OPUARR-03, OPUARR-04, OPUARR-05, OPUARR-06, OPUARR-07, OPUARR-08, OPARROW-01, OPARROW-02, OPARROW-03, OPARROW-04
**Success Criteria** (what must be TRUE):
  1. 8 UArray get/set methods (`get-w2LRezQ`, `set-VurrAj0`, `get-pVg5ArA`, `set-VXSXFK8`, `get-s-VKNKU`, `set-k8EXiF4`, `get-Mh2AYeg`, `set-01HTLdE`) appear in generated WrapperGenerator output as `get(index: Int): UByte/UInt/ULong/UShort` and `set(index: Int, value: ...): Unit` extensions
  2. 5 Arrow operator statics (`NonEmptyList.get-impl`, `AtomicMemoizationCache.get-impl`/`set-impl`, `ConcurrentMapMemoizationCache.get-impl`/`set-impl`) appear in generated arrow-core wrapper output
  3. SkipReductionTest `OperatorName UArray avoidable count == 0` AND `OperatorName Arrow avoidable count == 0`
  4. Generated UArray `get`/`set` extensions disambiguate from Scala `Array[Byte/Int/Long/Short].apply`/`update` (no shadowing of built-ins; collision strategy enforced and tested)
  5. 0 compile errors across all 4 jars on clean build
**Plans**: 6 plans (4 initial + 2 gap-closure)
- [x] 29-01-PLAN.md — UArray opaque-receiver relay extension (new `generateOpaqueOperatorRelays` method emitting apply/update on `_root_.kotlin.U*Array` for 8 mangled statics)
- [x] 29-02-PLAN.md — Arrow inline-class apply/update emission inside `renderWrapper` extension block (NEL apply; cache apply+update returning V)
- [x] 29-03-PLAN.md — Runtime test coverage (UArrayOperatorTest ≥14 tests + ArrowOperatorTest ≥10 tests)
- [x] 29-04-PLAN.md — SkipReductionTest threshold flip (SKIP-08f to ==0; PostPhaseAvoidableThreshold 41→28)
- [x] 29-05-PLAN.md — Gap closure (29-VERIFICATION.md Gap B): MilestoneGateTest threshold update (GATE-01a 41→28; GATE-01b OperatorName == 0 with reclassification rationale) + new GATE-01c generation-verification assertion (12 confirmed Phase 29 operator extensions) (completed 2026-04-29)
- [ ] 29-06-PLAN.md — Gap closure (29-VERIFICATION.md Gap A): NEL apply diagnostic + branch (Branch A: defer to v3 if pre-existing; Branch B: fix operatorImplExtensions if becf765 regression)

### Phase 30: Runtime Array Shims
**Goal**: 10 `contentEquals`/`contentDeepEquals` cases on `kotlin/collections/ArraysKt___ArraysJvmKt` (which are inline-only with no JVM static) generate as hand-written runtime extensions on `Array[X] | Null` receivers, following the DurationSyntax / ULongRangeSyntax precedent.
**Depends on**: Nothing (runtime module work, independent of plugin)
**Requirements**: NULLSHIM-01, NULLSHIM-02, NULLSHIM-03, NULLSHIM-04, NULLSHIM-05
**Success Criteria** (what must be TRUE):
  1. `runtime/src/main/scala/kotlin/collections/ArrayContentEqualsSyntax.scala` exists and exposes `contentEquals` on 9 typed array nullable receivers (Byte/Char/Short/Int/Long/Float/Double/Boolean/Object) plus `contentDeepEquals` on `Array[Object] | Null` — total 10 extensions delegating to `java.util.Arrays.equals`/`deepEquals`
  2. Generator wires the 10 ArraysKt___ArraysJvmKt cases into `missingJvmClassMethods` (or filter) with reason "runtime shim provides extension" so SkipReductionTest accepts them as inherent
  3. ≥ 30 munit tests cover null + non-null + structural-equal + reference-different cases for both shim families
  4. SkipReductionTest avoidable count from `ArraysKt___ArraysJvmKt/contentEquals*/contentDeepEquals` == 0
  5. 0 compile errors across all 4 jars on clean build
**Plans**: 2 plans
- [ ] 30-01-PLAN.md — Hand-written ArrayContentEqualsSyntax shims (10 extensions on Array[X] | Null) + ≥ 30 munit tests (NULLSHIM-01,02,03,05)
- [ ] 30-02-PLAN.md — CodeGenerator missingJvmClassMethods wiring + SkipReductionTest SKIP-08e threshold tightening from <= 16 to <= 6 (NULLSHIM-04)

### Phase 31: Null-Aware With-Args Extensions
**Goal**: 6 NullableReceiver-with-args cases (4 UArray `contentEquals` mangled + 2 CharSequence `contentEquals` overloads) generate as `extension (self: T | Null)` blocks accepting parameters, by refining the CodeGenerator filter that currently rejects nullable receivers with arguments.
**Depends on**: Phase 30 (runtime shims clear the 10 `ArraysKt___ArraysJvmKt` cases first, isolating the remaining 6 to plugin-side handling and avoiding overlap on the nullable-receiver path)
**Requirements**: NULLARG-01, NULLARG-02, NULLARG-03, NULLARG-04, NULLARG-05, NULLARG-06
**Success Criteria** (what must be TRUE):
  1. CodeGenerator filter `Option.when(ext.receiverType.isNullable && ext.parameters.nonEmpty)` removed or refined to permit null-aware with-args emission
  2. 4 UArray `contentEquals` extensions generate (`UIntArray | Null`, `ULongArray | Null`, `UByteArray | Null`, `UShortArray | Null`) with mangled JVM dispatch (`contentEquals-KJPZfPQ` etc.)
  3. 2 CharSequence `contentEquals` extensions generate (`CharSequence | Null` with `CharSequence` and `StringBuffer` overloads) via real `StringsKt__StringsJVMKt` statics
  4. SkipReductionTest `NullableReceiver with-args avoidable count == 0`
  5. 0 compile errors across all 4 jars on clean build
**Plans**: 3 plans
- [ ] 31-01-PLAN.md — Extend `generateOpaqueOperatorRelays` with `contentEquals-*` mangled-dispatch pass; emit null-aware extensions per UArray (`UByteArray | Null`, `UIntArray | Null`, `ULongArray | Null`, `UShortArray | Null`); ≥ 16 runtime tests + ≥ 8 plugin unit tests (NULLARG-01..04)
- [ ] 31-02-PLAN.md — Remove `NullableReceiver`-with-args filter at `CodeGenerator.scala:194-200`; widen `renderPackageFile` partition to all `isNullable` fns; emit null-guarded body for nullable+with-args via `buildNullGuardedDefSyntax`; CharSequence + StringBuffer overloads emit; ≥ 8 runtime tests + ≥ 6 plugin unit tests (NULLARG-05, NULLARG-06 filter half)
- [ ] 31-03-PLAN.md — Atomic gate flip: SKIP-08e `<= 6` → `== 0`; PostPhaseAvoidableThreshold 28 → 22; MilestoneGateTest GATE-01a 28 → 22 + GATE-01b NullableReceiver tightened to == 0; `SkipReason.NullableReceiver.isAvoidable` flipped to false (NULLARG-06 gate half)

### Phase 32: Inline Body Decomp Expansion
**Goal**: 5 MissingFacadeMethod cases (`inputStream` × 2 forms on `ByteStreamsKt`; `elementAt`, `sumOf` × 2 BigDecimal/BigInteger variants on `StringsKt___StringsJvmKt`) generate via InlineDecompiler InlineBody pattern decompilation — these are inline functions in Kotlin with no JVM static, so the decompiled body becomes the extension body.
**Depends on**: Nothing (InlineDecompiler path is independent of WrapperGenerator + CodeGenerator filter changes)
**Requirements**: DECOMP-01, DECOMP-02, DECOMP-03, DECOMP-04, DECOMP-05, DECOMP-06
**Success Criteria** (what must be TRUE):
  1. Generated extensions output contains `ByteArray.inputStream(): InputStream` (0-arg) and `ByteArray.inputStream(offset: Int, length: Int): InputStream` (3-arg) bodies that construct `new ByteArrayInputStream(...)`
  2. Generated extensions output contains `CharSequence.elementAt(index: Int): Char` body equivalent to `self.charAt(index)`
  3. Generated extensions output contains `CharSequence.sumOf(selector: Char => BigDecimal): BigDecimal` and the `BigInteger` variant — bodies fold over the char sequence
  4. The 5 methods register as `InlineBody` decompile pattern and are counted as generated (not skipped); SkipReductionTest `MissingFacadeMethod inputStream/elementAt/sumOf avoidable count == 0`
  5. 0 compile errors across all 4 jars on clean build
**Plans**: 3 plans
- [ ] 32-01-PLAN.md — Remove inputStream + elementAt from missingJvmClassMethods + widen needsInline so decompiled inline bodies emit `inline def` (DECOMP-01, DECOMP-02, DECOMP-03)
- [ ] 32-02-PLAN.md — Add verifiedHandTemplate injection in GeneratorMain + isSumOfHandTemplate branch in CodeGenerator.buildMethodDef (BigDecimal/BigInteger by fn.returnType.className) + remove sumOf from missingJvmClassMethods (DECOMP-04, DECOMP-05)
- [ ] 32-03-PLAN.md — Atomic threshold ratchet (PostPhaseAvoidableThreshold 22→17, GATE-01a 22→17, GATE-01b MissingFacadeMethod 17→12, FAC-04 18→13) + SkipReason floor comment update + ≥20 example/runtime tests (DECOMP-06)

### Phase 33: Function2 Bridge
**Goal**: Scala `(A, B) => R` ⇒ `kotlin.jvm.functions.Function2[A, B, R]` bridge generator wired into the WrapperGenerator extension path; the 2 remaining MissingFacadeMethod cases (`zip`, `zipWithNext` on `StringsKt___StringsKt`) generate via this bridge. Most architecturally complex phase — separate to isolate risk.
**Depends on**: Phase 32 (InlineDecompiler work first, then bridge tackles the 2 highest-complexity remaining MissingFacadeMethod cases)
**Requirements**: FUNC2-01, FUNC2-02, FUNC2-03, FUNC2-04
**Success Criteria** (what must be TRUE):
  1. WrapperGenerator emits a Scala `(A, B) => R` → `kotlin.jvm.functions.Function2[A, B, R]` bridge for any extension method whose Kotlin signature requires Function2; bridge is reusable (not zip-specific)
  2. Generated extensions output contains `CharSequence.zip(other: CharSequence, transform: (Char, Char) => R): List[R]` calling the JVM static via Function2 bridge
  3. Generated extensions output contains `CharSequence.zipWithNext(transform: (Char, Char) => R): List[R]` calling the JVM static via Function2 bridge
  4. Function3+ deferred and explicitly documented in PROJECT.md Out-of-Scope (FUNC2-04); v3 backlog updated
  5. SkipReductionTest `MissingFacadeMethod zip/zipWithNext avoidable count == 0`; 0 compile errors across all 4 jars on clean build
**Plans**: 2 plans
- [ ] 33-01-PLAN.md — Apply 2 line edits to CodeGenerator (`isSimpleType` line 1291: `arguments.size <= 2` → `arguments.nonEmpty`; `adaptFunctionArg` line 902: add `arity >= 2 && arity <= 22` branch calling existing `functionNWrapper`); remove zip + zipWithNext entries from `missingJvmClassMethods`; add MilestoneGateTest GATE-01e bridge content assertion (FUNC2-01, FUNC2-02, FUNC2-03)
- [ ] 33-02-PLAN.md — Atomic threshold ratchet (PostPhaseAvoidableThreshold 17 → 15; GATE-01a 17 → 15; GATE-01b MissingFacadeMethod 12 → 10) + `SkipReason.MissingFacadeMethod.isAvoidable` flipped to false + new runtime test file `KotlinFunction2BridgeTest.scala` with ≥ 10 munit cases + PROJECT.md Out-of-Scope Function3+ deferral entry (FUNC2-04)

### Phase 34: v2.5 Success Gate
**Goal**: Empty skip reason proven across the full 4-jar pipeline. SkipReductionTest threshold `SKIP-08a` flips from `<= 36 + 5` to `== 0` for avoidable skips; PROJECT.md Out-of-Scope updated to remove the closed gaps; deterministic parallel run preserved.
**Depends on**: Phases 29, 30, 31, 32, 33 (gate is the integral of all preceding work)
**Requirements**: GATE-01, GATE-02, GATE-03, GATE-04, GATE-05, GATE-06
**Success Criteria** (what must be TRUE):
  1. SkipReductionTest `SKIP-08a` threshold == 0 avoidable skips on full 4-jar pipeline (kotlin-stdlib + arrow-core + kotlinx-datetime + kotlinx-io)
  2. 0 compile errors across all 4 jars on clean build; generated method count ≥ 1985 (1950 v2.4 baseline + ~35 newly generated)
  3. Test count ≥ 1080 (1013 v2.4 baseline + ≥ 50 new tests across runtime shims, decomp, relay, bridge); plugin + example + runtime totals all green
  4. 3 deterministic parallel `sbt plugin/test` runs (parallelExecution still true); same wall-clock distribution as v2.4 baseline
  5. PROJECT.md Out-of-Scope updated: "Skip reason empty" target reached and removed; "Function3+ bridge generator" entered as v3 deferral if applicable
**Plans**: TBD

## Progress

**Execution Order:**
Phases execute in numeric order: 29 → 30 → 31 → 32 → 33 → 34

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
| 29. WrapperGenerator Relay Extension | 6/6 | Complete    | 2026-04-29 | initial 2026-04-28 |
| 30. Runtime Array Shims | 2/2 | Complete    | 2026-04-29 | - |
| 31. Null-Aware With-Args Extensions | 3/3 | Complete    | 2026-04-29 | - |
| 32. Inline Body Decomp Expansion | 3/3 | Complete    | 2026-04-29 | - |
| 33. Function2 Bridge | 1/2 | Complete    | 2026-04-29 | - |
| 34. v2.5 Success Gate | v2.5 | 0/TBD | Not started | - |
