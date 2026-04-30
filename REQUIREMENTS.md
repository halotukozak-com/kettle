# Requirements: Kettle v2.5 Empty Skip Reason

**Defined:** 2026-04-28
**Core Value:** Generator NEVER produces code that doesn't compile — any Kotlin jar in, correct Scala extensions out
**Goal:** Drive avoidable skip floor from 36 to 0 across all 4 production jars (kotlin-stdlib + arrow-core + kotlinx-datetime + kotlinx-io).

## v2.5 Requirements

Requirements for v2.5 milestone. Each maps to roadmap phases.

### OperatorName UArray (8 cases) — WrapperGenerator relay

- [x] **OPUARR-01**: `kotlin.UByteArray.get(index: Int): UByte` extension generates via WrapperGenerator relay calling `get-w2LRezQ` static
- [x] **OPUARR-02**: `kotlin.UByteArray.set(index: Int, value: UByte): Unit` extension generates via WrapperGenerator relay calling `set-VurrAj0` static
- [x] **OPUARR-03**: `kotlin.UIntArray.get(index: Int): UInt` + `set(index: Int, value: UInt)` extensions generate via WrapperGenerator relay
- [x] **OPUARR-04**: `kotlin.ULongArray.get(index: Int): ULong` + `set(index: Int, value: ULong)` extensions generate via WrapperGenerator relay
- [x] **OPUARR-05**: `kotlin.UShortArray.get(index: Int): UShort` + `set(index: Int, value: UShort)` extensions generate via WrapperGenerator relay
- [x] **OPUARR-06**: WrapperGenerator extension produces correct `setAccessible(true)` reflection dispatch for all 8 mangled UArray operators
- [x] **OPUARR-07**: Generated UArray get/set extensions do not shadow Scala built-in `Array[Byte/Int/Long/Short].apply`/`update` — disambiguation strategy documented and enforced
- [x] **OPUARR-08**: SkipReductionTest `OperatorName UArray avoidable count == 0`

### OperatorName Arrow (5 cases) — WrapperGenerator relay

- [~] **OPARROW-01**: `arrow.core.NonEmptyList.get(index: Int): E` extension generates via WrapperGenerator relay calling `get-impl` static — PARTIAL (generator-level emission verified by ArrowOperatorWrapperPipelineTest; full-pipeline degrades to type-alias fallback due to pre-existing v1.1+ WrapperCompileFailed; deferred to v3 per Phase 29-06 Branch A diagnostic)
- [x] **OPARROW-02**: `arrow.core.AtomicMemoizationCache.get(K): V` + `set(K, V): V` extensions generate via WrapperGenerator relay
- [x] **OPARROW-03**: `arrow.core.ConcurrentMapMemoizationCache.get(K): V` + `set(K, V): V` extensions generate via WrapperGenerator relay
- [x] **OPARROW-04**: SkipReductionTest `OperatorName Arrow avoidable count == 0`

### NullableReceiver with-args (16 cases — split by path)

#### Subgroup A: UArray + String contentEquals (6 cases) — null-aware extension blocks

- [x] **NULLARG-01**: `extension (self: UIntArray | Null) def contentEquals(other: UIntArray | Null): Boolean` generates with mangled JVM dispatch
- [x] **NULLARG-02**: `extension (self: ULongArray | Null) def contentEquals(other: ULongArray | Null): Boolean` generates
- [x] **NULLARG-03**: `extension (self: UByteArray | Null) def contentEquals(other: UByteArray | Null): Boolean` generates
- [x] **NULLARG-04**: `extension (self: UShortArray | Null) def contentEquals(other: UShortArray | Null): Boolean` generates
- [x] **NULLARG-05**: `extension (self: CharSequence | Null) def contentEquals(other: CharSequence): Boolean` + StringBuffer overload generate via real `StringsKt__StringsJVMKt` statics
- [x] **NULLARG-06**: `CodeGenerator` filter `Option.when(ext.receiverType.isNullable && ext.parameters.nonEmpty)` removed/refined; null-aware with-args extension blocks emit correctly

#### Subgroup B: Array contentEquals/contentDeepEquals (10 cases) — hand-written runtime shims

