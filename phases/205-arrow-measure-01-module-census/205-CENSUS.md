---
phase: 205-arrow-measure-01-module-census
plan: 04
requirements: [ARROW-01]
measured: 2026-11-15
---

# 205-CENSUS: Kettle on every io.arrow-kt module at Arrow 2.3.0

Source of every number: `~/gsd-dashboard/arrow-failures.json` (generated 2026-11-15 22:38), measured on `origin/main` `152a97f957c334c9ded64052a8ae05d3e44da0b4`, Arrow release 2.3.0 (`kettleArrowRelease`) for every census module. Raw dumps: one `consumer-<artifact>.txt` per module. No number is estimated; a dash means the lane has no such figure (excluded module).

## Per-module table (consumer lane, published jar)

| Module | Measured | Emitted | Refused | Front-end diagnostics | Classes skipped (front end) | Runtime-backing skips | Failed |
|---|---|---|---|---|---|---|---|
| arrow-annotations | yes | 1 | 0 | 6 | 3 | 0 | 0 |
| arrow-atomic | yes | 4 | 0 | 3 | 0 | 0 | 0 |
| arrow-autoclose | yes | 2 | 0 | 2 | 1 | 0 | 0 |
| arrow-cache4k | yes | 2 | 0 | 0 | 0 | 0 | 0 |
| arrow-collectors | yes | 9 | 0 | 0 | 0 | 0 | 0 |
| arrow-core | yes | 43 | 110 | 10 | 5 | 0 | 0 |
| arrow-core-high-arity | yes | 2 | 11 | 0 | 0 | 1 | 0 |
| arrow-core-jackson | yes | 27 | 2 | 0 | 0 | 0 | 0 |
| arrow-core-jackson2 | yes | 27 | 2 | 0 | 0 | 0 | 0 |
| arrow-core-result4k | yes | 1 | 0 | 0 | 0 | 0 | 0 |
| arrow-core-retrofit | yes | 6 | 0 | 66 | 0 | 0 | 0 |
| arrow-core-serialization | yes | 6 | 4 | 1 | 0 | 0 | 0 |
| arrow-eval | yes | 3 | 0 | 0 | 0 | 0 | 0 |
| arrow-exception-utils | yes | 3 | 0 | 0 | 0 | 0 | 0 |
| arrow-functions | yes | 4 | 0 | 3 | 0 | 48 | 0 |
| arrow-fx-coroutines | yes | 23 | 13 | 9 | 4 | 0 | 0 |
| arrow-fx-stm | yes | 17 | 0 | 3 | 0 | 1 | 0 |
| arrow-optics | yes | 29 | 0 | 24 | 2 | 1 | 0 |
| arrow-optics-compiler-plugin | no (excluded: compiler-plugin) | - | - | - | - | - | - |
| arrow-optics-compose | no (excluded: compose-runtime-not-on-maven-central) | - | - | - | - | - | - |
| arrow-optics-ksp-plugin | no (excluded: ksp-plugin) | - | - | - | - | - | - |
| arrow-optics-reflect | yes | 1 | 1 | 7 | 0 | 0 | 0 |
| arrow-platform | yes | 4 | 0 | 2 | 1 | 0 | 0 |
| arrow-raise-ktor-server | yes | 4 | 42 | 0 | 0 | 0 | 0 |
| arrow-raise-ktor-server-resources | yes | 2 | 12 | 0 | 0 | 0 | 0 |
| arrow-resilience | yes | 7 | 6 | 5 | 2 | 1 | 0 |
| arrow-resilience-ktor-client | yes | 6 | 0 | 0 | 0 | 0 | 0 |
| arrow-stack | no (excluded: bom) | - | - | - | - | - | - |
| arrow-version-catalog | no (excluded: catalog) | - | - | - | - | - | - |
| suspendapp | yes | 2 | 0 | 0 | 0 | 0 | 0 |
| suspendapp-ktor | yes | 1 | 0 | 0 | 0 | 0 | 0 |
| **Total (26 measured)** | | 236 | 203 | 141 | 18 | 52 | 0 |

