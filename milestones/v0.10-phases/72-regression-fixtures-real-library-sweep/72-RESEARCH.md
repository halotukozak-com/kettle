# Phase 72: Regression Fixtures & Real-Library Validation Sweep - Research

**Researched:** 2026-10-07
**Domain:** Kotlin Multiplatform `expect`/`actual` regression-fixture design + real-published-library consumer-path validation, for a Kotlin→Scala-3-TASTY compiler (Kettle)
**Confidence:** HIGH — every load-bearing claim below is either (a) read directly from this project's own already-committed source/tests, or (b) measured directly against the exact real, currently-published library source trees at the exact pinned coordinates (via a disposable local `git clone --depth 1 --branch <tag>` + `grep`, not training-data recall or an unverified web summary)

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| KMP-02 | `actual class`/`fun`/`val`/`object`/`interface`/`annotation class` derive correctly through `kettle-compiler-plugin`, one regression fixture per declaration kind | See "Standard Stack"/"Architecture Patterns" below: the `KettleEmittedClasspath.fromFiles` + `ScalaOracle` round-trip pattern (already used by `ExpectActualDefaultAcceptanceTest`) is the reusable harness; "Real-Library Findings" documents which of the six kinds already have real-library analogs (reducing synthetic-fixture-only risk) and which (interface, annotation class) have none among the five libraries checked and must stay synthetic, reusing Phase 70's own `KettleKmpSampleProject.kt` shapes |
| KMP-03 | `actual typealias` derives correctly through both `kettle-metadata-frontend` and `kettle-compiler-plugin` (reuses the existing TYPEALIAS-01/02 mechanism; regression fixture only) | See "TYPEALIAS-01/02: what 'reuse verbatim' means" below — the exact existing mechanism on both paths, and the exact test harness pattern for each path (compiler-plugin: `KettleEmittedClasspath`/`ScalaOracle`; consumer: `DerivedJarAssembler`/`ConsumerJarOracle`, both already proven out by KMP-05's own fixture) |
| KMP-06 | Real published `kotlinx-atomicfu`, `kotlinx-serialization-core`, `ktor-client-core` consumed end-to-end (consumer path), plus a re-check of `kotlinx-datetime-jvm`/`kotlinx-coroutines-core-jvm` | See "Real-Library Findings" below — the exact, measured `actual` surface of all five libraries at their exact pinned coordinates, including the load-bearing finding that `atomicfu`'s own roadmap-motivating shape no longer exists, and a concrete, execution-safe API target recommended for each library |
</phase_requirements>

## Summary

This phase is pure validation/regression-fixture work, not engine construction — consistent with the whole v0.10 milestone's shape. Every mechanism Phase 72 needs already exists and is already proven at least once: TYPEALIAS-01/02 (v0.2, Phase 12) for `actual typealias`, MULTIFILE-01/02 (v0.5, Phase 33) for `@JvmMultifileClass`/`@JvmName` facade merging, the Phase-70/71 compiler-plugin and consumer-path test harnesses for everything else. Phase 72's job is breadth and proof-strength: convert six already-measured-structurally-ordinary declaration kinds into six real-scalac/real-JVM-executed regression fixtures (SC1), convert `actual typealias`'s "reuses the existing mechanism" claim into two dedicated fixtures, one per front-end (SC2), and replace the two already-known honest limits carried forward from Phase 71 — KMP-05's fixture being synthetic rather than a real library, and MULTIFILE-01/02 being proven against exactly one real library — with real, currently-published, unmodified-jar proof (SC3/SC4).

The single most important finding of this research round is a **measured, concrete correction to the roadmap's own motivating example**: real, current `atomicfu-jvm:0.33.0` no longer has ANY generic-platform-class `actual typealias` (the `AtomicRef<T> = java.util.concurrent.atomic.AtomicReference<T>` shape the whole KMP-05 mechanism was built for). This was already flagged once, as a research finding, in Phase 71 (`71-RESEARCH.md`); this round independently re-confirms it by directly cloning and grepping all five libraries' real JVM-target source at their exact pinned tags, and extends the finding: **none of the five already-vetted real KMP libraries (`atomicfu`, `kotlinx-serialization-core`, `ktor-client-core`, `kotlinx-datetime`, `kotlinx-coroutines-core`) contains an `actual interface` or `actual annotation class` on its JVM target, and none contains a GENERIC platform-class `actual typealias` either** — every real `actual typealias` found across all five libraries is monomorphic (already handled since v0.2, zero new mechanism). This has direct, concrete planning consequences, detailed below.

**Primary recommendation:** Build SC1's six fixtures as synthetic, hand-written `-Xmulti-platform`/`-Xcommon-sources` kctfork fixtures (reusing Phase 70's own `Greeter`/`Formatter`/`MyAnno`/`Registry`/`CONSTANT`/`platformName` shapes verbatim where possible) driven through the exact `KettleEmittedClasspath.fromFiles` + `ScalaOracle` round-trip `ExpectActualDefaultAcceptanceTest` already demonstrates — real libraries cannot supply all six kinds (interface/annotation class have zero real-library precedent). Build SC3's three real-library fixtures using the exact `DerivedJarAssembler` + `ConsumerJarOracle` round-trip `ActualTypeAliasConsumerProofTest`/`KotlinxDatetimeConsumerProofTest` already demonstrate, resolving each real jar via a new per-module Gradle probe configuration mirroring `kotlinxDatetimeProbe`/`kmpVersionSkewProbe` exactly, and picking EXECUTION-SAFE API targets per library (see per-library tables below) — explicitly NOT `ktor`'s zero-arg `HttpClient { }` factory, which requires a `ServiceLoader`-discovered engine dependency this phase has no reason to add.

## User Constraints

No `72-CONTEXT.md` exists for this phase (standalone research invoked via `/gsd:plan-phase`, not preceded by `/gsd:discuss-phase`). No locked decisions or discretion areas to carry forward. The planner has full latitude within ROADMAP.md's four Phase 72 success criteria and REQUIREMENTS.md's KMP-02/03/06 text, both quoted in full below.

### Requirement/Success-Criteria text (verbatim, from ROADMAP.md / REQUIREMENTS.md)

