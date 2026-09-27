# Project Research Summary

**Project:** Kettle v2.0 "Deferred-to-v2 Closure"
**Domain:** Kotlin→Scala-3-TASTY compiler — closing a 15-item backlog deferred across v1.1-v1.7, plus one large new capability (`kotlinx-coroutines` support)
**Researched:** 2026-09-27
**Confidence:** MEDIUM-HIGH overall

## Executive Summary

This milestone is not a greenfield feature build — it is a residual-fidelity closure pass over an already-shipping compiler, plus one deliberately larger new item. Fourteen of fifteen backlog items are contained fixes inside already-open files in the existing pipeline (`kettle-metadata-frontend`/`kettle-compiler-plugin` → `kettle-model` → `kettle-mapper` → `kettle-tasty-emitter` → `kettle-consumer` + delivery-layer plugins); no new module is needed for any of them. The exception, COROUTINES-01 (full `kotlinx-coroutines` support), needs exactly one new module (`kettle-coroutines-runtime`) and is qualitatively different: it is the first item where the thing being bridged is a long-lived, stateful runtime object graph (the `Job` tree, dispatchers, structured concurrency) rather than a single ABI-mappable method call. Treating it as "just another suspend-shaped forwarder" — reusing v1.7's `Continuation[T]`/`FutureContinuation` mechanism unchanged — is the single biggest risk this research surfaced.

The recommended approach mirrors this project's own established discipline: measure real compiled bytecode (`javap`, real TASTY dumps) before writing any mapper/emitter/pickler fix, never assume a hand-written erasure/pickling table generalizes without verification, and validate against real, unmodified, already-published Kotlin libraries wherever one exists (kotlin-stdlib itself, `kotlin.time.Duration`, `kotlinx-coroutines-core`) rather than inventing fixtures unless no real trigger can be found. Two structural facts should shape phase sequencing: (1) `JvmErasure.kt`/`JvmDescriptors.kt` (hand-duplicated erasure tables) and `KotlinToScala3Mapper.kt` are each touched by multiple independent backlog items, so those items should be sequenced as separate phases even though they share files, to keep golden-byte-movement attribution unambiguous; and (2) three items `PROJECT.md` labels "(consumer path)" are actually shared-mapper refusals reached identically by both generation paths, and any fix must be proven against both the compiler-plugin and consumer example suites.

The key risk is scope creep on COROUTINES-01 into "building a second concurrency runtime." The correct model is exposing REAL `kotlinx-coroutines-core` runtime objects (`Job`, `Deferred`, `CoroutineScope`, `Dispatchers`, `Flow`) through Scala-callable facades — derived via the existing, unmodified consumer pipeline — plus one new, narrow, stdlib-only reverse-direction bridge primitive in the new `kettle-coroutines-runtime` module. `kettle-runtime` itself stays byte-unchanged; its `checkRuntimePurity` guard is module-local, not global, and needs zero relaxation. A ground-truth spike (cancel a real derived `Job` from Scala, assert on real JVM execution that a Kotlin-side `delay` actually throws and stops) must precede any construct-specific coroutines work.

## Key Findings

### Recommended Stack

No stack change is needed for the 14 non-coroutines items. For COROUTINES-01: derive `kotlinx-coroutines-core-jvm` (1.11.0, built against Kotlin 2.2.20, forward-compatible with `kettleKotlinVersion=2.4.0`) as real TASTY facades via the existing consumer pipeline — never hand-reimplement `Job`/`CoroutineScope`/`Deferred` semantics. The new reverse-direction bridge needs only `kotlin.jvm.functions.FunctionN` and `kotlin.coroutines.Continuation`/`IntrinsicsKt` (both stdlib), requiring zero relaxation of `kettle-runtime`'s purity guard.

**Core technologies:**
- `kotlinx-coroutines-core-jvm` 1.11.0 — real target library, consumed like Arrow/http4k/OkHttp/kotlinx-datetime, via build-time-only modules
- `kotlin.jvm.functions.FunctionN` + `kotlin.coroutines.Continuation`/`IntrinsicsKt` (stdlib) — new reverse-direction bridge in the new `kettle-coroutines-runtime` module
- Scala 3 (3.3.8 LTS / 3.9.0, unchanged) — coroutines types derive as ordinary Scala 3 traits/objects via the existing pickler
- `scala.concurrent.Future` (already in `kettle-runtime`) — ergonomic glue only; the real `Job`/`Deferred` object is what Scala code actually interacts with

**Explicitly rejected alternatives:** `cats-effect`, `ZIO`, `Ox` — each is an independently-designed concurrency runtime whose semantics don't correspond 1:1 with kotlinx-coroutines' `Job`-tree model; using any would require hand-translating real semantics rather than deriving real facades.

### Expected Features

