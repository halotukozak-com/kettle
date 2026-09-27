# Stack Research: COROUTINES-01 (kotlinx-coroutines mapping)

**Domain:** Kotlin-to-Scala-3-TASTY compiler — extending the v1.7 suspend-fn ABI-mapping foundation
(`Continuation[T]`, `kettle-runtime`) to full `kotlinx-coroutines` primitives (`CoroutineScope`,
`launch`/`async`, `Flow`, `Job`/`Deferred`, cancellation, structured concurrency, dispatchers).
**Researched:** 2026-09-27
**Confidence:** MEDIUM (bytecode-shape claims are training-data-backed and consistent with the project's
own already-shipped v1.7 findings, but not yet re-verified with a real `javap`/ground-truth spike — see
Gaps)

## The central finding, up front

`kotlinx-coroutines-core` is **not** a special engine problem the way its size warning in `PROJECT.md`
implies. It is an ordinary, already-published Kotlin JVM library — `CoroutineScope`, `Job`, `Deferred<T>`,
`Dispatchers`, `Flow<T>` are plain Kotlin interfaces/objects, and `Flow.collect` is an ordinary `suspend fun`
interface member (a shape SUSPEND-04, shipped in v1.7 Phase 53, already handles). The genuinely new
engineering problem is narrow and specific: **`launch`/`async` are themselves ordinary (non-suspend,
non-inline) functions that take a *suspend function TYPE* as a parameter** (`block: suspend
CoroutineScope.() -> T`), and **`FlowCollector<T>.emit` is a suspend method Scala must implement**, not
call. Both require Scala code to *construct a value that Kotlin's CPS runtime can call into and suspend*
— the mirror image of what `kettle-runtime`'s v1.7 `Continuation[T]`/`FutureContinuation` bridge already
does (which lets Scala *call into* a Kotlin suspend fun). No bridge for this reverse direction exists yet.
This reframes the milestone as: (1) derive the plain-interface surface via the *already-shipped* consumer
pipeline, pointed at the real `kotlinx-coroutines-core` jar, and (2) build one new, symmetric bridge
primitive in `kettle-runtime` for the reverse direction — not a concurrency runtime.

## Recommended Stack

### Core Technologies

| Technology | Version | Purpose | Why Recommended |
|------------|---------|---------|-----------------|
| `org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm` | 1.11.0 (built against Kotlin 2.2.20; repo pins `kettleKotlinVersion=2.4.0`, forward-compatible) | The real target library — run through Kettle's **existing, unmodified** consumer-side extraction pipeline (`kettle-metadata-frontend` + `kettle-consumer` + artifact-transform delivery layers) exactly like Arrow/http4k/OkHttp/kotlinx-datetime were in v1.2/v1.4 | `Job`/`Deferred<T>`/`CoroutineScope`/`Dispatchers`/`Flow<T>`/`FlowCollector<T>` are plain interfaces/objects with a suspend member (`collect`) — Kettle should derive real TASTY facades for these from the real jar, not hand-author reimplementations in `kettle-runtime`. This is the same "consume a plain published jar with zero cooperation" model already proven three times. MEDIUM confidence: the *interfaces themselves* are almost certainly straightforward; the jar's *internal* implementation (atomicfu-processed fields, multiplatform `expect`/`actual` JVM-specific declarations, possible `@JvmMultifileClass` merging) is realistically where new engine gaps will surface, per this project's own v1.4/v1.5 history of finding gaps exactly this way |
| `kotlin.jvm.functions.FunctionN` + `kotlin.coroutines.Continuation`/`kotlin.coroutines.intrinsics.IntrinsicsKt` (both **kotlin-stdlib**, not kotlinx-coroutines) | Pinned by `kettleKotlinVersion=2.4.0` | The **new reverse-direction bridge** in `kettle-runtime`: a Scala-constructible value implementing the compiled shape of a suspend function TYPE (`FunctionN` with a trailing `Continuation<? super R>` parameter, return `Object` erasing `R \| COROUTINE_SUSPENDED`) — the CPS-callee side, symmetric to v1.7's CPS-caller side (`Continuation[T]`/`FutureContinuation`) | Everything needed to build this (the `FunctionN` interfaces, `Continuation`, the real `COROUTINE_SUSPENDED` singleton via `IntrinsicsKt`) already lives in **kotlin-stdlib**, exactly like v1.7's existing bridge. This means the reverse-direction bridge can be built with **zero relaxation** of `kettle-runtime`'s `checkRuntimePurity` guard — it stays kotlin-stdlib + Scala-3-library only, no `kotlinx-coroutines`, no other-module dependency, unchanged from Phase 50's design |
| Scala 3 (3.3.8 LTS / 3.9.0 latest — unchanged matrix) | unchanged | TASTY emission target | No change needed; `CoroutineScope`/`Job`/etc. derive as ordinary Scala 3 traits/objects via the existing pickler, same as any other Kotlin interface |
| `scala.concurrent.Future` (already used by `kettle-runtime`) | stdlib | The Scala-facing **ergonomic glue**, not the semantic model | Keep `Future.fromSuspend`'s role unchanged: converting one raw CPS call's outcome into a `Future`. For `launch`/`async`, the semantic model Scala code actually interacts with is the **real** `Job`/`Deferred<T>` object the derived facade returns (real `.cancel()`, `.join()`, `.await()` on the real running coroutine) — `Future` at most wraps a single `Deferred.await()` call, it does not reimplement Job/structured-concurrency semantics |

