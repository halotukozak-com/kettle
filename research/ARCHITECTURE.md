# Architecture Research: v2.0 Deferred-to-v2 Closure

**Domain:** Integration-point mapping for the v2.0 backlog against Kettle's existing module architecture
(Kotlin→Scala-3-TASTY compiler, 3 generation paths, 4 delivery layers)
**Researched:** 2026-09-27
**Confidence:** HIGH for every item backed by a read source file/line (all except COROUTINES-01, SCALACLI-02,
METALS-01, DELIVER-02's own proof-shape, which are necessarily forward-looking design calls — marked MEDIUM)

## Method

Every claim below is grounded in a real file read this session, not inferred from `PROJECT.md` prose alone.
Exact paths and line numbers are cited so the roadmapper/phase-planner can jump straight to the integration
point. `PROJECT.md`'s own "Deferred to v2" section groups items by user-facing theme; this document regroups
them by which module(s) they actually touch, since that is what determines safe build order.

## System Overview (current, pre-v2.0)

```
┌──────────────────────────── GENERATION (3 paths) ─────────────────────────────┐
│  Path 1: kettle-compiler-plugin  (Kotlin IR, full compiler access)            │
│  Path 2: kettle-metadata-frontend (ASM + kotlin-metadata-jvm, no kotlinc)     │
│  Path 3: Scala 2 → TASTY (NOT STARTED, out of v2.0 scope)                     │
└────────────────────┬───────────────────────────┬──────────────────────────────┘
                      │ both produce              │
                      ▼                           ▼
              kettle-model (pure-Kotlin IR, checkModelPurity-guarded)
                      │
                      ▼
              kettle-mapper (KotlinToScala3Mapper.kt, JvmErasure.kt, Scala3TypeMapping.kt,
                              CaseClassSynthesis.kt, EnumSynthesis.kt, SealedHierarchySynthesis.kt)
                      │
                      ▼
              kettle-tasty-emitter (Scala3TreePickler.kt, RuntimeBackingSpec.kt, JvmDescriptors.kt,
                                     TastyFileWriter, TastyAttributionPass)
                      │
                      ▼
              kettle-consumer (ConsumerMain, DerivedJarAssembler) — headless CLI, path-2-only
                      │
┌─────────────────────┴──────────────────── DELIVERY (4 layers) ────────────────────────────┐
│  kettle-gradle-plugin (KettleDerivedJarTransform, artifact transform)                      │
│  kettle-sbt-plugin (KettleClasspathOverride.scala, managedClasspath override)             │
│  kettle-mill-plugin (KettleClasspathOverride.scala, compileClasspath/runClasspath target) │
│  scala-cli: no native layer — documented export→sbt/mill redirect only                    │
│  shared: kettle-consumer-support (KotlinJarClassifier, DerivedJarCache) — every non-Gradle │
│          layer delegates classification/caching here, never reimplements it               │
└──────────────────────────────────────────────────────────────────────────────────────────┘

  SEPARATE, v1.7-added, zero-dependency runtime bridge (ships on CONSUMERS' classpath, not build-time):
              kettle-runtime (Continuation.scala, CoroutineSuspended.scala, FutureContinuation.scala)
              — guarded by checkRuntimePurity (kettle-runtime/build.gradle.kts): forbids
                "kotlinx-coroutines" on ANY of its 4 classpaths + forbids ANY project() dependency.
```

## Per-Item Integration Analysis

### 1. COROUTINES-01 — full kotlinx-coroutines support

**The purity-guard question, answered directly:** `kettle-runtime/build.gradle.kts`'s `checkRuntimePurity`
task (read in full this session) scans exactly 4 classpaths (`compileClasspath`, `runtimeClasspath`,
`testCompileClasspath`, `testRuntimeClasspath`) belonging to **`:kettle-runtime` itself**, and fails the
build if any resolved artifact name contains `"kotlinx-coroutines"` OR if any `ProjectDependency` appears on
those classpaths. This is a **one-directional, module-local constraint**: it says nothing about what may
depend *on* `kettle-runtime`. A new sibling module that itself has `kotlinx-coroutines-core` on its own
classpath and separately declares `implementation(project(":kettle-runtime"))` does not trip this guard at
all — the guard only ever inspects its own module's 4 configurations.

**Recommendation: a new, separate module — `kettle-coroutines-runtime`** (or similar name) — NOT a
relaxation of `kettle-runtime`'s guard.

- `kettle-runtime` stays byte-unchanged and untouched by v2.0's coroutines work. Its whole design point
  (stated in its own KDoc and in `PROJECT.md`'s Key Decisions table) is that it ships onto every consumer's
  runtime classpath even when that consumer never touches coroutines — reconsidering the guard to admit
  `kotlinx-coroutines-core` would force that dependency onto every existing `suspend fun`-only consumer,
  which is exactly the regression the guard exists to prevent, and would contradict a shipped, audited,
  Key-Decisions-table architectural commitment ("held through the whole milestone, guard never tripped by
  any of Phases 51-55").
- `kettle-coroutines-runtime` is added as its own new Gradle subproject (new `include(...)` line in
  `settings.gradle.kts`, new `kettle-coroutines-runtime/build.gradle.kts`), Scala-only like `kettle-runtime`,
  depending on BOTH `kettle-runtime` (reuses `Continuation[T]`/`COROUTINE_SUSPENDED` bindings and the
  `FutureContinuation` CPS-adapter pattern as the template for a `Job`/`Deferred`/`Flow`-shaped adapter) and
  a real `kotlinx-coroutines-core` artifact (needed to give Scala real, not reimplemented, `CoroutineScope`/
  `Job`/`Deferred`/`Flow` bindings — the same "bind to the real type via `MethodHandles`/real Kotlin classes,
  never reimplement" precedent `kettle-runtime` itself set for `Continuation`).
- Consumers who only use plain `suspend fun` (v1.7's scope) never pull in `kotlinx-coroutines-core` — it
  arrives only when a derived facade actually needs `kettle-coroutines-runtime` on the classpath, i.e. when
  the delivery layer detects the consumed jar itself depends on `kotlinx-coroutines-core` (already
  detectable via each delivery layer's existing dependency-graph walk).

**Where else this touches, beyond the runtime module (three separate layers, sequence matters — see Build
Order):**
- **Extraction/mapper fidelity for `kotlinx-coroutines-core`'s OWN API surface.** `kotlinx-coroutines-core`
  is itself a plain, already-published Kotlin jar with `@Metadata` — the *existing* consumer-side path
  (`kettle-metadata-frontend` + `kettle-mapper` + `kettle-tasty-emitter`, unchanged) can already, in
  principle, derive TASTY for its `CoroutineScope`/`Job`/`Deferred`/`Flow`/`FlowCollector` interfaces the
  same way it derives Arrow/http4k/OkHttp today — no new generation module needed. What IS new: `launch`/
  `async`/`Flow`'s builder functions take a `suspend CoroutineScope.() -> T` LAMBDA parameter (a
  suspend-function-typed argument, not a suspend function ITSELF) — v1.7's SUSPEND-01..08 work covered
  suspend function/method DECLARATIONS, never a function TYPE parameter shaped this way. This is new
  `kettle-mapper`/`kettle-tasty-emitter` mapping work (a new `Scala3TypeRef` shape for a suspend function
  type, likely erasing to `kotlin.jvm.functions.Function2<CoroutineScope, Continuation<T>, Any?>` per the
  same real-compiled-ABI research SUSPEND-02 already did) — genuinely new fidelity surface, not just a
  bridge, and the highest-uncertainty piece of this whole item.
- **Delivery — no changes needed.** Every existing delivery layer (`kettle-gradle-plugin`,
  `kettle-sbt-plugin`, `kettle-mill-plugin`) already substitutes any Kotlin jar carrying `@Metadata` found on
  the classpath, `kotlinx-coroutines-core` included, without modification.

**Confidence:** MEDIUM overall (the purity-guard resolution itself is HIGH — read directly off the guard's
source; the suspend-lambda-as-parameter mapping need is a reasoned inference from SUSPEND-02's precedent,
not yet spiked).

### 2. SCALACLI-02 — scala-cli native wrapper

**No code touched, no new architectural angle found.** `PROJECT.md`'s Out-of-Scope section states this
plainly: v1.3's TSPIKE research (`26-SPIKE-VERDICT.md`) established scala-cli has **no post-resolution
extension point at all** — an architectural fact about scala-cli itself, not a gap in Kettle's own design
that a different module shape could route around. Nothing in this session's reading of Kettle's own delivery
layers (`kettle-gradle-plugin`/`kettle-sbt-plugin`/`kettle-mill-plugin`, all of which hook their HOST tool's
own dependency-resolution/pre-step per the project's own stated constraint) suggests scala-cli exposes an
equivalent hook Kettle simply hasn't found yet — the blocker is on scala-cli's side.

**Recommendation:** stays closed for v2.0 unless a fresh scala-cli release genuinely adds an extension
point (worth one WebSearch-style external check at phase-planning time, given scala-cli ships frequently),
in which case it would be a wholly new delivery-layer module (`kettle-scalacli-plugin`, mirroring the
sbt/mill shape) — not a rework of any existing module. Absent that, no phase should be spent here; the
existing `export --sbt`/`--mill` redirect (SCALACLI-01, already shipped) remains the answer.

**Confidence:** HIGH (this is a re-confirmation of an already-settled, already-researched verdict, not a new
finding).

### 3. METALS-01 — Metals/BSP-visible derived symbols

**Integration point:** neither `kettle-sbt-plugin` nor `kettle-mill-plugin` currently does anything
BSP-specific — both only override `managedClasspath`/`compileClasspath`+`runClasspath`
(`kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/KettleClasspathOverride.scala`,
`kettle-mill-plugin/src/dev/kettle/mill/KettleClasspathOverride.scala`, both read this session). The real,
already-flagged risk (`PROJECT.md`) is that sbt's and Mill's BSP export path is computed independently of
the classpath override each plugin performs — sbt's `bloopInstall`/BSP server export and Mill's own
`mill.bsp` export may each snapshot dependency info through a DIFFERENT code path than the one
`KettleClasspathOverride.substitute` patches, so an IDE navigating via BSP could see the ORIGINAL
plain-Kotlin jar, not the derived one, even though compilation itself is correct.

**What a fix needs, concretely:** a per-tool spike (not a code change yet) measuring whether sbt's own BSP
export (`sbt bloopInstall` or `sbt --client` BSP mode) reads `externalDependencyClasspath`/`managedClasspath`
AFTER `KettlePlugin`'s override is applied, or reads dependency resolution reports directly (bypassing the
override entirely) — and the Mill-side equivalent for `mill.bsp.BSP/install`. If either tool's BSP export
bypasses the override, the fix is tool-specific (a second, BSP-scoped override hook per tool — there is no
shared abstraction for this the way `kettle-consumer-support` shares classification/caching, because BSP
export is a build-tool-internal mechanism neither sbt nor Mill exposes a common API for).

**New component:** likely none beyond a new `substitute`-equivalent call site inside each of
`KettlePlugin.scala`/`KettleModule.scala`, IF the spike finds the override needs to run twice (once for
compile/runtime classpaths, once for whatever the BSP exporter reads). No new module.

**Confidence:** MEDIUM (the risk statement is HIGH-confidence, sourced from `PROJECT.md`'s own explicit
flag; the fix shape is a reasoned prediction pending the spike this item still needs).

### 4. DOCTOR-01 — `kettle doctor`/`--dry-run` diagnostic

**Integration point: `kettle-consumer-support`** (`kettle-consumer-support/src/main/kotlin/dev/kettle/
consumer/support/KotlinJarClassifier.kt` and `DerivedJarCache.kt`, both read this session). This module
already exists FOR EXACTLY this purpose — it is Kettle's one tool-agnostic module, created in v1.3
specifically to be shared unchanged by every delivery layer (`SHARE-01/02/03`, `PROJECT.md` Key Decisions:
"jar-classification and cache-key logic ... lives in one new, tool-agnostic module, never copy-pasted per
tool"). `KotlinJarClassifier` already answers "is this a Kotlin runtime jar to pass through" / "does this
carry `@Metadata`" — i.e., already computes exactly the per-dependency substitution DECISION `doctor` needs
to report; `DerivedJarCache.lookup` already answers "would this be a cache hit or a fresh derive."

**What's new:** a `KettleDoctorReport` (or similar) function added to `kettle-consumer-support` that, given a
classpath + cache root, walks it using the EXISTING `KotlinJarClassifier`/`DerivedJarCache` calls and returns
a structured "would substitute / would skip / cache hit / cache miss, and why" result — no new classification
or caching logic, purely a read-only reporting wrapper around what already exists. Each delivery layer then
gets a thin new entry point that calls this and prints it:
- `kettle-gradle-plugin`: a new Gradle task (e.g. `kettleDoctor`) alongside the existing
  `KettleDerivedJarTransform`.
- `kettle-sbt-plugin`: a new sbt task in `KettlePlugin.scala`, calling the same
  `KettleClasspathOverride`-adjacent logic in dry-run mode (reusing its existing
  `KotlinJarClassifier`/`DerivedJarCache` delegation, never re-deriving).
- `kettle-mill-plugin`: a new Mill target in `KettleModule.scala`, same pattern.

This is the textbook case for `kettle-consumer-support`'s own reason for existing — the risk flagged in
`PROJECT.md` ("needs to work uniformly across ALL delivery layers") is exactly what SHARE-01/02/03 already
solved for classification/caching; `doctor` is additive reporting on top of that same shared logic, not a
new cross-cutting mechanism.

**New component:** one new function/class inside `kettle-consumer-support` (not a new module), plus one new
thin task/target per delivery layer (mirroring how each layer already wires the shared classifier/cache).

**Confidence:** HIGH — grounded directly in the module's own already-shipped design intent and its two real
source files.

### 5. BOUNDS-01 / BOUNDS-02 — intersection bounds & F-bounds

Confirmed as ONE shared underlying mechanism split across two exact files, both read this session:

- **`kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt`** (and its documented, hand-kept-in-sync
  duplicate `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt`) — the
  `descriptorOf` `DeepRecursiveFunction`'s `ref.isTypeParamRef` branch (lines 68-71) erases ANY bounded type
  parameter to its FIRST bound's own raw erasure via `typeParamBounds[ref.simpleName]`, or to
  `Ljava/lang/Object;` if unbounded — this is Kettle's own choice, independent of what dotc's `erasedGlb`
  would compute for a MULTIPLE-interface-bound case. `overloadKey` (line 104) is the only current consumer.
- **`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`**'s `mapTypeParam` — its
  `FBOUNDED_METHOD_TYPE_PARAMETER` guard was ALREADY narrowed in v1.5 Phase 37 (confirmed via
  `37-06-SUMMARY.md`, read this session) from "any self-referencing method type param" to "self-referencing
  AND `remainingBounds.size > 1`" — i.e., the SINGLE-bound F-bound case (`fun <T : Comparable<T>> maxOf`) is
  **already shipped** (Phase 37/FBOUND-01). What remains refused, confirmed by that same summary's own
  rationale comment, is exactly the MULTI-bound case: "the real remaining divergence (`erasedGlb`'s
  lexicographic tie-break vs Kotlin's first-bound erasure)." **This IS BOUNDS-01's own "all-interface
  intersection-bound" case** — they are the same erasure-divergence mechanism, one at the class level
  (BOUNDS-01) and one at the method level (BOUNDS-02's remaining half), not two separate bugs.
- **`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt`**'s
  `classLevelTypeParam` (line 988) — writes a class-level `TYPEPARAM`'s `TYPEBOUNDS` via a direct `typeRef`
  call. For `class Sorter<T : Comparable<T>>`, this self-references `T` inside its own upper bound; A1's
  fix (Phase 34.1) resolved the earlier tag-confusion (`MatchError: 162`) but UNMASKED a genuine dotc
  `[E046]` "Cyclic reference while unpickling definition" (confirmed reproducing IDENTICALLY on Scala 3.9.0,
  `.planning/research/unsupported-construct-triage.md` § A9, read this session) — this needs a
  `TYPEREFsymbol` + prefix-writer capability `classLevelTypeParam` does not currently have (a self-reference
  needs to be written as a genuine back-reference to the type parameter's own not-yet-fully-resolved symbol,
  not eagerly resolved via a fresh `typeRef` call the way an ordinary bound is).

**Build-order dependency, explicitly confirmed:** BOUNDS-02's class-level `[E046]` blocker (the
`Scala3TreePickler.classLevelTypeParam` fix) is **architecturally independent** of BOUNDS-01/BOUNDS-02's
method-level erasure residual (`JvmErasure.descriptorOf` + `mapTypeParam`'s multi-bound guard) — one is a
pickler-emission-time TASTY-shape bug (dotc can't UNPICKLE it), the other is a forwarder-erasure DESIGN
choice (dotc and kotlinc erase multi-bound generics differently, and Kettle's forwarder must pick one). They
do NOT block each other and can be split into two separate phases/plans. However, both live in the
`kettle-mapper`↔`kettle-tasty-emitter` boundary and both need the SAME kind of real-scalac ground-truth
measurement (what does dotc's own `erasedGlb` actually compute, byte-for-byte, for a two-interface-bound
case) before either is implemented — a single shared research/spike plan measuring both is reasonable, even
if the two fixes land in separate phases.

**New component:** none — both are contained fixes inside three already-identified, already-open-for-editing
files. No new module.

**Confidence:** HIGH for all three integration points (each backed by a direct file read); MEDIUM for the
exact shape of the eventual fix (both need a real-dotc-behavior spike first, per this project's own "measured
not assumed" discipline — no fix should be attempted before that measurement, mirroring the Phase 37
precedent).

### 6. Value-class deep-cut & unsigned-arithmetic semantics

**Integration point: `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`** — every
value-class-shape refusal (generic/nullable/`Any` position ~line 653-663 and ~1332-1340, vararg-of-value-class
~1250, value-class+default-param ~1281-1286, suspend+value-class compounding ~1314-1319) is a
`refuseAndAbortIfUnrepresentable`/`refuseAndAbort` call **inside this single shared mapper file** — confirmed
this session by direct grep, not inferred. This means the value-class deep-cut is **shared-mapper work,
reached identically by BOTH the compiler-plugin path and the consumer path** — it is NOT front-end-specific
despite `PROJECT.md` bundling it near consumer-path items in the backlog prose (that prose describes where
gaps were FOUND, not where the fix lives). Any deep-cut fix (nested value class, interface-implementing value
class, non-primitive underlying type, `kotlin.Result`) needs to walk this same `valueClassMangledHost`
tracking already present in the function and extend the existing mangled-name-forwarder mechanism
(`RuntimeBackingSpec.kt` in `kettle-tasty-emitter`, the "erase-everywhere" mechanism from v1.1 Phase 17,
confirmed still the frozen design choice per `PROJECT.md`'s Key Decisions table) rather than introducing a
second value-class representation.

**Unsigned-arithmetic semantics** rides the exact same VALCLASS-01/02 mechanism (per `PROJECT.md`: "rides
VALCLASS-01's mechanism unchanged") — fixing correct `+`/`-`/comparison (not just round-trip) means emitting
real operator forwarders for `UInt`/`ULong`/etc. the same way ordinary `operator fun` forwarders are already
emitted (`KotlinToScala3Mapper.kt`'s existing `isOperator`/`operatorAlias` machinery, same file, confirmed
present at line ~1454). This is additive forwarder generation, not new architecture.

**New component:** none. Both items are contained kettle-mapper + kettle-tasty-emitter fixes.

**Confidence:** HIGH (all locations directly read).

### 7. Default args on abstract members

**Integration point:** `kettle-mapper` (function/parameter mapping, same neighborhood as the existing
`DEFARG-01/02/03` work from v1.1 Phase 14, which shipped concrete-member defaults only) plus
`kettle-tasty-emitter`'s `RuntimeBackingSpec.kt`/default-forwarder machinery (`buildDefaultForwarder`,
referenced in the companion-forwarder code read this session at `RuntimeBackingSpec.kt` ~line 979). An
abstract member has NO method body to synthesize a `$default$N` bridge from (Kotlin's own convention puts
the default VALUE computation in the calling convention's synthetic bridge on a CONCRETE class, not on the
abstract declaration) — this needs new logic deciding what an abstract-with-defaults declaration erases to
when there is no concrete implementation to hang the default-computing bridge off of. Shared-mapper work,
same class of problem DEFAULTBRIDGE-01 (v1.5 Phase 39) already solved for the concrete case — that phase's
fix is the direct precedent to extend, not a fresh design.

**New component:** none.

**Confidence:** MEDIUM (integration point is HIGH-confidence; the exact fix shape needs the DEFAULTBRIDGE-01
precedent re-read at planning time, not done this session for time reasons).

### 8. EXTRACT-02's PermittedSubclasses (captured, unconsumed)

**Integration point:** capture already lives in `kettle-metadata-frontend/src/main/kotlin/dev/kettle/
metadata/AsmClassFacts.kt` (confirmed this session, line 42's own KDoc: "The `PermittedSubclasses` attribute
... captured ... never throws"). This is **front-end-specific and consumer-path-only** — the compiler-plugin
path has full IR access and doesn't need a JVM-attribute-level signal for sealed-hierarchy completeness at
all, so this genuinely only matters to `kettle-metadata-frontend`. Consuming it would mean cross-referencing
`AsmClassFacts`'s captured list against `kettle-mapper`'s `SealedHierarchySynthesis.kt` exhaustiveness logic
— using `PermittedSubclasses` as an authoritative Java-17+-classfile-level completeness check for a sealed
hierarchy's member set, as a fallback/cross-check when Kotlin's own `@Metadata` sealed-subclass list might be
incomplete or absent (pre-Java-17 bytecode, per the item's own history: "real Arrow's Java-8 bytecode carries
no such attribute, so nothing forces consumption").

**New component:** none — wiring an already-captured fact into an already-existing consumer (
`SealedHierarchySynthesis.kt`), both already-open files.

**Confidence:** HIGH (capture location directly read); MEDIUM on the exact consumption design (no real
library case yet identified where `@Metadata` and `PermittedSubclasses` actually disagree — may end up
being a "prove it can't happen, document it" outcome rather than new code, matching this project's own
"measured, not forced" precedent, e.g. SPEED-06's NO-GO).

### 9. Nested-plain-class `val` accessor-name gap

**Integration point, confirmed as a genuinely shared-mapper naming choice, NOT a front-end population gap**
(directly quoting the v1.2 Phase 24 finding re-confirmed this session): `KPropertyDecl.jvmGetterName`
(`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt:245`) is populated correctly by
BOTH front-ends — confirmed the consumer-path population site,
`kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt:178`
(`jvmGetterName = property.getterName()`), reads it faithfully off real Kotlin metadata. The gap is that
`KotlinToScala3Mapper.kt`'s `KPropertyDecl.map` (line 1494, read this session) threads `jvmGetterName` into
`Scala3ValDef` but the DOWNSTREAM consumer of that field — the ordinary (non-companion) class-member property
accessor emission path — does not currently choose the JVM-real getter name (`getName()`) for a NESTED
class's property the way it apparently does for a TOP-LEVEL one; only `RuntimeBackingSpec.kt`'s
COMPANION-object value-forwarder path (confirmed reading `jvmGetterName` at lines ~940/966, itself a v1.5
COMPANION-01/02 addition) currently consumes this field for forwarder-naming purposes. The fix is most likely
extending that SAME forwarder-emission pattern (an alternate-named forwarder pointing at the same underlying
declaration, the identical mechanism `jvmMethodName`'s `@JvmName` forwarder already uses at
`KotlinToScala3Mapper.kt:1481-1483`) to ordinary nested-class properties, not a front-end change.

**New component:** none — extends an already-proven forwarder-emission pattern (used three times already:
`@JvmName` methods, companion constants, companion factories) to one more case.

**Confidence:** HIGH on WHERE the gap is (re-confirmed against the v1.2 Phase 24 written record + this
session's own read of the current `jvmGetterName` call sites); MEDIUM on the exact forwarder shape needed
until a real spike confirms the top-level case's own mechanism to mirror.

### 10. Inner class of a generic outer (previously described as "consumer path")

**Correction to the backlog's own framing, confirmed by direct code read:** the refusal lives in
`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`'s `innerRefusalReason` (line
247-251): `inner.isOuterGeneric -> "an inner class of a generic outer captures the outer's type parameters,
which Kettle does not represent..."`. This is **shared-mapper code, reached identically by both generation
paths** — it was FOUND during v1.2 Phase 24's consumer-path validation work (hence `PROJECT.md`'s "(consumer
path)" annotation), but the refusal itself is not consumer-path-specific; the compiler-plugin path hits the
exact same guard for the exact same Kotlin shape. Fixing it means: (1) `kettle-mapper` — `KClassDecl`'s
inner-class mapping needs to fold the outer's type parameters into the inner class's own class-level
`TYPEPARAM` list (extending the existing v1.1 Phase 13 INNER-01 "fold outer into inner's primary
constructor" mechanism to also fold outer TYPE parameters, not just the outer VALUE); (2) `kettle-tasty-
emitter` — `Scala3TreePickler.kt`'s `classLevelTypeParam` (the SAME function BOUNDS-02's class-level fix
touches, item 5 above) needs to correctly reference the folded-in outer type parameters from the inner
class's own type-parameter list.

**Build-order implication:** because this and BOUNDS-02's class-level fix both touch
`Scala3TreePickler.classLevelTypeParam`, sequencing them in the SAME phase (or immediately adjacent phases
with a shared regression suite) reduces risk of one fix's golden-byte movement masking the other's — but
they are not a hard prerequisite of each other; either can land first.

**New component:** none.

**Confidence:** HIGH.

### 11. Value class in a generic position (`List<UserId>`) / `class X : Interface<Concrete>`

Confirmed shared-mapper, same as items 6 and 10: `KotlinToScala3Mapper.kt` lines ~653-663 refuse a value
class at a generic/`Any`/type-parameter position via `refuseAndAbortIfUnrepresentable`. `class X :
Interface<Concrete>` is explicitly the A1 family's own `APPLIEDtpt`(162) tag-confusion shape (`PROJECT.md`
Deferred-to-v2 entry cites this literally) — A1's OWN fix (Phase 34.1) already resolved this tag-selection
bug at all four then-known call sites (`identTpt`, `classLevelTypeParam`'s `TYPEBOUNDS`,
`selfAwareCtorParamTpt`'s applied branch, `classParentApply`, confirmed via `unsupported-construct-triage.md`
lines 84-94, read this session). What's flagged as still-deferred here is specifically the CONSUMER-PATH's
own remaining refusal matching "the pre-existing IR-plugin path's own limits, not a new gap" (`PROJECT.md`) —
i.e., this item may already be substantially addressed by A1FIX-01/02 and needs a fresh MEASUREMENT (does
the consumer path's refusal still fire post-A1, or was it already silently subsumed?) before any new code is
written. This is a strong candidate for a short verification/spike plan rather than an implementation plan.

**New component:** none; likely a verification task, possibly a no-op "already fixed, remove the stale
refusal" fix.

**Confidence:** MEDIUM — the A1 fix's scope is HIGH-confidence (directly documented), but whether it fully
subsumes this specific backlog item needs a fresh real-scalac measurement this research did not run.

### 12. DELIVER-02 — Zinc per-file granularity proof

**Integration points, confirmed by direct read:**
- `kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/DerivedJarCache.kt` — cache identity
  is the triple `(jarContentHash, kettleVersion, scalaVersion)`, keyed on the SHA-256 of the ENTIRE original
  jar's bytes (`entryFile`, confirmed this session). This is whole-jar granularity by design — a single
  changed class anywhere in a dependency invalidates and regenerates the WHOLE derived jar as one unit.
- `kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/KettleClasspathOverride.scala` — `substitute` (read this
  session) replaces a classpath ENTRY (a whole jar `Attributed[File]`) with the derived jar; sbt/Zinc then
  sees one opaque classpath jar, same as any ordinary library dependency.

**What the proof actually needs to measure:** NOT a change to Kettle's own cache-key granularity (that
tradeoff is already the settled, documented, non-blocking v1.2 decision — "the narrower REQUIREMENTS.md
wording is satisfied," per `PROJECT.md`). The open question is downstream: when a dependency-version bump
changes ONE class inside the derived jar, does sbt's own Zinc incremental-compilation name-hashing correctly
recompile only the consumer SOURCE FILES that actually reference the changed class's API (Zinc's own
class-level API-change tracking, independent of Kettle), or does swapping in a wholly-new derived jar file
(new SHA-256, new cache entry, per `DerivedJarCache`'s own granularity) cause Zinc to treat the ENTIRE
dependency as changed and recompile everything transitively touching it regardless of which specific classes
moved? This is a real-scratch-project measurement (mirroring the TSPIKE-01/02 methodology from v1.3 Phase
26 — read Zinc's own `inc_compile.zip`/analysis store or `-Yjar-compression-level`-style diagnostics after
two consecutive builds differing by one derived class) — no Kettle code changes are implied by the
measurement itself; a positive result closes the item as "verified, no code change needed" (the likely
outcome, since Zinc's per-file tracking operates on the CONSUMER's compiled `.class` API dependencies, not
on Kettle's own jar-assembly granularity) and a negative result would need new work in
`kettle-sbt-plugin` only (finer-grained classpath entries are not a realistic target — jars are the atomic
unit sbt's classpath model works with).

**New component:** none; a spike/measurement plan, sbt-specific, does not touch Mill or Gradle (Zinc is
sbt's own incremental compiler; this item's granularity concern per `PROJECT.md` is written specifically
against "Zinc/Bloop incremental compilation").

**Confidence:** HIGH on integration points; MEDIUM on outcome (a reasoned prediction of the likely spike
result, not yet measured).

### 13. v1.7 tech debt: `Future.fromSuspend`'s Unit-boxing gap

**Integration point, confirmed exactly:** `kettle-runtime/src/main/scala/dev/kettle/runtime/
FutureContinuation.scala` (read in full this session) — the `fromSuspend[T]` extension method's fast path,
`case outcome => continuation.complete(outcome.map(_.asInstanceOf[T]))`, and `resumeWith`'s
`case value: T @unchecked => complete(Success(value))` both pass through whatever object the underlying
Kotlin suspend call returns. For a `Unit`-returning Kotlin `suspend fun`, that object is Kotlin's real
`kotlin.Unit.INSTANCE` singleton, not Scala's `()` — the `asInstanceOf[T]`/pattern match never re-maps it, so
`Future[Unit]` completes holding the WRONG runtime value (still type-correct at compile time since both are
`Unit`-typed from Scala's perspective, but a real object-identity/singleton mismatch at runtime).

**The fix, precisely scoped:** a single `if T =:= Unit / value.isInstanceOf[kotlin.Unit] then ()` normalization
step inserted at the point each of these two call sites hands the value to `complete`/`Success`. This is the
ONLY file this item touches — no `kettle-mapper`, no `kettle-tasty-emitter` change, since the derived TASTY
facade's ABI shape itself is already correct (SUSPEND-02 proved this); the bug is purely in this ONE
Scala-side adapter's own value handling. Zero interaction with any other v2.0 item — fully independent,
safe to land first or last.

**New component:** none.

**Confidence:** HIGH.

### 14. v1.7 tech debt: `JvmErasure.overloadKey`'s `trailingUsingParam` exclusion

**Integration point, confirmed exactly:** `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt`,
`overloadKey` (line 104-106, read in full this session): `(listOfNotNull(def.receiverParam) +
def.contextParams + def.params)` — deliberately omits `def.trailingUsingParam` (the field defined at
`kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt:338`, confirmed this session, set only on
a suspend-derived `DEFDEF` per line 355's own `require`). The fix is a one-line addition —
`listOfNotNull(def.receiverParam, def.trailingUsingParam) + def.contextParams + def.params` (or equivalent
ordering-preserving change) — to the SAME `overloadKey` function BOUNDS-01/02's method-level fix (item 5)
also touches, but for a DIFFERENT reason (BOUNDS touches `descriptorOf`'s type-parameter-erasure branch;
this touches `overloadKey`'s own parameter-list assembly) — no actual code overlap, just file-adjacency.

**Build-order implication:** currently confirmed HARMLESS (per `PROJECT.md`: "only consulted by
`resolveDefaultOverloadCollisions`, and suspend+default is refused earlier unconditionally") — this can land
in ANY phase, including a pure hygiene/cleanup phase, with zero risk of interacting with COROUTINES-01's own
new suspend-lambda-parameter mapping (item 1), since that work is additive to `kettle-mapper`'s TYPE-mapping
side, not to `overloadKey`'s collision-detection side. Recommended to land EARLY and cheaply (same
file-touch class as item 13), since both are pure debt paydown with no design uncertainty.

**New component:** none.

**Confidence:** HIGH.

## Cross-Cutting Observations for the Roadmapper

### A recurring mis-framing worth correcting before phase-planning

Three backlog items `PROJECT.md` frames as "(consumer path)" — inner class of a generic outer (item 10),
value class in a generic position (item 11), and implicitly the value-class deep-cut (item 6) — are, per
this session's direct code reads, **shared-mapper refusals reached identically by both generation paths**.
They were FOUND during consumer-path validation work (v1.2 Phase 24), not CAUSED by anything
front-end-specific. This matters for phase scoping: a fix phase for any of these should plan its acceptance
proof against BOTH the compiler-plugin path (e.g. `examples/feature-showcase`/`arrow-showcase`) and the
consumer path (e.g. `examples/consumer-showcase`), matching this project's own "measured against both paths
where the fix is shared" discipline (already the pattern for BOUNDS-01/02, VALCLASS-01/02, A1FIX-01/02) —
NOT scoped as consumer-path-only work.

### Shared file hotspots across multiple backlog items

| File | Items that touch it |
|------|---------------------|
| `kettle-mapper/JvmErasure.kt` | BOUNDS-01/02 (method-level erasure), item 14 (`overloadKey`) |
| `kettle-mapper/KotlinToScala3Mapper.kt` | BOUNDS-02 (`mapTypeParam`), value-class deep-cut, unsigned arithmetic, default-args-on-abstract, inner-class-of-generic-outer, value-class-in-generic-position |
| `kettle-tasty-emitter/Scala3TreePickler.kt` (`classLevelTypeParam`) | BOUNDS-02 class-level `[E046]`, inner-class-of-generic-outer's type-param folding |
| `kettle-tasty-emitter/RuntimeBackingSpec.kt` | default-args-on-abstract, nested-`val`-accessor gap (extending the existing forwarder pattern) |

Two genuine file-level collision risks worth calling out to the phase-planner: `JvmErasure.kt` and
`KotlinToScala3Mapper.kt` are each touched by 2+ independent items. Landing BOUNDS work and the value-class/
inner-class work in the SAME phase risks entangled diffs that make golden-byte-movement attribution (this
project's own established regression-detection method, used at every prior milestone) ambiguous. Prefer
sequencing them as separate phases even though they share a file, each with its own closing gate, rather than
folding them together for "efficiency."

### New modules needed across the whole backlog

Exactly ONE new module is needed for the entire v2.0 backlog: **`kettle-coroutines-runtime`**
(COROUTINES-01's runtime bridge, item 1). Every other item is a fix inside an already-existing module's
already-open file. This is a notably smaller new-module footprint than v1.7 (which added `kettle-runtime`)
or v1.5 (which added `kettle-util`) — most of v2.0's backlog is genuinely closing residuals inside the
existing architecture, not extending it, with COROUTINES-01 as the one deliberate exception the milestone
brief itself flags as "materially larger... a meaningful slice of a concurrency runtime."

## Suggested Build Order (dependency-driven, for the roadmapper)

Grouped into waves; items within a wave have no ordering dependency on each other and could in principle be
parallel phases, but the project's own established discipline (never touch a closed phase's frozen boundary
concurrently, sequential plan execution within a phase) argues for sequential phases even within a wave.

**Wave 0 — pure debt paydown, zero design uncertainty, do first (cheap, de-risks nothing else but costs
almost nothing):**
- Item 13 (`Future.fromSuspend` Unit-boxing) — `kettle-runtime` only, fully isolated.
- Item 14 (`overloadKey`'s `trailingUsingParam` exclusion) — `kettle-mapper` only, fully isolated, confirmed
  harmless today.

**Wave 1 — required ground-truth spikes, before ANY of Wave 2/3's fixes are attempted (matches this
project's own "measured, not assumed" discipline — Phase 37's own precedent for exactly this class of bug):**
- A real-dotc-`erasedGlb` measurement for multi-interface-bound erasure (feeds BOTH BOUNDS-01's class-level
  case and BOUNDS-02's method-level residual, item 5) — one shared spike, not two.
- A real-scalac re-measurement of whether A1FIX-01/02 already subsumed item 11's consumer-path refusal
  (cheap, may close the item with zero new code).
- METALS-01's sbt/Mill BSP-export-path probe (item 3) — needed before deciding whether a fix is even
  required.
- DELIVER-02's Zinc-per-file measurement (item 12) — needed before deciding whether a fix is even required.

**Wave 2 — contained fixes with no cross-item file contention:**
- Item 8 (EXTRACT-02 PermittedSubclasses consumption) — `kettle-metadata-frontend` + `SealedHierarchySynthesis.kt`, isolated.
- Item 9 (nested-`val` accessor-name gap) — extends the existing forwarder pattern, isolated once its own
  small spike (mirroring the top-level case's mechanism) confirms the shape.
- Item 7 (default args on abstract members) — extends DEFAULTBRIDGE-01's precedent, isolated.
- DOCTOR-01 (item 4) — additive to `kettle-consumer-support`, zero interaction with any fidelity work.

**Wave 3 — the `JvmErasure`/`KotlinToScala3Mapper`/`Scala3TreePickler` cluster (sequence internally, per the
File Hotspots note above, even though none is a hard prerequisite of another):**
- BOUNDS-01 + BOUNDS-02's method-level residual (item 5, erasure half) — consumes Wave 1's `erasedGlb` spike.
- BOUNDS-02's class-level `[E046]` blocker (item 5, pickler half) — independent of the erasure half; can run
  before, after, or as a separate phase.
- Inner-class-of-a-generic-outer (item 10) — shares `classLevelTypeParam` with BOUNDS-02's class-level fix;
  sequence immediately adjacent to it for shared regression-suite reuse, not necessarily before it.
- Value-class deep-cut + unsigned-arithmetic semantics (item 6) — same file (`KotlinToScala3Mapper.kt`) as
  the above but a different code region; safe to run before or after, just not literally concurrently.
- Value-class-in-generic-position (item 11) — likely a short verification/no-op after Wave 1's spike; land
  wherever convenient once that spike's result is known.

**Wave 4 — COROUTINES-01 (item 1), scoped LAST given its size and its own dependency on prior waves:**
- Depends on nothing else being fixed first at the CODE level (kettle-runtime stays untouched; the new
  `kettle-coroutines-runtime` module is additive), but is the single largest, least-measured item in the
  backlog (a "meaningful slice of a concurrency runtime," per the milestone's own framing) and should not
  compete for the same reviewer/context budget as the BOUNDS/value-class cluster in Wave 3, since
  `launch`/`async`/`Flow`'s suspend-lambda-parameter mapping is itself new fidelity surface that may surface
  its OWN new generics/erasure residuals (e.g. `Flow<T>`'s own variance, `CoroutineScope`'s own
  intersection-type receiver shape) that could retroactively depend on Wave 3's bounds work having already
  landed. Scoping it last, after Wave 3's own erasure/bounds work is settled, reduces the chance of
  COROUTINES-01 rediscovering and re-fixing the SAME `erasedGlb`-class divergence Wave 3 already closed.
- SCALACLI-02 (item 2) stays out of the build order entirely — no code work is scoped for v2.0 unless an
  external scala-cli change is found; treat as a standing "check at milestone start, no phase unless GO."

## Sources

- `/Users/bartlomiejkozak/IdeaProjects/kettle/.planning/PROJECT.md` (full read, this session) — milestone
  brief, backlog items, architecture bullets, Key Decisions table.
- `/Users/bartlomiejkozak/IdeaProjects/kettle/kettle-runtime/build.gradle.kts` (full read) —
  `checkRuntimePurity` guard mechanics.
- `/Users/bartlomiejkozak/IdeaProjects/kettle/kettle-runtime/src/main/scala/dev/kettle/runtime/
  FutureContinuation.scala` (full read) — Unit-boxing gap's exact location.
- `/Users/bartlomiejkozak/IdeaProjects/kettle/kettle-mapper/src/main/kotlin/dev/kettle/mapper/
  JvmErasure.kt` (full read) — `descriptorOf`, `overloadKey`.
- `/Users/bartlomiejkozak/IdeaProjects/kettle/kettle-mapper/src/main/kotlin/dev/kettle/mapper/
  KotlinToScala3Mapper.kt` (targeted reads: lines 225-270, 640-670, 1170-1350, 1450-1510) —
  `innerRefusalReason`, value-class refusals, `jvmMethodName`/`@JvmName` forwarder pattern, `KPropertyDecl.map`.
- `/Users/bartlomiejkozak/IdeaProjects/kettle/kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/
  pickle/Scala3TreePickler.kt` (targeted read: lines 980-1020) — `classLevelTypeParam`.
- `/Users/bartlomiejkozak/IdeaProjects/kettle/kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/
  classfile/RuntimeBackingSpec.kt` (targeted read: lines 930-980) — `jvmGetterName` consumer sites.
- `/Users/bartlomiejkozak/IdeaProjects/kettle/kettle-model/src/main/kotlin/dev/kettle/model/intermediate/
  KotlinDecls.kt` and `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` (targeted reads) —
  `jvmGetterName`, `trailingUsingParam` field definitions.
- `/Users/bartlomiejkozak/IdeaProjects/kettle/kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/
  AsmClassFacts.kt` and `MetadataMemberExtractor.kt` (targeted reads) — `PermittedSubclasses` capture,
  `jvmGetterName` population.
- `/Users/bartlomiejkozak/IdeaProjects/kettle/kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/
  support/DerivedJarCache.kt` (full read) — cache-key granularity.
- `/Users/bartlomiejkozak/IdeaProjects/kettle/kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/
  KettleClasspathOverride.scala` (targeted read) — sbt substitution mechanism.
- `/Users/bartlomiejkozak/IdeaProjects/kettle/settings.gradle.kts` — module inclusion list (confirms
  `kettle-sbt-plugin`/`kettle-mill-plugin` are separate, non-Gradle-included builds).
- `.planning/research/unsupported-construct-triage.md` §§ A1, A6, A7, A9, A10 (targeted read) — BOUNDS-02
  class-level `[E046]` history, A1 fix scope, remaining erasure divergence.
- `.planning/milestones/v1.5-phases/37-lens-f-bound-erasure-fixes/37-06-SUMMARY.md` (targeted read) —
  FBOUND-01's exact narrowing (single-bound shipped, multi-bound still refused), confirming BOUNDS-01/02's
  remaining scope.
- `.planning/milestones/v1.2-phases/24-arrow-plain-jar-validation-+-v1.1-fidelity-reach/24-06-SUMMARY.md`,
  `24-REACH-LEDGER.md` (targeted read) — nested-`val`-accessor gap's own "frozen shared-mapper/emitter
  choice, not a front-end gap" finding, re-confirmed against this session's own code read.

---
*Architecture research for: Kettle v2.0 Deferred-to-v2 Closure*
*Researched: 2026-09-27*