Other lanes in the same file: `plugin-source` (vendored arrow-core sources) 39 emitted / 104 refused; `proof-tests` 32 tests, 0 failed.

Modules with an `ERROR` raw file (failed to resolve or derive): **none**. Excluded without a lane measurement: arrow-optics-compiler-plugin, arrow-optics-ksp-plugin, arrow-stack (BOM), arrow-version-catalog, arrow-optics-compose (`compose-runtime-not-on-maven-central`, exclusion awaits the user's confirmation).

## Causes per module

### consumer-arrow-annotations

- `annotation-class` (known): **3**
  - `arrow/optics/PotentiallyUnsafeCovariantOptic`: out of scope: ANNOTATION_CLASS/ENUM_ENTRY
  - `arrow/optics/optics`: out of scope: ANNOTATION_CLASS/ENUM_ENTRY
  - `arrow/synthetic`: out of scope: ANNOTATION_CLASS/ENUM_ENTRY

### consumer-arrow-atomic

- `fe-other` (known): **3**
  - `value`: extension property (has a receiver type) is not representable here

### consumer-arrow-autoclose

- `annotation-class` (known): **1**
  - `arrow/AutoCloseImplementation`: out of scope: ANNOTATION_CLASS/ENUM_ENTRY

### consumer-arrow-core

- `value-class` (known): **104**
  - `function arrow.core.NonEmptyCollection.toNonEmptySet`: arrow.core.NonEmptySet is a @JvmInline value class declaring its own type parameter(s); its direct parameter, return, receiver and property positions are not yet representable (only construction, memb
  - `function arrow.core.NonEmptyCollection.toNonEmptyList`: arrow.core.NonEmptyList is a @JvmInline value class declaring its own type parameter(s); its direct parameter, return, receiver and property positions are not yet representable (only construction, mem
  - `function arrow.core.NonEmptyCollection.distinct`: arrow.core.NonEmptyList is a @JvmInline value class declaring its own type parameter(s); its direct parameter, return, receiver and property positions are not yet representable (only construction, mem
- `reified` (known): **3**
  - `function arrow.core.Companion.catchOrThrow`: has a reified type parameter -- only reachable via kotlinc's own source inlining, which a Scala caller can never trigger; the compiled fallback method has no representable runtime shape
  - `function RaiseKt.catch`: has a reified type parameter -- only reachable via kotlinc's own source inlining, which a Scala caller can never trigger; the compiled fallback method has no representable runtime shape
- `value-class-ctor` (known): **2**
  - `class arrow.core.NonEmptyList`: its primary constructor is not public; construction is refused even though the class itself is represented -- only a public-constructor @JvmInline value class can be constructed from Scala
  - `class arrow.core.NonEmptySet`: its primary constructor is not public; construction is refused even though the class itself is represented -- only a public-constructor @JvmInline value class can be constructed from Scala
- `sealed-child` (known): **1**
  - `sealed class arrow.core.raise.Value`: its subclass(es) arrow.core.raise.RaiseAccumulate.Error, arrow.core.raise.RaiseAccumulate.Ok are declared inside another class body, which Kettle does not emit; it is emitted as an ordinary open type 
- `annotation-class` (known): **5**
  - `arrow/core/PotentiallyUnsafeNonEmptyOperation`: out of scope: ANNOTATION_CLASS/ENUM_ENTRY
  - `arrow/core/raise/DelicateRaiseApi`: out of scope: ANNOTATION_CLASS/ENUM_ENTRY
  - `arrow/core/raise/ExperimentalRaiseAccumulateApi`: out of scope: ANNOTATION_CLASS/ENUM_ENTRY

### consumer-arrow-core-high-arity

- `value-class` (known): **11**
  - `function NonEmptyList.zip`: arrow.core.NonEmptyList is a @JvmInline value class declaring its own type parameter(s); its direct parameter, return, receiver and property positions are not yet representable (only construction, mem
- `runtime-backing-skip-host-declares-a-different-signature` (NEW): **1**
  - `kettle: arrow/core/Iterable$package$.zip expected arrow/core/MapHighArityKt.zip(Ljava/util/Map;Ljava/util/Map;Ljava/util/Map;Ljava/util/Map;`: runtime-backing skip: host declares a different signature

### consumer-arrow-core-jackson

- `value-class` (known): **2**
  - `function arrow.integrations.jackson.module.NonEmptyListDeserializer.deserialize`: arrow.core.NonEmptyList is a @JvmInline value class declaring its own type parameter(s); its direct parameter, return, receiver and property positions are not yet representable (only construction, mem
  - `function arrow.integrations.jackson.module.NonEmptySetDeserializer.deserialize`: arrow.core.NonEmptySet is a @JvmInline value class declaring its own type parameter(s); its direct parameter, return, receiver and property positions are not yet representable (only construction, memb

### consumer-arrow-core-jackson2

- `value-class` (known): **2**
  - `function arrow.integrations.jackson.module.NonEmptyListDeserializer.deserialize`: arrow.core.NonEmptyList is a @JvmInline value class declaring its own type parameter(s); its direct parameter, return, receiver and property positions are not yet representable (only construction, mem
  - `function arrow.integrations.jackson.module.NonEmptySetDeserializer.deserialize`: arrow.core.NonEmptySet is a @JvmInline value class declaring its own type parameter(s); its direct parameter, return, receiver and property positions are not yet representable (only construction, memb

### consumer-arrow-core-retrofit

- `unresolved-classifier-on-the-classpath` (NEW): **59**
  - `retrofit2/Retrofit`: unresolved classifier on the classpath
  - `retrofit2/Call`: unresolved classifier on the classpath
  - `okhttp3/ResponseBody`: unresolved classifier on the classpath
- `unresolved-supertype-classifier-on-the-classpath` (NEW): **7**
  - `retrofit2/CallAdapter`: unresolved supertype classifier on the classpath
  - `retrofit2/Call`: unresolved supertype classifier on the classpath
  - `retrofit2/CallAdapter.Factory`: unresolved supertype classifier on the classpath

### consumer-arrow-core-serialization

- `value-class` (known): **4**
  - `function arrow.core.serialization.NonEmptyListSerializer.serialize`: arrow.core.NonEmptyList is a @JvmInline value class declaring its own type parameter(s); its direct parameter, return, receiver and property positions are not yet representable (only construction, mem
  - `function arrow.core.serialization.NonEmptyListSerializer.deserialize`: arrow.core.NonEmptyList is a @JvmInline value class declaring its own type parameter(s); its direct parameter, return, receiver and property positions are not yet representable (only construction, mem
  - `function arrow.core.serialization.NonEmptySetSerializer.serialize`: arrow.core.NonEmptySet is a @JvmInline value class declaring its own type parameter(s); its direct parameter, return, receiver and property positions are not yet representable (only construction, memb
- `fe-other` (known): **1**
  - `nullable`: extension property (has a receiver type) is not representable here

### consumer-arrow-functions

- `unresolved-supertype-classifier-on-the-classpath` (NEW): **3**
  - `kotlin/Function0`: unresolved supertype classifier on the classpath
  - `kotlin/Function1`: unresolved supertype classifier on the classpath
  - `kotlin/Function2`: unresolved supertype classifier on the classpath
- `runtime-backing-skip-host-declares-a-different-signature` (NEW): **48**
  - `kettle: arrow/core/Currying$package$.curried expected arrow/core/Currying.curriedEffect(Lkotlin/jvm/functions/Function23;)Lkotlin/jvm/functi`: runtime-backing skip: host declares a different signature
  - `kettle: arrow/core/Currying$package$.curriedEffect expected arrow/core/Currying.curriedEffect(Lkotlin/jvm/functions/Function23;)Lkotlin/jvm/`: runtime-backing skip: host declares a different signature
  - `kettle: arrow/core/Currying$package$.uncurried expected arrow/core/Currying.uncurriedEffect(Lkotlin/jvm/functions/Function1;)Lkotlin/jvm/fun`: runtime-backing skip: host declares a different signature

### consumer-arrow-fx

- `default-arg` (known): **13**
  - `function FlowExtensions.fixedRate`: omitting its defaulted parameter would produce the JVM signature fixedRate(JZ), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be su
  - `function ParZip.parZip`: omitting its defaulted parameter would produce the JVM signature parZip(Lkotlin/jvm/functions/Function2;Lkotlin/jvm/functions/Function2;Lkotlin/jvm/functions/Function4;Lkotlin/coroutines/Continuation;
  - `function Race2.raceN`: omitting its defaulted parameter would produce the JVM signature raceN(Lkotlin/jvm/functions/Function2;Lkotlin/jvm/functions/Function2;Lkotlin/coroutines/Continuation;), which another overload of the 
- `annotation-class` (known): **4**
  - `arrow/fx/coroutines/ExperimentalRacingApi`: out of scope: ANNOTATION_CLASS/ENUM_ENTRY
  - `arrow/fx/coroutines/ResourceDSL`: out of scope: ANNOTATION_CLASS/ENUM_ENTRY
  - `arrow/fx/coroutines/ScopeDSL`: out of scope: ANNOTATION_CLASS/ENUM_ENTRY
- `fe-other` (known): **1**
  - `errorOrNull`: extension property (has a receiver type) is not representable here

### consumer-arrow-fx-stm

- `fe-other` (known): **1**
  - `value`: extension property (has a receiver type) is not representable here
- `unresolved-supertype-classifier-on-the-classpath` (NEW): **2**
  - `kotlin/Throwable`: unresolved supertype classifier on the classpath
- `runtime-backing-skip-host-declares-no-such-member` (NEW): **1**
  - `kettle: expected arrow/fx/stm/STM.get(I)Ljava/lang/Object;, but that host declares no such member (the real operator method genuinely does n`: runtime-backing skip: host declares no such member

### consumer-arrow-optics

- `annotation-class` (known): **2**
  - `arrow/optics/DelicateOptic`: out of scope: ANNOTATION_CLASS/ENUM_ENTRY
  - `arrow/optics/OpticsCopyMarker`: out of scope: ANNOTATION_CLASS/ENUM_ENTRY
- `fe-other` (known): **20**
  - `left`: extension property (has a receiver type) is not representable here
  - `right`: extension property (has a receiver type) is not representable here
  - `every`: extension property (has a receiver type) is not representable here
- `runtime-backing-skip-host-declares-no-such-member` (NEW): **1**
  - `kettle: expected arrow/optics/typeclasses/Index.get(Ljava/lang/Object;)Larrow/optics/POptional;, but that host declares no such member (the `: runtime-backing skip: host declares no such member

### consumer-arrow-optics-reflect

- `reified` (known): **1**
  - `function Reflection.instance`: has a reified type parameter -- only reachable via kotlinc's own source inlining, which a Scala caller can never trigger; the compiled fallback method has no representable runtime shape
- `fe-other` (known): **7**
  - `lens`: extension property (has a receiver type) is not representable here
  - `optional`: extension property (has a receiver type) is not representable here
  - `every`: extension property (has a receiver type) is not representable here

### consumer-arrow-platform

- `annotation-class` (known): **1**
  - `arrow/platform/test/NonFlakyOnThisPlatform`: out of scope: ANNOTATION_CLASS/ENUM_ENTRY

### consumer-arrow-raise-ktor-server

- `reified` (known): **42**
  - `function arrow.raise.ktor.server.response.Companion.Response`: has a reified type parameter -- only reachable via kotlinc's own source inlining, which a Scala caller can never trigger; the compiled fallback method has no representable runtime shape
  - `function arrow.raise.ktor.server.response.Companion.payload`: has a reified type parameter -- only reachable via kotlinc's own source inlining, which a Scala caller can never trigger; the compiled fallback method has no representable runtime shape
  - `function arrow.raise.ktor.server.response.Companion.invoke`: has a reified type parameter -- only reachable via kotlinc's own source inlining, which a Scala caller can never trigger; the compiled fallback method has no representable runtime shape

### consumer-arrow-raise-ktor-server-resources

- `reified` (known): **12**
  - `function RoutingReceivingResources.patchOrRaise`: has a reified type parameter -- only reachable via kotlinc's own source inlining, which a Scala caller can never trigger; the compiled fallback method has no representable runtime shape
  - `function RoutingReceivingResources.postOrRaise`: has a reified type parameter -- only reachable via kotlinc's own source inlining, which a Scala caller can never trigger; the compiled fallback method has no representable runtime shape
  - `function RoutingReceivingResources.putOrRaise`: has a reified type parameter -- only reachable via kotlinc's own source inlining, which a Scala caller can never trigger; the compiled fallback method has no representable runtime shape

### consumer-arrow-resilience

- `sealed-child` (known): **3**
  - `sealed class arrow.resilience.State`: its subclass(es) arrow.resilience.CircuitBreaker.State.Closed, arrow.resilience.CircuitBreaker.State.HalfOpen, arrow.resilience.CircuitBreaker.State.Open are declared inside another class body, which 
  - `sealed class arrow.resilience.OpeningStrategy`: its subclass(es) arrow.resilience.CircuitBreaker.OpeningStrategy.Count, arrow.resilience.CircuitBreaker.OpeningStrategy.SlidingWindow are declared inside another class body, which Kettle does not emit
  - `sealed interface arrow.resilience.Decision`: its subclass(es) arrow.resilience.Schedule.Decision.Continue, arrow.resilience.Schedule.Decision.Done are declared inside another class body, which Kettle does not emit; it is emitted as an ordinary o
- `reified` (known): **3**
  - `function Schedule.retry`: has a reified type parameter -- only reachable via kotlinc's own source inlining, which a Scala caller can never trigger; the compiled fallback method has no representable runtime shape
  - `function Schedule.retryOrElse`: has a reified type parameter -- only reachable via kotlinc's own source inlining, which a Scala caller can never trigger; the compiled fallback method has no representable runtime shape
  - `function Schedule.retryOrElseEither`: has a reified type parameter -- only reachable via kotlinc's own source inlining, which a Scala caller can never trigger; the compiled fallback method has no representable runtime shape
- `annotation-class` (known): **2**
  - `arrow/resilience/SagaDSLMarker`: out of scope: ANNOTATION_CLASS/ENUM_ENTRY
  - `arrow/resilience/SagaImplementation`: out of scope: ANNOTATION_CLASS/ENUM_ENTRY
- `unresolved-supertype-classifier-on-the-classpath` (NEW): **1**
  - `kotlin/Throwable`: unresolved supertype classifier on the classpath
- `runtime-backing-skip-host-declares-no-such-member` (NEW): **1**
  - `kettle: expected arrow/resilience/SagaScope.invoke()Ljava/lang/Object;, but that host declares no such member (the real operator method genu`: runtime-backing skip: host declares no such member

## NEW causes (input of Phase 214)

Known seven: value class in direct position, non-public value-class constructor, reified, sealed child in a class, default-argument collision, annotation class, extension property (`fe-other`). Every Kettle construct label (MAP line) found in the 26 modules is one of the known ones. The new causes are therefore the front-end and runtime-backing categories that the dashboard had no name for (they were absent from the two-module census):

| Artifact | Cause | Count | Example |
|---|---|---|---|
| arrow-core-high-arity | runtime-backing skip: host declares a different signature | 1 | `kettle: arrow/core/Iterable$package$.zip expected arrow/core/MapHighArityKt.zip(Ljava/util/Map;Ljava` (runtime-backing skip: host declares a different signature) |
| arrow-core-retrofit | unresolved classifier on the classpath | 59 | `retrofit2/Retrofit` (ArrowEitherCallAdapter.kt) |
| arrow-core-retrofit | unresolved supertype classifier on the classpath | 7 | `retrofit2/CallAdapter` (ArrowEitherCallAdapter.kt) |
| arrow-functions | unresolved supertype classifier on the classpath | 3 | `kotlin/Function0` (composition-jvm.kt) |
| arrow-functions | runtime-backing skip: host declares a different signature | 48 | `kettle: arrow/core/Currying$package$.curried expected arrow/core/Currying.curriedEffect(Lkotlin/jvm/` (runtime-backing skip: host declares a different signature) |
| arrow-fx-stm | unresolved supertype classifier on the classpath | 2 | `kotlin/Throwable` (Impl.kt) |
| arrow-fx-stm | runtime-backing skip: host declares no such member | 1 | `kettle: expected arrow/fx/stm/STM.get(I)Ljava/lang/Object;, but that host declares no such member (t` (runtime-backing skip: host declares no such member) |
| arrow-optics | runtime-backing skip: host declares no such member | 1 | `kettle: expected arrow/optics/typeclasses/Index.get(Ljava/lang/Object;)Larrow/optics/POptional;, but` (runtime-backing skip: host declares no such member) |
| arrow-resilience | unresolved supertype classifier on the classpath | 1 | `kotlin/Throwable` (CircuitBreaker.kt) |
| arrow-resilience | runtime-backing skip: host declares no such member | 1 | `kettle: expected arrow/resilience/SagaScope.invoke()Ljava/lang/Object;, but that host declares no su` (runtime-backing skip: host declares no such member) |

Totals per NEW cause: runtime-backing skip: host declares a different signature = 49; unresolved classifier on the classpath = 59; unresolved supertype classifier on the classpath = 13; runtime-backing skip: host declares no such member = 3.

## Legacy-lane check (plan 205-04 must_have)

See 205-04-SUMMARY.md: arrow-core at `-PkettleArrowRelease=2.2.3` on `152a97f95` gives 43 emitted / 110 refused and its raw dump is identical (apart from the `LANE` line) to the 2026-11-15 dump of `f62c58ee1`; arrow-core at 2.3.0 gives the same 43 / 110 with identical lines.

## Spot checks against raw dumps

- arrow-core-retrofit: 59 + 7 `FE` lines with unresolved classifiers in `consumer-arrow-core-retrofit.txt` = 66 front-end diagnostics in the JSON.
- arrow-functions: 48 `SKIP` lines in the raw file = `runtime_backing_skips` 48.
- arrow-core: 110 `MAP` lines = refused 110 (104 + 3 + 2 + 1 by cause).

## Proposed final in-scope list: a question for the user

The final scope is the user's decision; this is the data, not a decision.

- 0 refusals, 0 front-end diagnostics, 0 skips (8): arrow-cache4k, arrow-collectors, arrow-core-result4k, arrow-eval, arrow-exception-utils, arrow-resilience-ktor-client, suspendapp, suspendapp-ktor.
- Only the known seven causes (12): arrow-annotations, arrow-atomic, arrow-autoclose, arrow-core, arrow-core-jackson, arrow-core-jackson2, arrow-core-serialization, arrow-fx, arrow-optics-reflect, arrow-platform, arrow-raise-ktor-server, arrow-raise-ktor-server-resources.
- At least one NEW cause (6): arrow-core-high-arity, arrow-core-retrofit, arrow-functions, arrow-fx-stm, arrow-optics, arrow-resilience.
- Failed to resolve or derive: none.
- Excluded: arrow-stack, arrow-version-catalog, arrow-optics-compiler-plugin, arrow-optics-ksp-plugin, arrow-optics-compose.

Questions: (1) keep all 26 measured modules in scope, or drop the ones whose only finding is a NEW cause outside Kettle's engine (for example arrow-core-retrofit, where `retrofit2` classes are reported unresolved on the classpath)? (2) confirm the optics-compose exclusion? (3) are the Phase 206 (whole-surface scalac, Gradle/sbt/Mill) paths required for every in-scope module or only for a sample?
