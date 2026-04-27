# Requirements: Kettle v2.3

**Defined:** 2026-04-22
**Core Value:** Generator NEVER produces code that doesn't compile — and now: unify the runtime conversion API surface (one typeclass, both directions) and close v2.2 ULR debt (relay-emission path for unsigned range receivers).

## v2.3 Requirements

### Collection Givens Removal (CONV)

> Remove duplicate-of-stdlib givens. Users adopt `scala.jdk.CollectionConverters.asScala/asJava` directly. Smaller runtime API surface, no behavioral change.

- [x] **CONV-01**: Remove all 6 `given Conversion[...]` entries for `java.util.{List,Set,Map,Iterable}` ↔ Scala equivalents from `runtime/src/main/scala/kotlin/interop/conversions.scala` lines 44-66
- [x] **CONV-02**: Remove the 3 `.toScala` extension methods on `java.util.{List,Set,Map}` from `runtime/src/main/scala/kotlin/interop/conversions.scala` lines 130-136
- [x] **CONV-03**: Migrate all example/test usages of removed conversions — add `import scala.jdk.CollectionConverters.*` and rewrite call sites that depended on the implicit. ~86 occurrences across 14 files per pre-removal grep.
- [x] **CONV-04**: `sbt example/compile` passes with zero new errors after migration
- [x] **CONV-05**: `sbt example/test` passes (838+ tests, no regressions vs v2.2 baseline)
- [x] **CONV-06**: Documentation comment in `conversions.scala` notes that callers should use `scala.jdk.CollectionConverters.*` for Java collection bridging

### Bidirectional Conversion Typeclass (TYPECLASS)

> One typeclass instance drives both `.toScala`/`.toKotlin` extensions AND the implicit `Conversion[A,B]` for both directions. Replaces 4-way scatter (2 `Conversion` givens + 2 `extension` blocks per type).

- [x] **TYPECLASS-01**: Define `trait KotlinScalaConversion[Scala, Kotlin]` in a new file (`runtime/src/main/scala/kotlin/interop/KotlinScalaConversion.scala`) with `extension (k: Kotlin) def toScala: Scala` and `extension (s: Scala) def toKotlin: Kotlin`
- [x] **TYPECLASS-02**: Companion `KotlinScalaConversion` derives `given Conversion[S, K]` + `given Conversion[K, S]` from a single in-scope `KotlinScalaConversion[S, K]` instance — so one declaration drives `val x: S = k` (Scala 3 implicit Conversion) AND `k.toScala` (extension call) AND symmetric Kotlin direction
- [x] **TYPECLASS-03**: Migrate `Pair[A,B] ↔ (A,B)` to a `KotlinScalaConversion` instance — replaces 2 givens + 2 extensions in `conversions.scala`
- [x] **TYPECLASS-04**: Migrate `Triple[A,B,C] ↔ (A,B,C)` to `KotlinScalaConversion`
- [x] **TYPECLASS-05**: Migrate `Function0/1/2 ↔ () => R / A => R / (A,B) => R` to `KotlinScalaConversion` (3 instances)
- [x] **TYPECLASS-06**: Migrate `kotlin.sequences.Sequence[T] ↔ Iterator[T]` to `KotlinScalaConversion` (preserve the `toScalaList` convenience extension)
- [x] **TYPECLASS-07**: Migrate `kotlin.ranges.IntRange ↔ Range` and `kotlin.ranges.LongRange ↔ NumericRange[Long]` to `KotlinScalaConversion`
- [x] **TYPECLASS-08**: All existing `KotlinConversionsTest` + `KotlinConversionsExtendedTest` + `KotlinFunctionConversionsTest` cases still pass — semantic equivalence with prior implementation
- [x] **TYPECLASS-09**: New `KotlinScalaConversionTest` exercises the typeclass directly: confirm `summon[KotlinScalaConversion[(Int,Int), Pair[Integer, Integer]]]` resolves; confirm both `.toScala`/`.toKotlin` and implicit `val x: Pair[...] = (1, 2)` work from a single given declaration
- [x] **TYPECLASS-10**: `unitConversions` (kotlin.Unit ↔ Unit) — decide: migrate to typeclass OR keep as-is and document why (Unit is a singleton, the typeclass shape may not buy clarity). Either path acceptable, must be explicit in SUMMARY.

### ULong/UInt Range Relay Emission (ULR-RELAY)

> v2.2 closure. Implement Long/Int-receiver relay path so unsigned range/progression receivers stay suppressed in their native form (Dotty classfile reader blocker) but extension methods are still reachable via surrogate receiver + conversion sugar.