- [x] **NULLSHIM-01**: Runtime module exposes `contentEquals(other)` extensions on `Array[Byte] | Null`, `Array[Char] | Null`, `Array[Short] | Null`, `Array[Int] | Null`, `Array[Long] | Null`, `Array[Float] | Null`, `Array[Double] | Null`, `Array[Boolean] | Null`, `Array[Object] | Null` — delegates to `java.util.Arrays.equals`
- [x] **NULLSHIM-02**: Runtime module exposes `contentDeepEquals(other)` extension on `Array[Object] | Null` — delegates to `java.util.Arrays.deepEquals`
- [x] **NULLSHIM-03**: Runtime shim location: `runtime/src/main/scala/kotlin/collections/ArrayContentEqualsSyntax.scala` — package convention matches DurationSyntax precedent
- [x] **NULLSHIM-04**: Generator wires the 10 ArraysKt___ArraysJvmKt cases into `missingJvmClassMethods` with reason `"runtime shim provides extension"` so SkipReductionTest accepts them as inherent (or directly removes them via filter)
- [x] **NULLSHIM-05**: Runtime shims have munit tests covering null + non-null + structural-equal + reference-different cases (≥ 30 tests)

### MissingFacadeMethod (7 cases — split by path)

#### Subgroup A: inputStream + elementAt + sumOf (5 cases) — inline body decomp

- [x] **DECOMP-01**: InlineDecompiler handles `kotlin.io.ByteStreamsKt.inputStream(this: ByteArray)` 0-arg form — decompiles to `new ByteArrayInputStream(self)`
- [x] **DECOMP-02**: InlineDecompiler handles `kotlin.io.ByteStreamsKt.inputStream(this: ByteArray, offset: Int, length: Int)` — decompiles to `new ByteArrayInputStream(self, offset, length)`
- [x] **DECOMP-03**: InlineDecompiler handles `kotlin.text.StringsKt___StringsJvmKt.elementAt(this: CharSequence, index: Int): Char` — decompiles to `self.charAt(index)`
- [x] **DECOMP-04**: InlineDecompiler handles `kotlin.text.StringsKt___StringsJvmKt.sumOf(this: CharSequence, selector: (Char) -> BigDecimal): BigDecimal` — decompiles to fold over chars
- [x] **DECOMP-05**: Same as DECOMP-04 for `BigInteger` variant
- [x] **DECOMP-06**: Decompiled methods registered as `InlineBody` decompile pattern; counted as generated (not skipped)

#### Subgroup B: zip/zipWithNext Function2 bridge (2 cases) — bridge generator

- [x] **FUNC2-01**: WrapperGenerator emits Scala `(A, B) => R` → `kotlin.jvm.functions.Function2[A, B, R]` bridge function for any extension method requiring Function2 transform
- [x] **FUNC2-02**: `kotlin.text.StringsKt___StringsKt.zip(this: CharSequence, other: CharSequence, transform: (Char, Char) -> R): List<R>` extension generates via Function2 bridge
- [x] **FUNC2-03**: `kotlin.text.StringsKt___StringsKt.zipWithNext(this: CharSequence, transform: (Char, Char) -> R): List<R>` extension generates via Function2 bridge
- [x] **FUNC2-04**: Bridge generator scope-limited to Function2 in v2.5 (Function3+ deferred); documented as future-extensible

### GATE (success criteria)

- [x] **GATE-01**: SkipReductionTest `SKIP-08a` threshold == 0 avoidable skips on full 4-jar pipeline
- [x] **GATE-02**: 0 compile errors across all 4 jars on clean build
- [x] **GATE-03**: Generated method count ≥ 1985 (verified via SKIP-08d/GATE-03 ≥ 1950 v2.2 baseline; v2.5 adds ~36 new methods)
- [x] **GATE-04**: 3 deterministic parallel `sbt plugin/test` runs (parallelExecution still true) — 14.6s/9.2s/12.1s, 347/347 each
- [x] **GATE-05**: Test count ≥ 1080 — 347 plugin + 274 runtime + 621 example = 1242 total
- [x] **GATE-06**: PROJECT.md Out-of-Scope updated: Function3+ bridge generator entry added (FUNCN-01 v3 deferral)

