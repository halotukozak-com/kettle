---
phase: 214-arrow-new-01-new-causes
requirements: [ARROW-10]
measured: 2026-11-16
status: proposal (nothing here is decided; the intended-negatives list needs the user's approval entry by entry)
---

# 214-CLASSIFICATION: the Arrow causes that have no plan

Source: `~/gsd-dashboard/arrow-failures.json` refreshed 2026-11-16 11:19 on `origin/main` `c3a4045e8` (Arrow 2.3.0). The 2026-11-15 snapshot (`152a97f95`) is kept as `arrow-failures.before-refresh2.json`. Counts are summed over consumer lanes (the plugin-source lane has no unplanned cause).

Classes: (a) fixable engine work, (b) candidate for the intended-negatives list, (c) measurement artifact (harness, not Kettle).

## Refresh: old vs new (origin/main) and the expected effect of the stack (PR #121 head `ed29ed29`)

| Cause | 11-15 | 11-16 main | PR #121 stack |
|---|---|---|---|
| value-class (consumer / plugin-source) | 123 / 92 | 123 / 92 | 36 / 36 |
| value-class-ctor | 2 / 2 | 2 / 2 | 0 / 0 |
| reified (consumer / plugin-source) | 61 / 9 | 61 / 9 (arrow-core 3 -> 2, arrow-optics 0 -> 1) | 61 / 9 |
| default-arg | 13 | 13 | 13 |
| sealed-child (consumer / plugin-source) | 4 / 1 | 4 / 1 | 4 / 1 |
| annotation-class | 18 | 18 | 18 |
| fe-other (extension property) | 33 | 33 | 33 |
| unresolved-classifier-on-the-classpath | 59 | 59 | 59 |
| unresolved-supertype-classifier | 13 | 13 | 13 |
| runtime-backing skip, different signature | 49 | 49 | 58 (+9, new) |
| runtime-backing skip, no such member | 3 | 3 | 3 |

The stack run also shows 9 failed proof tests (0 on main); see "Stack findings" at the end.

## Classification of the unplanned causes

| Cause (count) | Root cause in one sentence | Class | Where it goes |
|---|---|---|---|
| unresolved-classifier-on-the-classpath (59) | All 59 are `retrofit2/*` and `okhttp3/*` types in arrow-core-retrofit, and the harness probe resolves only the module's POM dependencies, which list arrow-core-jvm and kotlin-stdlib but not Retrofit or OkHttp. | (c) | Harness fix, not engine: add `retrofit` and `okhttp` to the `arrowCensusProbe-arrow-core-retrofit` configuration in `kettle-testkit/build.gradle.kts` (version in `libs.versions.toml`). Folds into Phase 206 (surface and ratchet) or the first 214 plan. A real consumer supplies Retrofit itself, and Kettle already reports the missing class correctly. |
| unresolved-supertype-classifier, retrofit part (7) | Same as above: `retrofit2/CallAdapter`, `Call`, `CallAdapter.Factory` are not on the probe class path. | (c) | Same harness fix. |
| unresolved-supertype-classifier, kotlin part (6: `kotlin/Throwable` x3 in arrow-fx-stm `Impl.kt` 2 and arrow-resilience `CircuitBreaker.kt` 1 (RetryException.kt is one of the two stm hits), `kotlin/Function0..2` x3 in arrow-functions `composition-jvm.kt`) | The supertype branch of `MetadataClassExtractor` (line ~182) resolves every supertype through the class-path index, but `kotlin/Throwable` and `kotlin/FunctionN` have no `.class` file, and only the type mapper (`MetadataTypeMapperImpl.isKnownUnbackedBuiltin`) knows that list. | (a) | New plan 214-01: reuse the builtin recognition in the supertype branch (as already done for `kotlin/Any`, `kotlin/Enum`, the collection classifiers). Small, test-first. Not verified: what the emitted class loses today (probable symptom: a missing `Throwable` superclass on exception classes). |
| fe-other (33), all one reason: "extension property (has a receiver type) is not representable here" | The front end refuses every extension property, so nothing is wrong with a single shape. | (a) | Phase 213. Its CONTEXT says 1 (`errorOrNull`); the real number is 33 over 6 modules. |
| runtime-backing skip, different signature (49: arrow-functions 48, arrow-core-high-arity 1) | A function type of arity 23 is expected as `kotlin/jvm/functions/Function23`, but kotlinc erases arity above 22 to `kotlin/jvm/functions/FunctionN`; the host really declares the `FunctionN` form (48 of 48 messages show it). | (a) or (b), user decision | Engine fix is mapping arity > 22 to `FunctionN` in the descriptor; the Scala-side type for such a lambda (`FunctionXXL`) is a design question, so it is a decision (see dashboard). Proposal: new plan 214-02 only if the user wants it, else intended-negative. Only the forwarder is skipped today; the rest of the module derives. |
| runtime-backing skip, no such member (3: `STM.get(I)` in arrow-fx-stm, `Index.get(Object)` in arrow-optics, `SagaScope.invoke()` in arrow-resilience) | These are operator member-extension functions (`operator fun <A> TArray<A>.get(i: Int)`, `operator fun <T> Optional<T, S>.get(i: I)`, `suspend operator fun <A> Saga<A>.invoke()`); the real JVM method takes the extension receiver as its first parameter, but the operator-alias backing expects the receiver-less descriptor. | (a) | New plan 214-03 (operator alias for member-extension operators); it is not an extension property, so it does not belong in 213. Three occurrences, so low priority. |
| annotation-class (18) | The front end skips Kotlin annotation classes by design (out of scope: ANNOTATION_CLASS/ENUM_ENTRY). | (a) | Phase 210. Its CONTEXT says 9; the real number is 18 over 7 modules (arrow-core 5, arrow-fx 4, arrow-annotations 3, arrow-optics 2, arrow-resilience 2, arrow-autoclose 1, arrow-platform 1). Most are marker annotations (`@DslMarker`, `@RequiresOptIn`, `@SubclassOptInRequired` style) that have no behaviour for a Scala caller; Phase 210 plan 01 decides emit versus negative (see dashboard). |

### fe-other by sub-reason

| Sub-reason | Count | By module |
|---|---|---|
| extension property (has a receiver type) | 33 | arrow-optics 20 (`left`, `right`, `some`, `notNull`, `every`, ...: top-level `inline val` DSL properties), arrow-optics-reflect 7, arrow-atomic 3 (`AtomicInt.value`, `AtomicLong.value` and a sibling), arrow-core-serialization 1 (`nullable`), arrow-fx-stm 1 (`value`), arrow-fx-coroutines 1 (`errorOrNull`) |
| anything else | 0 | none |

### Annotation classes by module (18)

arrow-core: `PotentiallyUnsafeNonEmptyOperation`, `DelicateRaiseApi`, `ExperimentalRaiseAccumulateApi`, `ExperimentalTraceApi`, `RaiseDSL`. arrow-fx-coroutines: `ExperimentalRacingApi`, `ResourceDSL`, `ScopeDSL`, `ExperimentalAwaitAllApi`. arrow-annotations: `PotentiallyUnsafeCovariantOptic`, `optics`, `synthetic`. arrow-optics: `DelicateOptic`, `OpticsCopyMarker`. arrow-resilience: `SagaDSLMarker`, `SagaImplementation`. arrow-autoclose: `AutoCloseImplementation`. arrow-platform: `NonFlakyOnThisPlatform`.

### Intended-negatives candidates (none approved)

1. Arity > 22 function-typed operations (49 skips): only if the user prefers not to bridge `kotlin.jvm.functions.FunctionN` to Scala `FunctionXXL`.
2. Pure compile-time marker annotation classes (`@DslMarker`, opt-in markers): only if Phase 210 decides not to emit them.
3. Nothing else: the 66 retrofit diagnostics are a harness fix, not a negative.

## Stack findings (PR #121 head, not yet merged; for the owner of #101/#120/#121)

The stack removes 87 consumer value-class refusals (123 -> 36) and both non-public-constructor refusals, and the remaining 36 are still planned work. It also adds 9 runtime-backing skips (arrow-core 5, jackson 2, jackson2 2) and 9 failing tests:

- arrow-core: `NonEmptyList$package$.toNonEmptyListOrNull`, `wrapAsNonEmptyListOrNull` and the matching `NonEmptySet` functions expect `...)Larrow/core/NonEmptyList;` but the host declares `...)Ljava/util/List;`: a nullable value-class return over a reference underlying type erases to the underlying type, so the emitted descriptor is wrong.
- arrow-core-jackson and jackson2: "value-class erasure forwarder" for `NonEmptyListDeserializer.deserialize` and `NonEmptySetDeserializer.deserialize` skipped for a signature mismatch.
- Failing tests: 8 in `ArrowConsumerProofTest` (they assert zero runtime-backing skips on arrow-core-jvm) and `ArrowModuleCompileSmokeTest > arrow coverage does not regress` (the baseline still lists the labels the stack removed, so it needs a baseline update).

These belong to Phase 207 (value class in direct position) and should be fixed on the stack before it merges; they are not new unplanned causes of the library.

## Not verified

- What the emitted class loses when its `kotlin/Throwable` or `kotlin/FunctionN` supertype is skipped (cause read in code only).
- That adding `retrofit` and `okhttp` to the probe removes all 66 diagnostics (the POM check is conclusive for absence, the effect was not measured).
- The Scala-side mapping of arity > 22 function types; no spike was run.
- The fe-other `value` in arrow-atomic: two of the three declarations were confirmed in sources (`AtomicInt`, `AtomicLong`); the third was not looked up.