All items are residual-fidelity gaps, not net-new product features.

**Must have (table stakes — real, unmodified Kotlin code hits these today):**
- BOUNDS-02 method-level F-bound erasure — stdlib's `.sorted()`/`maxOf`/`minOf`/`coerceIn`
- Value class implementing an interface (`kotlin.time.Duration : Comparable<Duration>`)
- `kotlin.Result<T>` value class — `runCatching {}`, adjacent to the shipped suspend ABI
- Value class as a generic type argument (typed-ID idiom, `List<UserId>`) — consumer-path-only gap
- Nested-plain-class `val` accessor-name gap — lowest complexity, isolated
- Interface/abstract member default parameter values

**Should have (differentiators — real but rare triggers):**
- BOUNDS-01 all-interface intersection bound runtime round-trip — no confirmed real-library trigger; purpose-built fixture recommended
- BOUNDS-02 class-level F-bound (CRTP builder) — highest-risk item; needs new pickler machinery (`TYPEREFsymbol`+prefix writer)
- `PermittedSubclasses` JVM-attribute consumption — capture already done; zero currently-known real trigger
- Inner class of a generic outer, consumer path — path-parity port from IR-plugin path

**Defer / not urgent:**
- DELIVER-02 Zinc per-file granularity proof — measurement spike, not a build task
- SCALACLI-02 — out of scope; scala-cli has no post-resolution extension point
- Platform-specific dispatcher extensions (`Dispatchers.Main`) — explicit anti-feature; Kettle is JVM-generic only

### Architecture Approach

Exactly one new module is needed for the entire v2.0 backlog: `kettle-coroutines-runtime` (Scala-only, depends on `kettle-runtime` plus a real `kotlinx-coroutines-core` artifact; itself NOT purity-guarded). Every other item is a contained fix inside an already-existing module's already-open file. `kettle-runtime` stays byte-unchanged — its `checkRuntimePurity` guard is module-local and does not restrict what a new sibling module may depend on.