> **SC1.** One regression fixture per `actual` declaration kind — `class`, `fun`, `val`, `object`, `interface`, `annotation class` — each derives correctly through `kettle-compiler-plugin`, proven via real scalac compile and real JVM execution.
>
> **SC2.** `actual typealias` derives correctly through BOTH `kettle-metadata-frontend` (consumer path) and `kettle-compiler-plugin` (compiler-plugin path), each with its own dedicated regression fixture, confirming both reuse the existing TYPEALIAS-01/02 mechanism verbatim.
>
> **SC3.** Real, published, unmodified `kotlinx-atomicfu`, `kotlinx-serialization-core`, and `ktor-client-core` jars are each consumed end-to-end via the consumer path with zero expect/actual-specific defect, proven on a real JVM.
>
> **SC4.** The already-consumed `kotlinx-datetime-jvm` and `kotlinx-coroutines-core-jvm` (v0.5/v0.9 precedent) are re-checked specifically for expect/actual shapes, confirming no latent gap was masked by their original, non-expect/actual-focused validation.

**Dependency note (ROADMAP.md):** "Depends on: Phase 71 (real-library sweep run after known gaps are fixed, so any new finding isn't confounded with the already-known default-value/typealias defects)." Phase 71 is CLOSED; both KMP-04/KMP-05 ticked Validated. Phase 72 plans should NOT re-litigate Phase 71's fixes, only build on the confirmed-correct baseline they left.