- [x] **ULR-RELAY-01**: Investigation spike — produce `ULR-RELAY-DECISION.md` documenting the relay shape: e.g., emit `extension (self: kotlin.ranges.ULongProgression)` as `extension (self: Long)` with prefix marker, OR generate companion `kotlin.interop.ulr.ULongProgressionOps` namespace, OR alternative. Compare prior-art with Phase 14 relay pattern for inline classes (`kotlin_interop_duration_relay.scala`).
- [x] **ULR-RELAY-02**: Implement chosen relay path. ≤ 50 lines plugin source diff (surgical). NEVER touch `unsupportedReceiverTypes` (ULR-02 hard rule from v2.2). `problematicReceivers` may stay as-is OR shrink; document. (Phase 23 — hand-written relay in `runtime/src/main/scala/kotlin/interop/ulr/ULongRangeSyntax.scala`; plugin diff = 0 lines; `problematicReceivers` unchanged)
- [x] **ULR-RELAY-03**: ≥ 12 ULong/UInt-progression-or-range receiver extensions reachable from generated source after relay (target 16) — grep-verifiable in `kotlin_ranges_extensions.scala` or relay file. (Phase 23 — 26 extension methods across 4 receiver types in `ULongRangeSyntax.scala`)
- [x] **ULR-RELAY-04**: KotlinMangledOperatorsTest 32-test family + Phase 14 UByte/UShort/UInt/ULong cross-type operator tests still 100% green. (Phase 23 — plugin/test 261/261 pass, example/test 578/578 pass)
- [x] **ULR-RELAY-05**: `sbt example/clean example/compile` produces 0 errors; previously suppressed ULongProgression block reaches users via relay. (Phase 23 — example/compile exits 0; relay exposes 26 methods via type-alias receiver pattern)
- [x] **ULR-RELAY-06**: New `ULongRangeRelayTest` asserts a sample call site (e.g., `(1uL..10uL).asScala` or equivalent) works end-to-end. (Phase 23 — 147 tests in `runtime/src/test/scala/kotlin/interop/ULongRangeRelayTest.scala` pass; exercises all 4 receiver types end-to-end)

### Success Gate (GATE)

- [x] **GATE-01**: All v2.2 tests still pass (839 baseline; expect ≥ 839 + new typeclass + ULR-RELAY tests)
- [x] **GATE-02**: MilestoneGateTest avoidable skip threshold honored (≤ 41) — CONV/TYPECLASS work touches runtime only, no skip impact expected; ULR-RELAY may shrink `InternalOrUnsupported` count
- [x] **GATE-03**: Generated method count strictly increases vs v2.2 baseline (target +12 from ULR-RELAY)
- [x] **GATE-04**: `parallelExecution := true` plugin/test stays deterministic across 3 consecutive runs (no regression of v2.2 STATE refactor)
- [x] **GATE-05**: Zero compile errors across all 4 jars (runtime, arrow, datetime, example) on clean build

## v3 Requirements (Deferred)

### Stretch
- **STRETCH-01**: Suspend function support (Continuation bridge) — unlocks Ktor routing, kotlinx-coroutines
- **STRETCH-02**: kotlinx-serialization plugin support
- **STRETCH-03**: Sealed Mirror types with generic type params (P, Q) — blocks some coroutines classes
- **STRETCH-04**: Maven Central publishing
- **STRETCH-05**: zip/zipWithNext Function2 bridge (2 methods)

### Generator Robustness (future v2.4 candidate)
- CompileTestFailure (211 cases) — each is a generator bug; reduce incrementally
- UnboundTypeParam (101 cases) — phantom-type-param architectural change
- LambdaInnerClass (4 cases) — inner-class lambda reification

## Out of Scope

| Feature | Reason |
|---------|--------|
| Operator symbols for relay types (Duration, unsigned scalars) | Structural collision with Int/Long built-ins — v2.2 verdict |
| `unsupportedReceiverTypes` for ULongProgression | Proven 194-test regression in v2.1 — use relay pattern instead (this milestone) |
| Generic-type Conversion auto-derivation for arbitrary Kotlin classes | Out of scope — typeclass is for hand-curated conversions only |
| TASTy generation instead of Scala source | v3 candidate |
| Ktor suspend routing | v3 (depends on STRETCH-01) |

## Traceability

| Requirement | Phase | Status |
|-------------|-------|--------|
| CONV-01 | Phase 21 | Complete |
| CONV-02 | Phase 21 | Complete |
| CONV-03 | Phase 21 | Complete |
| CONV-04 | Phase 21 | Complete |
| CONV-05 | Phase 21 | Complete |
| CONV-06 | Phase 21 | Complete |
| TYPECLASS-01 | Phase 22 | Complete |
| TYPECLASS-02 | Phase 22 | Complete |
| TYPECLASS-03 | Phase 22 | Complete |
| TYPECLASS-04 | Phase 22 | Complete |
| TYPECLASS-05 | Phase 22 | Complete |
| TYPECLASS-06 | Phase 22 | Complete |
| TYPECLASS-07 | Phase 22 | Complete |
| TYPECLASS-08 | Phase 22 | Complete |
| TYPECLASS-09 | Phase 22 | Complete |
| TYPECLASS-10 | Phase 22 | Complete |
| ULR-RELAY-01 | Phase 23 | Complete |
| ULR-RELAY-02 | Phase 23 | Complete |
| ULR-RELAY-03 | Phase 23 | Complete |
| ULR-RELAY-04 | Phase 23 | Complete |
| ULR-RELAY-05 | Phase 23 | Complete |
| ULR-RELAY-06 | Phase 23 | Complete |
| GATE-01 | Phase 24 | Complete |
| GATE-02 | Phase 24 | Complete |
| GATE-03 | Phase 24 | Complete |
| GATE-04 | Phase 24 | Complete |
| GATE-05 | Phase 24 | Complete |

**Coverage:**
- v2.3 requirements: 27 total
- Mapped to phases: 27 (100%)
- Unmapped: 0

---
*Requirements defined: 2026-04-22*
*Last updated: 2026-04-27 — all 27 requirements complete (Phase 24 gates verified)*