## v3 Requirements

Deferred to future release.

### Future generator capabilities

- **FUNCN-01**: Function3+ bridge generator (Function3, Function4, …) for higher-arity Kotlin lambdas
- **TASTY-01**: TASTy generation instead of Scala source code
- **MAVEN-01**: Maven Central publishing pipeline
- **SUSPEND-01**: Suspend function support via Continuation bridge
- **FLOW-01**: kotlinx-coroutines Flow interop (depends on SUSPEND-01)
- **SERIAL-01**: kotlinx-serialization support (Kotlin compiler plugin)

## Out of Scope

Explicitly excluded for v2.5. Documented to prevent scope creep.

| Feature | Reason |
|---------|--------|
| Function3+ Kotlin lambda bridges | Function2 covers zip/zipWithNext; higher arities have no current use cases |
| TASTy direct generation | Source-code generation works; TASTy is performance optimization (v3) |
| Maven Central publishing | Separate milestone; orthogonal to coverage work |
| Suspend function support | Major architecture (Continuation bridge); v3+ |
| kotlinx-coroutines Flow | Depends on suspend functions |
| kotlinx-serialization | Requires Kotlin compiler plugin integration |
| Operator symbols on relay-type inline class receivers | Closed structural per Phase 16 (SYM-03 closed) |
| New external jar coverage | v2.5 is pure skip-reduction across the existing 4-jar production scope |
| Refactoring of WrapperGenerator beyond what relay adds need | Architectural cleanup is v2.4 scope; v2.5 only extends relay surface |

## Traceability

| Requirement | Phase | Status |
|-------------|-------|--------|
| OPUARR-01 | Phase 29 | Complete |
| OPUARR-02 | Phase 29 | Complete |
| OPUARR-03 | Phase 29 | Complete |
| OPUARR-04 | Phase 29 | Complete |
| OPUARR-05 | Phase 29 | Complete |
| OPUARR-06 | Phase 29 | Complete |
| OPUARR-07 | Phase 29 | Complete |
| OPUARR-08 | Phase 29 | Complete |
| OPARROW-01 | Phase 29 | Partial (deferred to v3) |
| OPARROW-02 | Phase 29 | Complete |
| OPARROW-03 | Phase 29 | Complete |
| OPARROW-04 | Phase 29 | Complete |
| NULLSHIM-01 | Phase 30 | Complete |
| NULLSHIM-02 | Phase 30 | Complete |
| NULLSHIM-03 | Phase 30 | Complete |
| NULLSHIM-04 | Phase 30 | Complete |
| NULLSHIM-05 | Phase 30 | Complete |
| NULLARG-01 | Phase 31 | Complete |
| NULLARG-02 | Phase 31 | Complete |
| NULLARG-03 | Phase 31 | Complete |
| NULLARG-04 | Phase 31 | Complete |
| NULLARG-05 | Phase 31 | Complete |
| NULLARG-06 | Phase 31 | Complete |
| DECOMP-01 | Phase 32 | Complete |
| DECOMP-02 | Phase 32 | Complete |
| DECOMP-03 | Phase 32 | Complete |
| DECOMP-04 | Phase 32 | Complete |
| DECOMP-05 | Phase 32 | Complete |
| DECOMP-06 | Phase 32 | Complete |
| FUNC2-01 | Phase 33 | Complete |
| FUNC2-02 | Phase 33 | Complete |
| FUNC2-03 | Phase 33 | Complete |
| FUNC2-04 | Phase 33 | Pending |
| GATE-01 | Phase 34 | Pending |
| GATE-02 | Phase 34 | Pending |
| GATE-03 | Phase 34 | Pending |
| GATE-04 | Phase 34 | Pending |
| GATE-05 | Phase 34 | Pending |
| GATE-06 | Phase 34 | Pending |

**Coverage:**
- v2.5 requirements: 39 total
- Mapped to phases: 39 (Phase 29: 12, Phase 30: 5, Phase 31: 6, Phase 32: 6, Phase 33: 4, Phase 34: 6)
- Unmapped: 0

---
*Requirements defined: 2026-04-28*
*Last updated: 2026-04-28 — phases mapped (29-34); coverage 39/39*