### Supporting Libraries

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| `kotlinx-coroutines-test` | matching 1.11.0 | `TestScope`/`runTest`/virtual-time dispatcher — real Kotlin-side fixtures for cancellation/structured-concurrency proofs | Test-only, in whatever module hosts the new fixtures (mirrors `kettle-runtime`'s existing pattern of real Kotlin suspend fixtures + Scala test callers) — never a `kettle-runtime` production dependency |
| `kotlinx-coroutines-core` (metadata/multiplatform artifact, NOT `-jvm`) | 1.11.0 | Negative-control spike target: confirm Gradle/sbt/Mill/coursier all correctly resolve to the real `-jvm` variant via Gradle Module Metadata, not a metadata-only stub | One-time spike only (see Gaps) — real risk given Kettle now has THREE independent dependency-resolution mechanisms (Gradle artifact transform, sbt `managedClasspath`, Mill `compileClasspath`/`runClasspath`) that each interact with GMM variant resolution differently |

### Development Tools

| Tool | Purpose | Notes |
|------|---------|-------|
| `javap` / a decompiler (already used throughout this project's "measured, not assumed" spikes) | Ground-truth the exact compiled shape of a suspend lambda argument (`Function2` with trailing `Continuation`) and of `launch`/`async`'s actual JVM descriptor | This project's own discipline (CSPIKE-01, TSPIKE-01/02, GENINFER-01) — do this BEFORE writing the reverse-direction bridge, exactly the same way SUSPEND-06/07 measured the forward direction against real bytecode before Phase 50 shipped |
| Real coroutines-based Kotlin library for milestone acceptance (candidate: Ktor client, or a purpose-built fixture if no suitable real library is unmodified-consumable) | Real-library validation bar, matching this project's established EXAMPLE-0N pattern | Decide during roadmap phase, not here — flagging as a stack dependency to plan for |

## Installation

```bash
# kotlinx-coroutines-core-jvm: NOT a kettle-runtime dependency. Add only where a spike/fixture needs it
# (a new or existing example/showcase module consuming it via the existing kettle-consumer pipeline,
# or a test-only fixture module) -- never in kettle-runtime/build.gradle.kts's `dependencies {}` block,
# which must keep passing checkRuntimePurity unchanged.

# Example module (Gradle, consumer-side, mirrors examples/consumer-showcase):
implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm:1.11.0")

# Test-only, wherever new coroutines fixtures land:
testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
```

No new dependency is added to `kettle-runtime/build.gradle.kts`. Its `dependencies {}` block stays exactly:

```kotlin
dependencies {
    implementation("org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion")
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
```

## Alternatives Considered

| Category | Recommended | Alternative | Why Not |
|----------|-------------|-------------|---------|
| Mapping target for `Job`/`Deferred`/structured concurrency | Derive the REAL `kotlinx-coroutines-core` types via the consumer pipeline; add one reverse-direction bridge primitive | `cats-effect` `IO`/`Fiber`/`Resource` | Wrong semantic model. cats-effect's fiber/cancellation/`Resource` semantics are a *different* concurrency system than kotlinx-coroutines' `Job`-tree/structured-scope semantics. Mapping onto it would mean Kettle *reimplementing* kotlinx-coroutines' real cancellation-propagation and exception-aggregation behavior on a foreign runtime — precisely the "meaningful slice of a concurrency runtime, not a TASTY-mapping problem" trap `PROJECT.md` already flags. No version of cats-effect changes this |
| Mapping target | (same) | `ZIO` fibers/`Scope` | Same objection as cats-effect — a different, independently-designed structured-concurrency model (ZIO 2.x `Scope`/fiber supervision) that does not correspond 1:1 with `Job`/`CoroutineScope` semantics. Using it as a target would require a hand-written semantic translation layer, not a TASTY-mapping one |
| Mapping target | (same) | `Ox` (SoftwareMill, direct-style, JDK 21+ `StructuredTaskScope`-based, v1.0.8) | Closest *stylistically* (direct-style rather than monadic, like Kotlin's coroutines), but still a distinct runtime built on JVM virtual threads/`StructuredTaskScope`, not on kotlinx-coroutines' own dispatcher/continuation machinery. Real `Job.cancel()`/`Flow` behavior still has to come from the real library either way — Ox would be an unnecessary extra translation layer, not a replacement for deriving the real types |
| Reverse-direction (Scala-implements-Kotlin-suspend) bridge | Hand-built `FunctionN`-implementing bridge using only `kotlin.jvm.functions.*`/`kotlin.coroutines.*` (stdlib) | Depend on `kotlinx-coroutines-core`'s own `suspendCancellableCoroutine`/`AbstractCoroutine` helpers from `kettle-runtime` | Would require `kettle-runtime` (ships onto every real consumer's runtime classpath) to depend on `kotlinx-coroutines-core` — a direct violation of the `checkRuntimePurity` guard (Phase 50). The stdlib-only `FunctionN`/`Continuation`/`IntrinsicsKt` primitives are sufficient to build the same shape by hand, exactly mirroring how `FutureContinuation`/`CoroutineSuspended` already do it for the forward direction |

## What NOT to Use

| Avoid | Why | Use Instead |
|-------|-----|--------------|
| Adding `kotlinx-coroutines-core` (or any transitive form of it) to `kettle-runtime`'s `dependencies {}` | Trips `checkRuntimePurity` (Phase 50's guard scans `kettle-runtime`'s own four classpaths for any artifact filename containing `"kotlinx-coroutines"`, and fails the build) — this guard exists BECAUSE `kettle-runtime` ships onto real consumers' own runtime classpaths, unlike every build-time-only Kettle module | Derive `Job`/`Deferred`/`Flow`/etc. as TASTY facades via the existing consumer-side pipeline (a build-time concern in a *different* module — `kettle-consumer`/`kettle-metadata-frontend` — which is NOT purity-guarded and already depends on Kotlin tooling). `kettle-runtime`'s own bridge code uses only `kotlin.jvm.functions.*`/`kotlin.coroutines.*` (stdlib) |
| Hand-reimplementing `Job`/`CoroutineScope`/`Deferred`/cancellation semantics as new Scala classes in `kettle-runtime` | Duplicates real, subtle behavior (parent/child cancellation propagation, structured-concurrency exception aggregation, dispatcher thread confinement) that only the real `kotlinx-coroutines-core` runtime code correctly implements; a reimplementation would be its own multi-year correctness project — literally the "concurrency runtime" trap | Derive real facades for the real types (consumer pipeline); Scala code calls the REAL `Job.cancel()`/`Deferred.await()`/`Flow.collect()` running on the REAL kotlinx-coroutines dispatcher threads |
| `cats-effect`/`ZIO`/`Ox` as the mapping target or as a required `kettle-runtime` dependency | Wrong semantic model (see Alternatives) — none of these can correctly express kotlinx-coroutines' actual `Job`-tree/cancellation contract without Kettle re-deriving that contract by hand | Real derived facades, plus (only if there is later, explicit demand) a strictly optional, separate, additive interop module (e.g. `kettle-runtime-cats-effect`) that adapts already-real `Deferred`/`Job` values to `IO`/`Fiber` — never required, never inside `kettle-runtime` itself |
| Assuming ALL of `Flow`'s stdlib operator surface (`map`, `filter`, `onEach`, `flowOn`, `channelFlow`, ...) is uniformly callable | Many are `public inline fun`. Plain `inline` (non-`reified`) functions DO emit a real callable JVM method (Kotlin's own interop docs confirm Java/foreign callers can call them, just without the inlining optimization) — but any that additionally use `reified` type parameters are **genuinely uncallable** from compiled bytecode (no such method exists at the reification boundary). This needs a per-operator, measured audit, not a blanket assumption either way | Spike Flow's real operator surface against `javap`/decompilation before committing to which operators Kettle derives facades for; refuse-and-disclose (this project's existing pattern) any operator found to require `reified` |
| Treating the whole `kotlinx-coroutines` surface (including platform-specific dispatcher extensions like `Dispatchers.Main` from `kotlinx-coroutines-android`/`-javafx`/`-swing`) as in scope | Kettle is JVM-generic (per `PROJECT.md`'s own Constraints: "Platform: JVM only"); `Dispatchers.Main` requires a platform extension artifact (Android/JavaFX/Swing) that has no general JVM meaning and is out of this project's own stated platform scope | Scope to `kotlinx-coroutines-core`'s platform-agnostic JVM surface (`Dispatchers.Default`/`IO`/`Unconfined`, `Job`, `Deferred`, `Flow`, `CoroutineScope`, structured-concurrency builders); explicitly exclude platform-`Main`-dispatcher artifacts as an anti-feature |

## Stack Patterns by Variant

**If the spike phase (recommended first) finds `kotlinx-coroutines-core-jvm` derives cleanly via the existing pipeline:**
- Scope COROUTINES-01 to: (1) the reverse-direction `kettle-runtime` bridge, (2) real-library-facing proof of `launch`/`async`/`Flow.collect`/cancellation/structured concurrency, (3) an EXAMPLE-0N-style real-library acceptance phase.
- No new engine module needed beyond `kettle-runtime`'s own additions.

**If the spike phase finds atomicfu-processed fields, multiplatform `expect`/`actual` merging, or `@JvmMultifileClass` shapes break derivation:**
- Expect this to land as one or more dedicated engine-fix phases (matching this project's own v1.4/v1.5 precedent: real gaps found via a real library, fixed with a located root cause and a regression fixture) BEFORE the reverse-direction bridge phase, since the bridge is pointless if the underlying types can't be derived at all.
- `@JvmMultifileClass` merging specifically has a strong prior: MULTIFILE-01/02 (v1.4 Phase 33) already fixed this exact mechanism for `kotlinx-datetime`; if `kotlinx-coroutines-core` uses the same convention, this may be a near-zero-cost re-validation rather than new work.

**If a suitable real, unmodified, coroutines-using Kotlin library cannot be found for milestone acceptance:**
- Fall back to a purpose-built fixture (this project's own precedent: `kettle-runtime`'s own SUSPEND-08 acceptance test was a purpose-built fixture, not a real library, and was accepted as the milestone's falsifiable bar) — but disclose this explicitly rather than silently substituting, per this project's "measured, not assumed" / "honest partial" discipline.

## Version Compatibility

| Package A | Compatible With | Notes |
|-----------|-----------------|-------|
| `kotlinx-coroutines-core-jvm:1.11.0` | Kotlin 2.2.20+ (built against); repo's `kettleKotlinVersion=2.4.0` | 1.11.0 is newer than the Kotlin version it was itself built with, which is the normal/expected direction (libraries build against an older-or-equal compiler than consumers use) — MEDIUM confidence only from release-notes search, not independently re-verified against the actual POM/`.module` metadata |
| `kotlinx-coroutines-core` (multiplatform, unclassified) vs. `kotlinx-coroutines-core-jvm` | Both resolve to the same real JVM jar when Gradle Module Metadata variant resolution works correctly | Real risk surface for Kettle specifically because it has THREE independent classpath-resolution mechanisms (Gradle artifact transform, sbt `managedClasspath`, Mill `compileClasspath`/`runClasspath`) built at different times (v1.2/v1.3) — worth an explicit spike per delivery layer, not an assumption that "it worked for Arrow" generalizes (Arrow does not use Kotlin Multiplatform's variant-resolution mechanism the same way) |
| `kettle-runtime`'s `checkRuntimePurity` Gradle task | Any new `kettle-runtime` source | Unchanged, zero relaxation needed — verified by re-reading `kettle-runtime/build.gradle.kts`'s `forbiddenRuntimeArtifacts = listOf("kotlinx-coroutines")` check directly, which scans by filename substring across all four of the module's own classpaths (`compileClasspath`, `runtimeClasspath`, `testCompileClasspath`, `testRuntimeClasspath`) plus a same-module `ProjectDependency` check — it does NOT and cannot reach outside `:kettle-runtime`'s own classpaths, so a downstream consumer's project freely having `kotlinx-coroutines-core` on ITS classpath (because the real Kotlin library it depends on legitimately needs it) is unaffected and not a purity violation |

## Sources

- `/Users/bartlomiejkozak/IdeaProjects/kettle/.planning/PROJECT.md` (read directly) — v1.7 delivered scope, `kettle-runtime`'s purity guard rationale, the explicit `COROUTINES-01` deferral decision and its stated size warning
- `/Users/bartlomiejkozak/IdeaProjects/kettle/kettle-runtime/build.gradle.kts` (read directly) — the real, current `checkRuntimePurity` implementation: scope (4 classpaths), forbidden-artifact list (`"kotlinx-coroutines"` substring match), and project-dependency check
- `/Users/bartlomiejkozak/IdeaProjects/kettle/kettle-runtime/src/main/scala/dev/kettle/runtime/{Continuation,FutureContinuation,CoroutineSuspended}.scala` (read directly) — the real, shipped forward-direction bridge; confirms `Continuation[T]`/`COROUTINE_SUSPENDED` are stdlib-backed (`kotlin.coroutines.Continuation`, `kotlin.coroutines.intrinsics.IntrinsicsKt`), the pattern to mirror for the reverse direction
- Context7 `/kotlin/kotlinx.coroutines` — HIGH confidence: `launch`/`async` are plain, non-inline, non-suspend extension functions on `CoroutineScope` taking `block: suspend CoroutineScope.() -> T`, returning `Job`/`Deferred<T>`; `Flow<T>` is a plain (non-`fun`) interface with `suspend fun collect(collector: FlowCollector<T>)`
- [Builders.common.kt](https://github.com/Kotlin/kotlinx.coroutines/blob/master/kotlinx-coroutines-core/common/src/Builders.common.kt) (fetched directly) — HIGH confidence: confirmed `launch`/`async` signatures verbatim, confirmed NOT `inline`
- [Flow.kt](https://github.com/Kotlin/kotlinx.coroutines/blob/master/kotlinx-coroutines-core/common/src/flow/Flow.kt) (fetched directly) — HIGH confidence: confirmed `Flow<out T>` is a plain interface, `collect` is `suspend`
- [kotlinx.coroutines GitHub Releases](https://github.com/Kotlin/kotlinx.coroutines/releases) (fetched directly) — MEDIUM confidence: 1.11.0 latest stable, built against Kotlin 2.2.20
- WebSearch, "Kotlin inline function cannot be called from Java bytecode reflection limitation" — MEDIUM confidence, multiple-source-agreeing: plain `inline` functions remain callable (real method emitted, no inlining benefit for the caller); `inline` + `reified` functions are NOT callable from outside Kotlin source at all
- WebSearch, cats-effect/ZIO/Ox current versions — MEDIUM confidence (search-engine-summarized, not independently cross-checked per-library): cats-effect 3.7.0, ZIO ~2.1.26, Ox 1.0.8 (JDK 21+, Scala 3, direct-style/`StructuredTaskScope`-based)
- Training data (Kotlin CPS-transform convention: a suspend function TYPE erases to `kotlin.jvm.functions.FunctionN` with arity = original + 1, trailing parameter `Continuation<? super R>`, return type `Object`) — **LOW-MEDIUM confidence, NOT independently re-verified this session via `javap`/decompilation against a real compiled suspend lambda**. This is the single most load-bearing unverified claim in this document and should be the FIRST thing a real spike measures, exactly like this project's own SUSPEND-06/07 measured the forward-direction ABI against real bytecode before any `kettle-runtime` code was written

---
*Stack research for: kotlinx-coroutines → Scala 3 TASTY mapping (COROUTINES-01, Kettle v2.0)*
*Researched: 2026-09-27*