**Major components touched by this milestone:**
1. `kettle-mapper` (`JvmErasure.kt`, `KotlinToScala3Mapper.kt`) — erasure/bound mapping, value-class refusals, inner-class refusals; highest file-collision risk (BOUNDS-01/02, value-class deep-cut, unsigned arithmetic, default-args-on-abstract, inner-class-of-generic-outer)
2. `kettle-tasty-emitter` (`Scala3TreePickler.kt`'s `classLevelTypeParam`, `RuntimeBackingSpec.kt`) — pickler-level bound writing (needs new `TYPEREFsymbol`+prefix capability for BOUNDS-02 class-level) and forwarder-emission machinery
3. `kettle-consumer-support` — the one tool-agnostic shared module; hosts new DOCTOR-01 reporting and existing `KotlinJarClassifier`/`DerivedJarCache`
4. New: `kettle-coroutines-runtime` — the reverse-direction CPS bridge, stdlib-only, symmetric to v1.7's `Continuation[T]`/`FutureContinuation`

A recurring mis-framing to correct before phase-planning: three items `PROJECT.md` labels "(consumer path)" (inner class of generic outer, value class in generic position, value-class deep-cut) are actually shared-mapper refusals reached identically by both generation paths — found during consumer-path validation, not caused by anything front-end-specific. Fix phases must be proven against both example suites.

### Critical Pitfalls

1. **COROUTINES-01 — treating `Job`/structured concurrency as an ABI-mapping problem** — v1.7's "thin facade + adapter" model works for a single suspend call but fails for `Job`'s live, mutable parent-child cancellation tree. Mitigate with a mandatory ground-truth spike before any construct-specific work.
2. **COROUTINES-01 — `CancellationException` swallowed by generic error-handling paths** — extending `FutureContinuation`'s "propagate failure" contract to `Job`/`Deferred` risks routing cancellation through the same path as ordinary failure. Mitigate with a dedicated cancellation-path fixture.
3. **"First bound only" erasure is a real, already-measured landmine (BOUNDS-01/02)** — duplicated erasure tables must be updated together and verified against real `javap`-dumped kotlinc output, not dotc's `erasedGlb` — this bug class (A7) already shipped once as a `NoSuchMethodError` despite a clean compile.
4. **A partial BOUNDS-02 fix leaves sibling call sites broken** — type-parameter-bound pickling threads through 5-6 similar but independently-coded call sites; the class-level fix was already "fixed" once and immediately unmasked a new E046 bug. Mitigate by fixturing every named call site.
5. **`kotlin.Result` is compiler magic, not an ordinary value class** — its usage surface interacts with v1.7's suspend-CPS union-return convention. Mitigate with a dedicated `suspend fun f(): Result<T>` interaction fixture.

## Implications for Roadmap

### Phase 1: Tech-debt paydown + coroutines ground-truth spike
**Rationale:** Two v1.7 tech-debt items are "confirmed harmless today" only under preconditions COROUTINES-01's new adapters could invalidate — fix/re-verify both first. Bundle with the mandatory COROUTINES-01 ground-truth spike so the riskiest unknown is measured first.
**Delivers:** Both tech-debt fixes closed; real-JVM-executed proof that a derived `Job` facade's `.cancel()` stops a real running Kotlin coroutine.
**Addresses:** v1.7 tech-debt closure; de-risks all of COROUTINES-01.
**Avoids:** Pitfall 14 (tech-debt recurrence), Pitfall 1 (ABI-mapping mental model).

### Phase 2: Generics/bounds ground-truth spikes
**Rationale:** BOUNDS-01/02's fix must not be attempted before measuring real kotlinc-compiled multi-bound erasure via `javap`. Group with the cheap A1FIX-01-subsumption re-check for item 11 and the METALS-01/DELIVER-02 measurement-only items.
**Delivers:** Ground-truth erasure data for 2/3-bound/mixed shapes; go/no-go on METALS-01 and DELIVER-02.
**Uses:** `javap`, real dotc-compiled TASTY dumps.

### Phase 3: BOUNDS-01/02 method-level erasure + nested-`val`/DOCTOR-01/default-args/PermittedSubclasses cluster
**Rationale:** Contained fixes with no cross-item file contention, now unblocked by Phase 2. Keep BOUNDS-02's class-level `[E046]` fix in a separate phase — architecturally independent and the highest-risk single item.
**Delivers:** stdlib `.sorted()`/`maxOf`/`minOf` fidelity, nested-class property accessor fix, `kettle doctor`, default args on abstract members, `PermittedSubclasses` consumption (or documented no-op).
**Avoids:** Pitfall 6 — sibling call-site fixtures required at the closing gate.

### Phase 4: BOUNDS-02 class-level F-bound + inner-class-of-generic-outer
**Rationale:** Both touch `Scala3TreePickler.classLevelTypeParam`; sequencing adjacently allows shared regression-suite reuse. Highest-risk pickler item in the milestone.
**Delivers:** CRTP-builder F-bound support; inner-class-of-generic-outer consumer-path parity.
**Implements:** New pickler capability (self-referential type-bound writing), grounded against a real dotc-compiled TASTY dump per Pitfall 7.

### Phase 5: Value-class deep-cut + unsigned arithmetic
**Rationale:** Shares `KotlinToScala3Mapper.kt` with Phase 4 but a different code region — sequence separately for clean golden-byte attribution.
**Delivers:** `Comparable`/`Duration` interface-implementing value classes, `kotlin.Result<T>` (dedicated suspend-interaction fixture per Pitfall 8), typed-ID generic-position value classes, correct unsigned comparison/division (boundary-value-tested per Pitfall 9).

### Phase 6+: COROUTINES-01 (scoped last, likely multiple phases)
**Rationale:** Depends on nothing else at the code level, but is the largest, least-measured item — sequencing after bounds work settled reduces risk of rediscovering the same erasure divergence.
**Delivers:** New `kettle-coroutines-runtime` module; derived facades for `CoroutineScope`/`Job`/`Deferred`/`Dispatchers`/`Flow`/`FlowCollector`; new suspend-function-TYPE-parameter mapping; real cancellation, dispatcher-hop, and Flow-as-suspend-interface (never Reactive-Streams) fixtures.
**Uses:** `kotlinx-coroutines-core-jvm` 1.11.0 via existing consumer pipeline; stdlib-only `FunctionN`/`Continuation` bridge.
**Avoids:** Pitfalls 1-4.

### Phase Ordering Rationale
- Spikes precede implementation for both major risk clusters (coroutines' stateful runtime semantics; bounds/erasure's three-independent-erasure-authorities problem) — not optional per this project's established discipline.
- File-hotspot collision avoidance drives phase splitting, not feature grouping — `JvmErasure.kt` and `KotlinToScala3Mapper.kt` are each touched by 2+ independent items.
- COROUTINES-01 is sequenced last because it may rediscover the same generics/erasure residuals the bounds work is closing.
- Tech-debt paydown is first because COROUTINES-01's new adapters build directly on top of the exact code carrying known defects.

### Research Flags

Needs research/spike during phase planning:
- **COROUTINES-01 phases:** suspend-function-TYPE-parameter ABI shape is unverified via `javap`/decompilation — the single most load-bearing unverified claim in the whole research set.
- **BOUNDS-02 class-level phase:** needs a real dotc-compiled TASTY dump studied against `TastyFormat.scala`'s `TYPEREFsymbol` definition.
- **METALS-01:** needs a per-build-tool spike (sbt/Mill BSP export path) before deciding if a fix is required.
- **DELIVER-02:** needs a multi-file sbt consumer project measuring Zinc's own incremental-analysis output directly.
- **Default args on abstract members:** needs a multi-Kotlin-version `javap` measurement.

Phases with standard patterns (skip deep research-phase):
- Nested-`val` accessor-name gap — extends an already-proven forwarder-emission pattern.
- Unsigned arithmetic — rides VALCLASS-01/02's existing mechanism unchanged.
- DOCTOR-01 — `kettle-consumer-support` already computes the decision data needed; purely additive.

## Confidence Assessment

| Area | Confidence | Notes |
|------|------------|-------|
| Stack | MEDIUM | Non-coroutines items need no stack research. COROUTINES-01's recommendation is well-sourced but its most load-bearing claim (suspend-lambda-parameter erasure shape) is explicitly flagged LOW-MEDIUM and unverified. |
| Features | MEDIUM | HIGH for items with a confirmed real-library trigger (BOUNDS-02 method-level, `Duration`, `Result`); LOW for items with no confirmed real-library trigger (BOUNDS-01, BOUNDS-02 class-level, `PermittedSubclasses`, inner-class-of-generic-outer) — will rely on disclosed purpose-built fixtures. |
| Architecture | HIGH | Every non-coroutines integration point is backed by a direct file read with line numbers; only COROUTINES-01, SCALACLI-02, METALS-01, DELIVER-02's exact proof shape are forward-looking (MEDIUM). |
| Pitfalls | HIGH-MEDIUM | HIGH for pitfalls grounded in this project's own measured findings; MEDIUM-HIGH for COROUTINES-01 pitfalls (strong external prior art, no Kettle-specific measurement yet); MEDIUM for the E046/TASTY mechanism. |

**Overall confidence:** MEDIUM-HIGH. The non-coroutines backlog (14 of 15 items) is HIGH confidence. COROUTINES-01 pulls the overall rating down to MEDIUM-HIGH: well-reasoned and precedent-consistent, but genuinely new ground with at least one load-bearing unverified bytecode-shape claim.

### Gaps to Address

- **Suspend-function-TYPE-parameter ABI shape (COROUTINES-01):** not yet verified via `javap`/decompilation. Must be the first thing measured in the coroutines ground-truth spike phase.
- **`kotlinx-coroutines-core` vs. `-jvm` variant resolution across three independent classpath mechanisms** (Gradle, sbt, Mill): needs an explicit per-layer spike.
- **No confirmed real-published-library trigger for several differentiator items** (BOUNDS-01, BOUNDS-02 class-level, `PermittedSubclasses`, inner-class-of-generic-outer, default-args-on-abstract): plan phases around purpose-built fixtures, disclosed explicitly.
- **Whether A1FIX-01/02 already subsumes item 11** (value-class-in-generic-position, consumer path): needs a fresh real-scalac measurement before deciding if new work is needed.
- **No suitable real, unmodified, coroutines-using Kotlin library identified for milestone acceptance** (candidate: Ktor client) — decide during roadmap/phase planning; a disclosed purpose-built fixture is an acceptable fallback if none is found.

## Sources

### Primary (HIGH confidence — direct code/doc reads)
- `.planning/PROJECT.md` — milestone brief, full Deferred-to-v2 backlog, Key Decisions table
- `kettle-runtime/build.gradle.kts` — `checkRuntimePurity` guard mechanics
- `kettle-runtime/src/main/scala/dev/kettle/runtime/{Continuation,FutureContinuation,CoroutineSuspended}.scala`
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/{JvmErasure,KotlinToScala3Mapper}.kt`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt`
- `kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/{KotlinJarClassifier,DerivedJarCache}.kt`
- `.planning/research/unsupported-construct-triage.md` §§ A1, A6, A7, A9, A10
- `.planning/milestones/v1.5-phases/37-lens-f-bound-erasure-fixes/37-06-SUMMARY.md`
- Builders.common.kt, Flow.kt (kotlinx.coroutines GitHub source, fetched directly)
- Kotlin `Iterable<T>.sorted()` API docs, `kotlin.time.Duration` source (JetBrains/kotlin)

### Secondary (MEDIUM confidence)
- Context7 `/kotlin/kotlinx.coroutines`
- kotlinx.coroutines official cancellation docs, Roman Elizarov "Reactive Streams and Kotlin Flows"
- Scala 3 E046 error index, lampepfl/dotty#3919, #10136

### Tertiary (LOW confidence — needs validation)
- Kotlin CPS-transform convention (suspend function TYPE erasure shape) — training-data-backed only, top-priority verification gap
- Typed-ID/DDD value-class idiom, CRTP builder pattern in idiomatic Kotlin — real and named but no single canonical published library found

---
*Research completed: 2026-09-27*
*Ready for roadmap: yes*