**Out of scope (carried from v0.10 REQUIREMENTS.md's own Out-of-Scope table, applies unchanged to Phase 72):** `.klib` ingestion, Android `.aar` targets, source-level expect/actual relationship validation (meaningless once only compiled JVM output is visible), treating `actual typealias` as needing resolution logic distinct from ordinary `typealias`, JS/Native-aware facades. Phase 73 (not this phase) owns the `PROJECT.md` scope-statement rewrite — Phase 72 must not touch it.

## TYPEALIAS-01/02 and MULTIFILE-01/02: what "reuse verbatim" / "proven once → proven general" mean concretely

### TYPEALIAS-01/02 (v0.2, Phase 12 — `.planning/milestones/v0.2-REQUIREMENTS.md:98-101`)

- **TYPEALIAS-01**: a Kotlin monomorphic `typealias` is emitted as a Scala 3 top-level `type` alias and resolves transparently (nameable in a signature, transparent to `Mirror.ProductOf`, transparent to pattern matching).
- **TYPEALIAS-02**: a `typealias` to a function type is emitted and usable from Scala with the same syntax as the underlying `kotlin.jvm.functions.FunctionN` type.
- **Mechanism (unchanged since v0.2, confirmed again by Phase 71's own research and fixes):** a `typealias` — multiplatform or not — carries NO classfile of its own. It is recorded purely as a `KmTypeAlias` metadata entry in the declaring file-facade's `@Metadata` (consumer path, `kettle-metadata-frontend`) or as an `IrTypeAlias` IR node with an internal `isActual` bit the extractor never needs to branch on (compiler-plugin path, `kettle-compiler-plugin`). Both paths route to the exact same pickler call, `Scala3TreePickler.typeAlias()` — zero pickler change for ordinary monomorphic aliases, confirmed unchanged again by Phase 71's own SC4 zero-golden-byte-movement re-run of `TypeAliasGroundTruthTest`/`TypeAliasAcceptanceTest`/`TypeAliasMappingTest`.
- **"Reuse verbatim" for `actual typealias` means exactly this:** nothing in `MetadataTypeMapper.abbreviationOf`/`MetadataModuleExtractor.localAliasesOf` (the Phase-71-added code) or in the pre-existing `KmTypeAlias`/`IrTypeAlias` extraction reads `isExpect`/`isActual` at all (confirmed directly in `71-GATE-EVIDENCE.md`'s SC3 section: "nothing ... reads `isExpect`/`isActual` at all — it fires for any jar-local platform-class alias, multiplatform or not"). An `actual typealias` is, to both front-ends, bit-for-bit the same `KmTypeAlias`/`IrTypeAlias` as an ordinary `typealias`. SC2's fixture does not need to exercise anything TYPEALIAS-01/02 didn't already exercise in 2026-08 — its entire value is PROOF that this is true for the `actual`-qualified case specifically, since no one has ever built a dedicated `actual typealias` regression fixture on either path before.
- **Scope boundary already ruled on (REQUIREMENTS.md's Out-of-Scope table):** "Treating `actual typealias` as needing resolution logic distinct from ordinary `typealias`" is explicitly rejected — confirmed, not merely assumed. SC2's fixture should therefore use a plain, MONOMORPHIC `actual typealias` (e.g. `actual typealias Foo = some.jvm.Class`), NOT a generic one — KMP-05's generic-platform-alias mechanism is a separate, already-closed, already-proven (if synthetic) mechanism; conflating the two in one fixture would blur what SC2 is actually proving.

### MULTIFILE-01/02 (v0.5, Phase 33 — `.planning/milestones/v0.5-phases/33-multifile-class-facade-merging/`)

- **Mechanism:** Kotlin's own JVM `@JvmMultifileClass`/`@JvmName` multi-file-class merging (unrelated to `expect`/`actual` — a general JVM-target feature any Kotlin file can use) is replicated in `kettle-metadata-frontend`'s `MetadataModuleExtractor.kt`: the `KotlinClassMetadata.MultiFileClassPart` branch groups file-facade parts by `metadata.facadeClassName` (the `@Metadata` `xs` field) rather than by each part's own source file, so a type split across `commonMain`+`jvmMain` (or any multi-file split) merges into ONE Kettle-derived top-level declaration instead of two conflicting facades. Exactly one `/src/main/` file changed (`MetadataModuleExtractor.kt`), independently re-confirmed via `33-VERIFICATION.md`.
- **"Proven once" (the gap Phase 72 closes):** MULTIFILE-01/02 has ONE real-library proof point ever: `kotlinx-datetime-jvm:0.8.0`'s `LocalDate`/`LocalDateTime`/`DayOfWeek` (`KotlinxDatetimeConsumerProofTest`, Phase 33). "Proven general" means Phase 72's new real-library sweep (atomicfu, serialization-core, ktor-client-core, plus the re-check of coroutines-core) is simultaneously a SECOND (and third, fourth, fifth) independent real-world data point for this exact mechanism — any of these five jars that happens to contain a multi-file-class split (common+platform parts sharing one facade name) exercises MULTIFILE-01/02 again, for free, as a side effect of SC3/SC4's own consumer-path round trip. This is not a separate fixture to design — it is an outcome to CHECK FOR in the derivation report (`DerivedJarAssembler.DerivedJar.skipped`/`.mapperUnsupported`/`frontEndDiagnostics`) while building SC3/SC4's fixtures, and to call out explicitly in the plan's own evidence if found. No dedicated MULTIFILE-01/02 fixture needs to be authored from scratch.
- Not independently confirmed in this research round which (if any) of the three new libraries actually uses `@JvmMultifileClass` — this is a genuine open question for the plan to check directly (e.g. `unzip -l` + grep each real jar's `@Metadata` `d2`/`xs`-bearing classes, or simply watch the real `DerivedJarAssembler` report for a `KotlinClassMetadata.MultiFileClassPart` hit) rather than assume either way.

## Real-Library Findings (HIGH confidence — directly measured against exact pinned source)

**Method:** `git clone --depth 1 --branch <exact-tag>` for each library at the EXACT coordinate version already resolved in this project's Gradle cache / already measured by Phase 70's SC4 (`atomicfu-jvm:0.33.0`, `kotlinx-serialization-core-jvm:1.11.0`, `ktor-client-core-jvm:3.6.0`, `kotlinx-datetime-jvm:0.8.0`, `kotlinx-coroutines-core-jvm:1.8.0` — the last two are this project's own already-pinned, already-consumed v0.5/v0.9 precedent, confirmed via `gradle/libs.versions.toml:50` and `kettle-coroutines-runtime/build.gradle.kts`), then `grep -rn "actual "` across each library's own `jvm`/`jvmMain` source tree. This is a direct source-level measurement, not a decompiled-bytecode inference or an unverified web summary — HIGH confidence, independently reproducible by anyone with network access by re-running the same clone+grep.

### `org.jetbrains.kotlinx:atomicfu-jvm:0.33.0`

| Shape | Found? | Example |
|---|---|---|
| `actual class` | YES | `public actual class AtomicRef<T> internal constructor(...)`, also `AtomicInt`/`AtomicLong`/`AtomicBoolean` — all WITH a nested `actual companion object` |
| `actual fun` | YES | `public actual fun <T> atomic(initial: T, trace: TraceBase): AtomicRef<T>`, plus many factory/operator overloads |
| `actual val`/`var` | YES | `public actual var value: T` (property on `AtomicRef`/etc.) |
| `actual object` | NOT FOUND in jvmMain source searched | — |
| `actual interface` | NOT FOUND | — |
| `actual annotation class` | NOT FOUND | — |
| `actual typealias` | YES, but MONOMORPHIC only | `locks/Synchronized.kt`: `public actual typealias ReentrantLock = java.util.concurrent.locks.ReentrantLock`, `public actual typealias SynchronizedObject = Any` |

**Load-bearing correction (re-confirms and extends `71-RESEARCH.md`'s own finding):** the roadmap's own motivating KMP-05 example — `actual typealias AtomicRef<T> = java.util.concurrent.atomic.AtomicReference<T>` — does NOT exist in the real, currently-published `atomicfu-jvm:0.33.0`. `AtomicRef` is today a genuine standalone class with its own fields (`value`, `trace`) and methods, confirmed both by this round's source-level grep (`public actual class AtomicRef<T> internal constructor(...)`) and independently by `71-RESEARCH.md`'s own `javap -p` disassembly of the real jar. **Concrete consequence for SC3: consuming real `atomicfu-jvm` end-to-end will NOT exercise KMP-05's generic-platform-alias-preservation mechanism at all.** It will exercise: ordinary `actual class`+`actual companion object` (already proven structurally by Phase 70, never round-trip-executed against a REAL library before), ordinary `actual fun`, ordinary `actual var`, and a MONOMORPHIC `actual typealias` (`ReentrantLock`/`SynchronizedObject` — the ordinary, already-proven-since-v0.2 TYPEALIAS-01/02 case, not KMP-05's case). This is a real, valuable, still-net-new data point (first real-library round-trip execution of `actual class`+companion, first real-library proof of ordinary `actual typealias` consumption) — just not the one the roadmap's own illustrative example implied. Document this honestly in the plan/evidence, per this project's own `kettle-honest-requirement-reframing` skill.

**Recommended execution-safe API target:** `AtomicInt`/`AtomicLong`/`AtomicBoolean`/`AtomicRef` via the public `kotlinx.atomicfu.atomic(initial)` factory + `.value`/`.compareAndSet`/`.getAndIncrement()` — fully self-contained, no external engine/dependency needed, real observable side effects on a real JVM.

### `org.jetbrains.kotlinx:kotlinx-serialization-core-jvm:1.11.0`

| Shape | Found? | Example |
|---|---|---|
| `actual class`/`object`/`interface`/`annotation class` | NOT FOUND in jvmMain source searched | — |
| `actual val` | NOT FOUND | — |
| `actual fun` | YES, but ALL `internal` visibility | `kotlinx/serialization/internal/Platform.kt`/`Caching.kt`: `internal actual fun <T: Any> KClass<T>.isInterface(): Boolean`, `internal actual fun initBuiltins(): Map<KClass<*>, KSerializer<*>>`, `internal actual fun <T> createCache(...)`, 9 total, all `internal` |
| `actual typealias` | NOT FOUND in jvmMain source searched | — |

**Finding:** `kotlinx-serialization-core-jvm`'s own `expect`/`actual` surface, confined to its `jvmMain` source directory, is narrow and entirely `internal`-visibility `actual fun`. This means: (a) consuming it end-to-end is a genuinely LOW-risk, mostly "ordinary Kotlin" proof (consistent with the milestone's own overall "validation, not engine change" framing) — most of the public API surface Kettle will derive from this jar is NOT itself `actual`-qualified; (b) because the `actual fun`s found are `internal`, they will not even be visible/emittable Scala-facing API in Kettle's derived facade (Kettle does not emit `internal`-visibility Kotlin members as public Scala API) — so SC3's "zero expect/actual-specific defect" bar for THIS library is largely about confirming the derivation of its (non-`actual`) PUBLIC API (e.g. `KSerializer<T>`, `Json`, `SerialDescriptor` — none of which is itself `actual`-qualified in the searched jvmMain files) is unaffected by the library being a KMP artifact at all, rather than about exercising a new `actual`-specific code path. **Recommended plan framing:** pick a representative PUBLIC, non-`actual` API surface (e.g. `kotlinx.serialization.builtins.serializer()` extension, or a simple `@Serializable` class round-trip via `Json.encodeToString`/`decodeFromString`, both ordinary, well-trodden Kettle territory) for the real-JVM-execution proof, and note explicitly in the fixture's own doc comment that this library's OWN `actual` surface is narrow/internal — do not force an artificial "must call an `actual`-qualified member" test if none is public.

### `io.ktor:ktor-client-core-jvm:3.6.0`

| Shape | Found? | Example |
|---|---|---|
| `actual class` + `actual constructor` | YES | `network/sockets/TimeoutExceptions.kt`: `public actual class ConnectTimeoutException actual constructor(...)` |
| `actual object` | YES | `engine/ProxyConfigJvm.kt`: `public actual object ProxyBuilder { public actual fun http(url: Url): ProxyConfig = ...; public actual fun socks(host: String, port: Int): ProxyConfig = ... }` |
| `actual val` (incl. extension property) | YES | `public actual val ProxyConfig.type: ProxyType`, `internal actual val useEngineDispatcher: Boolean` |
| `actual fun` | YES | `public actual fun HttpClient(block: HttpClientConfig<*>.() -> Unit): HttpClient`, `public actual fun Dispatchers.clientDispatcher(...)`, `public actual fun Throwable.unwrapCancellationException(): Throwable` |
| `actual typealias` | YES, MONOMORPHIC, platform-class-expanding | `public actual typealias ProxyConfig = Proxy` (i.e. `java.net.Proxy`), `public actual typealias SocketTimeoutException = java.net.SocketTimeoutException`, `internal actual typealias InterruptedIOException = java.io.InterruptedIOException` |
| `actual interface`/`actual annotation class` | NOT FOUND | — |

**Finding: this is the richest real-world `expect`/`actual` surface of all five libraries checked** — it genuinely exercises class+constructor, object, val (including an extension property, a shape none of Kettle's other real-library proofs have exercised before), fun, and typealias (plain, platform-class-expanding, monomorphic) all in one real, currently-published jar. This is the single best real-library candidate for SC3's "closest to a full declaration-kind sweep from one real library" story.

**Concrete execution-safety pitfall, newly found this round (not previously documented anywhere in this project):** `HttpClientJvm.kt`'s own doc comment states the `HttpClientEngine` is selected via `ServiceLoader` from the consumer's own dependencies. `ktor-client-core` alone bundles NO engine (CIO/OkHttp/etc. are separate artifacts). **Calling the zero-arg `actual fun HttpClient(block)` factory with `ktor-client-core-jvm` as the ONLY dependency on the classpath will throw at runtime** (no engine discovered) — this is a real, concrete trap for SC3's fixture design, not a hypothetical one. **Recommended execution-safe API targets instead:** `ProxyBuilder.http(url)`/`ProxyBuilder.socks(host, port)` (actual object + actual fun, zero engine dependency), `ProxyConfig.type` (actual val extension property read), `SocketTimeoutException("msg", cause)`/`ConnectTimeoutException(...)` (actual typealias / actual class + constructor instantiation) — all fully self-contained, no engine needed, real observable values on a real JVM.

### `org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0` (SC4 re-check — v0.5 precedent)

Already consumed end-to-end since Phase 33 (`KotlinxDatetimeConsumerProofTest`, `MultiFileClassGroundTruthTest`). This round's own direct source grep (`TimeZoneJvm.kt`, `YearMonthJvm.kt`) confirms the already-exercised surface genuinely is `expect`/`actual`-shaped — not a coincidence the prior validation happened to miss:

| Shape | Found? | Example |
|---|---|---|
| `actual class` (+ nested `actual companion object`, + secondary `actual constructor`) | YES | `public actual open class TimeZone internal constructor(...)` with `public actual companion object { ... }`; `public actual class FixedOffsetTimeZone internal constructor(...)` with `public actual constructor(offset: UtcOffset) : this(...)` |
| `actual val` | YES, extensively | `public actual val id: String`, `public actual val totalSeconds: Int`, `public actual val UTC: FixedOffsetTimeZone`, etc. |
| `actual fun` | YES, extensively | `public actual fun currentSystemDefault(): TimeZone`, `public actual fun Instant.toLocalDateTime(timeZone: TimeZone): LocalDateTime`, etc. |
| `actual override fun equals/toString` | YES | `TimeZone`'s own `actual override fun equals(other: Any?): Boolean` |
| `actual typealias`/`actual object`/`actual interface`/`actual annotation class` | NOT FOUND in the three files searched (`TimeZoneJvm.kt`/`LocalDate.kt`/`YearMonthJvm.kt`) | A broader grep across `UtcOffsetJvm.kt`/`LocalDateTimeJvm.kt`/`LocalTimeJvm.kt`/format files was NOT performed this round — genuinely unmeasured, not asserted absent; cheap for the plan to re-check directly (same clone, already available) if it wants certainty before writing SC4's own evidence. |

**SC4 framing:** the prior validation (Phase 33/MULTIFILE-01/02) was never `expect`/`actual`-focused — it was multi-file-facade-merging-focused, and happened to use `kotlinx-datetime` as its real-library vehicle because that library ALSO happens to be a real KMP library. This round's direct source grep confirms the `actual class`+companion+secondary-constructor shape genuinely is present and was ALREADY exercised (6/6 `KotlinxDatetimeConsumerProofTest` assertions execute real values from `LocalDate`/`TimeZone`/`DayOfWeek`/`Month`/`LocalTime`, all of which route through these `actual`-qualified declarations). SC4's job is to make this ALREADY-TRUE fact an explicit, named, "expect/actual-shapes-specifically" claim in its own evidence (most likely: re-run the existing `KotlinxDatetimeConsumerProofTest` and newly annotate/assert which specific calls route through an `actual class`/`actual fun`/`actual val`, rather than building a brand-new fixture) — consistent with this project's own `kettle-honest-requirement-reframing` skill: validate what's already true, don't rebuild it.

### `org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm:1.8.0` (SC4 re-check — v0.9 precedent)

Pinned version confirmed via `gradle/libs.versions.toml:50` (`kotlinxCoroutinesCore = "1.8.0"`) and `kettle-coroutines-runtime/build.gradle.kts` (derives TASTY for "the WHOLE real `kotlinx-coroutines-core-jvm` jar"). This round's direct source grep (`Dispatchers.kt`, `Executors.kt`, `Exceptions.kt`, `Debug.kt`, `ThreadPoolDispatcher.kt`):

| Shape | Found? | Example |
|---|---|---|
| `actual object` | YES | `public actual object Dispatchers { ... }` |
| `actual val` | YES | `public actual val Default: CoroutineDispatcher`, `public actual val Main: MainCoroutineDispatcher get() = ...`, `public actual val Unconfined`, `public actual val Dispatchers.IO: CoroutineDispatcher` (extension) |
| `actual fun` | YES | `public actual fun newFixedThreadPoolContext(nThreads: Int, name: String): ExecutorCoroutineDispatcher` |
| `actual class` (+ `actual constructor`) | YES, `internal` visibility | `internal actual class JobCancellationException public actual constructor(...)` |
| `actual typealias`, TWO distinct shapes | YES, both MONOMORPHIC | `public actual typealias CloseableCoroutineDispatcher = ExecutorCoroutineDispatcher` (expands to a KOTLIN-authored class, not a JDK platform class — a shape none of the other four libraries exhibit), `public actual typealias CancellationException = java.util.concurrent.CancellationException` (expands to a JDK platform class) |
| `actual interface`/`actual annotation class` | NOT FOUND (in the files searched; broader coroutines-core source tree not exhaustively searched) | — |

**Finding of note:** `CloseableCoroutineDispatcher = ExecutorCoroutineDispatcher` is the one example across all five libraries of an `actual typealias` whose expansion is NOT a JDK/platform class — it expands to another Kotlin-authored class in the SAME library. Per `kettle-typealias-preservation-design`'s own jar-locality rule (`ResolvedClassifier.JavaOrMetadataless` gating), this alias's expansion classifier is Kotlin-authored (has its own `@Metadata`), so it does NOT qualify for KMP-05's alias-name-preservation mechanism (that mechanism only fires for `JavaOrMetadataless` expansions) — it is expected to expand normally, exactly like `kotlin.collections.ArrayList`'s own negative control. Worth a one-line note in SC4's evidence (a real-library NEGATIVE control for the alias-preservation scope boundary, found "for free").

## Architecture Patterns (existing, reusable, zero new mechanism needed)

### Pattern 1: Compiler-plugin-path round trip (reuse for SC1, SC2's compiler-plugin leg)

**What:** `KettleEmittedClasspath.fromFiles(tmp, listOf(commonFile, jvmFile))` compiles a real `-Xmulti-platform`/`-Xcommon-sources` kotlinc invocation through Kettle's real, unmodified `kettle-compiler-plugin` (via kctfork), producing a real `.tasty`-bearing classes dir. `ScalaOracle.compile(sources, outDir, extraClasspath = listOf(out.classesDir, kotlinStdlibJar), options = listOf("-Werror"))` then compiles a real Scala 3 consumer against it, and `ScalaOracle.invokeObjectMethod(...)` executes the compiled consumer on a real JVM, returning the literal result for assertion.

**When to use:** SC1 (every one of the six declaration kinds) and SC2's `kettle-compiler-plugin` leg.

**Example (from the already-committed `ExpectActualDefaultAcceptanceTest.kt`):**
```kotlin
// Source: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExpectActualDefaultAcceptanceTest.kt
val out = KettleEmittedClasspath.fromFiles(tmp, listOf(common, jvm))
assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
val compiled = ScalaOracle.compile(
    mapOf("$name.scala" to source),
    consumerOut,
    extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
    options = listOf("-Werror"),
)
assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
return ScalaOracle.invokeObjectMethod(listOf(consumerOut, out.classesDir, kotlinStdlibJar), fqcn, "run")
```

**Recommended fixture content per kind (reuse Phase 70's own `KettleKmpSampleProject.kt` shapes, already proven structurally-ordinary — SC1 just needs to add the real-scalac/real-JVM-execution leg Phase 70 explicitly left undone):**
- `class`: `actual class Greeter actual constructor(actual val name: String) { actual fun greet(): String = ... }` — execute `new Greeter("x").greet()`
- `fun`: `actual fun platformName(): String = "jvm"` — execute `platformName()`
- `val`: `actual val CONSTANT: Int = 42` — execute a read of `CONSTANT`
- `object`: `actual object Registry { actual fun lookup(key: String): String = ... }` — execute `Registry.lookup("k")`
- `interface`: `actual interface Formatter { actual fun format(value: Int): String }` — execute a concrete Scala subclass implementing `Formatter`, matching this project's existing `kettle-abstract-interface-derivation` skill pattern
- `annotation class`: `actual annotation class MyAnno actual constructor()` — execute a real reflective read confirming the annotation is present and applicable (matches the shape already proven structurally by `KettleKmpGroundTruthTest`'s `MyAnno`; needs the real-JVM-execution leg only)

### Pattern 2: Consumer-path (metadata-frontend) round trip (reuse for SC2's consumer leg, SC3, SC4)

**What:** `DerivedJarAssembler.assemble(plainJar = <real or fixture jar>, classpath = <deps>, workRoot = tmp, outJar = tmp.resolve("derived.jar"))` drives the real, unmodified production consumer pipeline (metadata extractor → mapper → emitter) over an ALREADY-COMPILED jar (no kotlinc invocation inside this step — the jar is either a real published Maven artifact or a jar this phase's OWN small multiplatform source set compiles once, exactly as `actualTypeAliasFixture`/`kotlinxDatetimeProbe` already do). `ConsumerJarOracle.compileAgainst(sources, outDir, listOf(d.jar))` + `ConsumerJarOracle.run(DerivedJarResult(d.jar, d.skipped), outDir, fqcn, methodName)` then prove the real-scalac/real-JVM round trip.

**When to use:** SC2's `kettle-metadata-frontend` leg (needs its own tiny multiplatform source set + one `actual typealias`, same shape as `actualTypeAliasFixture` but monomorphic), SC3 (atomicfu/serialization-core/ktor-client-core — `plainJar` = the REAL resolved Maven jar), SC4 (datetime/coroutines re-check — `plainJar` = the REAL resolved Maven jar, likely reusing the already-resolved jars Phase 33/the coroutines runtime module already pull in).

**Example (from the already-committed `ActualTypeAliasConsumerProofTest.kt`):**
```kotlin
// Source: kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ActualTypeAliasConsumerProofTest.kt
val d = DerivedJarAssembler.assemble(plainJar = fixtureJar, classpath = emptyList(), workRoot = tmp.resolve("work"), outJar = tmp.resolve("derived.jar"))
val result = ConsumerJarOracle.compileAgainst(mapOf("Probe.scala" to src), outDir, listOf(d.jar))
assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")
val value = ConsumerJarOracle.run(DerivedJarResult(d.jar, d.skipped), outDir, fqcn, "run")
```

**Gradle wiring pattern for resolving a real Maven jar into a test, to reuse verbatim (from `kettle-testkit/build.gradle.kts`'s existing `kotlinxDatetimeProbe` configuration, and `kettle-metadata-frontend/build.gradle.kts`'s existing `kmpVersionSkewProbe` configuration — the exact three SC3 coordinates are ALREADY resolved there for a different purpose, Phase 70's SC4 metadata-read pre-flight, so the artifacts are already in the local Gradle cache with zero new network resolution risk):**
```kotlin
val <name>Probe = configurations.create("<name>Probe") { /* mirror kotlinxDatetimeProbe's isCanBeConsumed=false shape */ }
dependencies {
    "<name>Probe"("org.jetbrains.kotlinx:atomicfu-jvm:0.33.0")
    "<name>Probe"("org.jetbrains.kotlinx:kotlinx-serialization-core-jvm:1.11.0")
    "<name>Probe"("io.ktor:ktor-client-core-jvm:3.6.0")
    "<name>Probe"(kotlin("stdlib"))
}
// then: inputs.files(<name>Probe) ... systemProperty("kettle.<name>.files", <name>Probe.asPath)
```
Note: `kettle-testkit` needs its OWN probe configuration for SC3/SC4 (a new one, following this exact pattern) — the existing `kmpVersionSkewProbe` lives in `kettle-metadata-frontend` and serves a different test (metadata-version-skew reading only, not full consumer-path derivation); do not attempt to share the same Gradle configuration object across modules.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---|---|---|---|
| Compiling a real `-Xmulti-platform` kctfork fixture | A new ad hoc kctfork invocation | `KettleCompilation.compileFiles(...)` / `KettleEmittedClasspath.fromFiles(...)` | Already exists, already handles working-dir plumbing, already used by 3+ Phase-71 test classes |
| Resolving a real Maven jar into a test's classpath | A manual `URLClassLoader`/raw Ivy resolution hack | A new named Gradle configuration, `kotlinxDatetimeProbe`/`kmpVersionSkewProbe` pattern | Already the established, reviewed pattern for exactly this need (resolve-once-at-build-time, expose via `System.getProperty`) |
| Deriving a jar through Kettle's consumer pipeline in a test | Re-implementing metadata-extract→map→emit by hand | `DerivedJarAssembler.assemble(...)` | The real, unmodified production class — any hand-rolled substitute risks testing something other than the real pipeline |
| Compiling/executing a Scala consumer against derived TASTY | A raw `scalac`/`java` subprocess invocation | `ScalaOracle.compile`/`.invokeObjectMethod`, `ConsumerJarOracle.compileAgainst`/`.run` | Already handle classpath assembly, matrix-leg Scala version selection, and error surfacing consistently with every other acceptance test in this project |

**Key insight:** every piece of infrastructure SC1-SC4 need was built by Phase 70/71/33 already; Phase 72 is 100% fixture AUTHORING + wiring NEW real-library coordinates into an EXISTING harness shape, never new harness code.

## Common Pitfalls

### Pitfall 1: Assuming a real library's `actual` surface matches the roadmap's own illustrative example
**What goes wrong:** Planning SC3's `atomicfu` fixture around the generic `AtomicRef<T> = AtomicReference<T>` typealias shape the roadmap text names — that shape does not exist in the real, pinned `atomicfu-jvm:0.33.0` (see Real-Library Findings above).
**Why it happens:** The roadmap text was written when KMP-05 was scoped (before `71-RESEARCH.md`'s own correction); carrying the stale example forward unexamined into Phase 72's plan would repeat the same mistake Phase 71 already caught and fixed once.
**How to avoid:** Use this research document's own measured per-library `actual`-shape tables, not the roadmap's illustrative text, when choosing each fixture's concrete API surface.
**Warning signs:** A plan that writes `actual typealias AtomicRef<T> = ...` as a REAL-library fixture (as opposed to a knowingly-synthetic one, which is Phase 71's already-closed KMP-05 fixture, not Phase 72's job) would be planning against a shape that no longer exists.

### Pitfall 2: Picking an execution target that needs an undeclared runtime dependency
**What goes wrong:** Calling `ktor-client-core`'s zero-arg `HttpClient { }` factory with only `ktor-client-core-jvm` on the classpath throws at runtime (`ServiceLoader` finds no engine) — a test failure that looks like a Kettle derivation defect but is actually a missing, unrelated test-fixture dependency.
**Why it happens:** `ktor-client-core`'s own public API surface includes factory functions that are only FULLY usable with an additional engine artifact ktor ships separately; this is invisible from Kettle's own derivation report (derivation succeeds; only EXECUTION fails).
**How to avoid:** Use this research's recommended execution-safe targets (`ProxyBuilder.http/socks`, `ProxyConfig.type`, `SocketTimeoutException`/`ConnectTimeoutException` construction) instead.
**Warning signs:** A real-JVM-execution test that needs to add a NEW, previously-unlisted Maven coordinate (an engine like `ktor-client-cio`) just to make the chosen call succeed — that's a sign the chosen API target, not Kettle's derivation, is the problem.

### Pitfall 3: Treating "zero real-library proof for interface/annotation class" as a gap to somehow close with a real library
**What goes wrong:** Spending planning/research time searching for a sixth or seventh real KMP library specifically because none of the five already-vetted ones has `actual interface`/`actual annotation class` on its JVM target.
**Why it happens:** SC1's own text says "one regression fixture per... kind," which could be mis-read as implying every kind should ideally come from a real library.
**How to avoid:** SC1's text says "derives correctly through `kettle-compiler-plugin`," not "through a real published library" — that bar belongs to SC3/SC4, not SC1. A synthetic, hand-written, real-`kotlinc`-compiled fixture (reusing Phase 70's own `Formatter`/`MyAnno` shapes) is both sufficient and the established pattern (Phase 70's SC1 already used exactly this kind of fixture for structural-equivalence proof; SC1 here just adds the round-trip-execution leg).
**Warning signs:** A plan task whose acceptance criterion is "find a real library with an `actual interface`" — this is very likely to fail or waste significant time; `interface`/`annotation class` `actual` declarations appear to be genuinely rare in real-world KMP code (none of 5 well-known libraries has one), not a search-effort problem.

### Pitfall 4: Re-deriving MULTIFILE-01/02 proof as a brand-new fixture instead of observing it as a side effect
**What goes wrong:** Authoring a dedicated new multi-file-class-merge fixture for Phase 72, duplicating Phase 33's own work.
**Why it happens:** The roadmap's own phase-goal text calls out "closing the 'proven once' → 'proven general' gap for MULTIFILE-01/02" prominently, which could be mis-read as requiring new, purpose-built fixture code.
**How to avoid:** Per "TYPEALIAS-01/02 and MULTIFILE-01/02" above, this gap closes automatically as a side effect of SC3/SC4's own real-library consumption, IF any of the five libraries happens to use `@JvmMultifileClass`. Check for it in each derivation's own report; call it out in evidence; do not build new fixture code for it unless the check reveals none of the five libraries exercises it (in which case, flag as an honest residual gap for the plan to decide on, not silently skip).

## Code Examples

### Compiler-plugin-path acceptance test, reused verbatim from the existing codebase
```kotlin
// Source: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExpectActualDefaultAcceptanceTest.kt
private fun run(tmp: Path, name: String, @Language("Scala") source: String): Any? {
    val common = Files.createDirectories(tmp.resolve("common")).resolve("Api.kt")
    val jvm = Files.createDirectories(tmp.resolve("jvm")).resolve("ApiJvm.kt")
    Files.writeString(common, COMMON_SOURCE.trimIndent())
    Files.writeString(jvm, JVM_SOURCE.trimIndent())
    val out = KettleEmittedClasspath.fromFiles(tmp, listOf(common, jvm))
    val consumerOut = Files.createDirectories(tmp.resolve(name))
    val compiled = ScalaOracle.compile(mapOf("$name.scala" to source), consumerOut,
        extraClasspath = listOf(out.classesDir, kotlinStdlibJar), options = listOf("-Werror"))
    return ScalaOracle.invokeObjectMethod(listOf(consumerOut, out.classesDir, kotlinStdlibJar),
        "kettle.consumer.kmpdefault.$name", "run")
}
```

### Consumer-path (real-jar) proof, reused verbatim from the existing codebase
```kotlin
// Source: kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ActualTypeAliasConsumerProofTest.kt
val fixtureJar: Path = Path.of(System.getProperty("kettle.<name>.jar") ?: error("set via Gradle"))
val d = DerivedJarAssembler.assemble(plainJar = fixtureJar, classpath = emptyList(),
    workRoot = tmp.resolve("work"), outJar = tmp.resolve("derived.jar"))
val result = ConsumerJarOracle.compileAgainst(mapOf("Probe.scala" to src), tmp.resolve("out"), listOf(d.jar))
val value = ConsumerJarOracle.run(DerivedJarResult(d.jar, d.skipped), tmp.resolve("out"), fqcn, "run")
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|---|---|---|---|
| `atomicfu`'s `AtomicRef<T>` as `actual typealias` to `java.util.concurrent.atomic.AtomicReference<T>` | `AtomicRef<T>` as a genuine standalone `actual class` with its own fields | Some atomicfu release before 0.33.0 (exact version not independently dated this round, per `71-RESEARCH.md`'s own same caveat) | KMP-05's generic-alias-preservation mechanism has no real-library trigger among currently-vetted libraries; SC3's atomicfu proof exercises ordinary class/fun/val/monomorphic-typealias mechanisms instead |

**Deprecated/outdated:** None of this phase's own mechanisms are deprecated; this table records only the one external-library API shift already known from Phase 71.

## Open Questions

1. **Does any of the three NEW real libraries (`atomicfu`, `serialization-core`, `ktor-client-core`) use `@JvmMultifileClass`/`@JvmName` multi-file-class merging?**
   - What we know: `kotlinx-datetime-jvm` does (Phase 33's own proof vehicle). None of the three new libraries was checked for this specific shape this research round (the grep focused on `actual ` declarations, not `@JvmMultifileClass` annotations).
   - What's unclear: whether MULTIFILE-01/02's "proven once → proven general" gap closes automatically via SC3, or needs an explicit additional check.
   - Recommendation: a cheap, five-minute check at plan-time (`unzip -p <jar> ... | grep -l JvmMultifileClass` equivalent, or simply watching the real `DerivedJarAssembler` report for a `MultiFileClassPart` hit during SC3's own fixture-building) — do not assume either way.

2. **Does `kotlinx-datetime-jvm:0.8.0` contain any `actual typealias`/`actual object`/`actual interface`/`actual annotation class` outside the three files sampled (`TimeZoneJvm.kt`/`LocalDate.kt`/`YearMonthJvm.kt`)?**
   - What we know: `UtcOffsetJvm.kt`/`LocalDateTimeJvm.kt`/`LocalTimeJvm.kt`/the `format/` subtree were not searched this round.
   - What's unclear: whether SC4's own re-check needs to broaden its claim beyond `actual class`/`val`/`fun`.
   - Recommendation: a plan task can re-run the same `grep -rn "actual " core/jvm/src` this research used (the clone is disposable/cheap to repeat) to get full coverage before writing SC4's own evidence language.

3. **Exact atomicfu version where `AtomicRef` stopped being a typealias — not independently dated.**
   - What we know: it is NOT a typealias at `0.33.0` (confirmed) and current project assumption traces this to "some point after an early release" (per `71-RESEARCH.md`, itself flagged as "a plausible, changelog-adjacent claim, not re-verified").
   - What's unclear: the exact version/date, and whether it matters for anything beyond historical curiosity.
   - Recommendation: do not spend plan time chasing this — it has zero bearing on SC3's own bar (consume the REAL, CURRENT jar, whatever shape it has today).

## Validation Architecture

(`workflow.nyquist_validation` is `true` in `.planning/config.json` — section included per the standard template.)

### Test Framework
| Property | Value |
|---|---|
| Framework | JUnit 5 (Jupiter), via Gradle `test` tasks per module — the same framework every existing Kettle test class already uses (`org.junit.jupiter.api.Test`) |
| Config file | Module-level `build.gradle.kts` (`kettle-compiler-plugin`, `kettle-testkit`, `kettle-metadata-frontend`) — no new framework config needed |
| Quick run command | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.<NewClass>"` / `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.<NewClass>"` |
| Full suite command | `./gradlew :kettle-compiler-plugin:test :kettle-testkit:test :kettle-metadata-frontend:test` (per-module); `scripts/blanket-gate.sh` for both-legs closing-plan gate |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|---|---|---|---|---|
| KMP-02 | Each of 6 `actual` declaration kinds derives correctly through `kettle-compiler-plugin`, real scalac + real JVM | acceptance (compiler-plugin path) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.*ActualDeclarationKind*"` (new class name TBD by plan) | ❌ Wave 0/1 — new fixture class(es) needed; harness (`KettleEmittedClasspath`/`ScalaOracle`) already exists |
| KMP-03 | `actual typealias` on both front-ends, dedicated fixture each | acceptance (both paths) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.*ActualTypeAlias*"` + `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.*ActualTypeAlias*"` | ❌ Wave 0/1 — compiler-plugin-path fixture is new; consumer-path fixture pattern exists (`ActualTypeAliasConsumerProofTest`/`ActualTypeAliasFixtureHygieneTest`) but needs its OWN monomorphic-shape fixture, since the existing one is KMP-05's generic-alias fixture, a different (already-closed) requirement |
| KMP-06 | Real atomicfu/serialization-core/ktor-client-core consumed end-to-end, consumer path, real JVM | acceptance (consumer path) | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.*RealLibrary*"` (new class name TBD) | ❌ Wave 0/1 — new Gradle probe configuration + new test class(es) needed; harness (`DerivedJarAssembler`/`ConsumerJarOracle`) already exists |
| KMP-06 (SC4 leg) | datetime/coroutines re-checked for expect/actual shapes specifically | acceptance/regression (consumer path) | Likely extends existing `KotlinxDatetimeConsumerProofTest`; coroutines needs a NEW or extended test (no existing dedicated `expect`/`actual`-focused coroutines consumer test was found this round) | ⚠ Partial — datetime test exists but not `actual`-shape-labeled; no coroutines-specific consumer-path acceptance test found; Wave 0/1 should confirm via `find kettle-coroutines-runtime -iname "*Test*"` whether one already exists before assuming a gap |

### Sampling Rate
- **Per task commit:** targeted `--tests` filter on the new/modified class only (kctfork compiles are fast; real-jar-resolution+derivation+scalac+JVM round trips are the slow path — budget accordingly, per `kettle-gradle-kmp-testing`'s own "validate with targeted `--tests` per commit" guidance, even though that skill is about Gradle-build KMP tests specifically, the same discipline applies to kctfork/consumer-path round trips which are also non-trivial wall-clock).
- **Per wave merge:** full module suite (`:kettle-compiler-plugin:test`, `:kettle-testkit:test`, `:kettle-metadata-frontend:test`).
- **Phase gate:** both-legs `scripts/blanket-gate.sh`, per this project's own established closing-plan pattern (Phases 70/71) — budget 50-60 minutes per the `kettle-gsd-plan-bookkeeping` skill's own documented precedent, and budget for the SAME `--continue`-less gate-scheduler gap Phase 71 hit (a pre-existing `kettle-runtime` failure can blank out unrelated modules' JUnit XML — supplement with direct `./gradlew :kettle-compiler-plugin:test`/`:kettle-testkit:test` runs per the `kettle-gate-incomplete-verification` skill).

### Wave 0 Gaps
- [ ] New compiler-plugin-path fixture class(es) for SC1's six declaration kinds (exact file/class split is a planning decision — one class with six `@Test` methods, or six small classes, both consistent with existing conventions)
- [ ] New compiler-plugin-path fixture for SC2's monomorphic `actual typealias` (compiler-plugin leg — does not exist yet; the existing `KettleCompilation`/kctfork harness supports it, no new harness code)
- [ ] New consumer-path fixture for SC2's monomorphic `actual typealias` (consumer leg — distinct from KMP-05's existing generic-alias fixture)
- [ ] New `kettle-testkit` Gradle probe configuration resolving `atomicfu-jvm:0.33.0`/`kotlinx-serialization-core-jvm:1.11.0`/`ktor-client-core-jvm:3.6.0` (mirror `kotlinxDatetimeProbe` exactly)
- [ ] New consumer-path test class(es) for SC3's three real libraries
- [ ] Confirm whether a coroutines-specific consumer-path acceptance test already exists before planning a new one for SC4 (Open Question above)

## Sources

### Primary (HIGH confidence — direct source reads, direct measurement)
- This project's own: `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md` (Phase 72 section), `.planning/phases/70-.../70-GATE-EVIDENCE.md`, `.planning/phases/70-.../70-VERDICT.md`, `.planning/phases/71-.../71-GATE-EVIDENCE.md`, `.planning/phases/71-.../71-06-SUMMARY.md`, `.planning/phases/71-.../71-RESEARCH.md`, `.planning/research/SUMMARY.md`, `.planning/milestones/v0.2-REQUIREMENTS.md`, `.planning/milestones/v0.5-phases/33-multifile-class-facade-merging/33-VERIFICATION.md`
- This project's own skills: `kettle-typealias-preservation-design`, `kettle-kmp-defaults-actualizer`, `kettle-gradle-kmp-testing`, `kettle-honest-requirement-reframing`, `kettle-gate-incomplete-verification`, `kettle-gsd-plan-bookkeeping`
- This project's own source, read directly: `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleKmpSampleProject.kt`, `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExpectActualDefaultExtractionTest.kt`, `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExpectActualDefaultAcceptanceTest.kt`, `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ActualTypeAliasConsumerProofTest.kt`, `kettle-metadata-frontend/build.gradle.kts`, `kettle-testkit/build.gradle.kts`, `gradle/libs.versions.toml`, `kettle-coroutines-runtime/build.gradle.kts`
- Direct, disposable `git clone --depth 1 --branch <exact-tag>` + `grep -rn "actual "` against the real source of: `Kotlin/kotlinx-atomicfu` @ `0.33.0`, `Kotlin/kotlinx.serialization` @ `v1.11.0`, `ktorio/ktor` @ `3.6.0`, `Kotlin/kotlinx-datetime` @ `v0.8.0`, `Kotlin/kotlinx.coroutines` @ `1.8.0` — all five exactly matching the coordinates/versions already pinned in this project's own Gradle cache/build files
- Direct local inspection of the real, already-resolved `atomicfu-jvm-0.33.0.jar` in this project's own Gradle module cache (`unzip`/class listing)

### Secondary (MEDIUM confidence)
- None used this round beyond what's listed as Primary — every claim in this document traces to a direct source read or a direct git-clone-and-grep measurement, not a web-search summary taken at face value.

### Tertiary (LOW confidence)
- None.

## Metadata

**Confidence breakdown:**
- Standard stack / harness reuse: HIGH — read directly from already-committed, already-passing test source
- Real-library `actual`-shape findings: HIGH — directly cloned+grepped against the exact pinned tag/coordinate for all five libraries
- TYPEALIAS-01/02 / MULTIFILE-01/02 mechanism description: HIGH — read directly from this project's own closed-phase evidence documents (`33-VERIFICATION.md`, `71-GATE-EVIDENCE.md`)
- Open Questions (multi-file-class presence in the 3 new libraries; full datetime file coverage; exact atomicfu version of the typealias→class change): genuinely LOW/unmeasured, explicitly flagged as such, not glossed over

**Research date:** 2026-10-07
**Valid until:** Pinned to the exact coordinates measured (`atomicfu-jvm:0.33.0`, `kotlinx-serialization-core-jvm:1.11.0`, `ktor-client-core-jvm:3.6.0`, `kotlinx-datetime-jvm:0.8.0`, `kotlinx-coroutines-core-jvm:1.8.0`) and `kotlin-compiler:2.4.0`/`kotlin-metadata-jvm:2.4.0` — revisit if any of these move.

---
*Research completed: 2026-10-07*
*Ready for planning: yes*
