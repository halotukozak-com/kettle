# Phase 151: UNSUP-ZERO-01 - Research

**Researched:** 2026-11-12
**Domain:** Kettle (Kotlin -> Scala 3 TASTY derivation). Mapper / runtime-backing / metadata-frontend refusal registry (`UnsupportedConstruct`).
**Confidence:** MEDIUM. Census (sections 1-2) is HIGH (read from source and docs this session). Class (b) mechanisms are MEDIUM/LOW: almost all are predictions from code reading and the 2026-11-10 planning notes; none was re-measured here. Per `kettle-measurement-first-planning`, every (b) lift starts with a measurement plan.

<user_constraints>
## User Constraints (from CONTEXT.md)

No CONTEXT.md exists for Phase 151. The binding inputs are the orchestrator brief (user decision 2026-11-12), the ROADMAP Phase 151 goal and the standing user decisions in `.planning/notes/2026-11-10-support-all-unsupported-constructs.md` ("Decyzje usera" block) and STATE.md "Standing Rules".

### Locked Decisions
- Census every refusal (enum entries, uses in mapper / metadata-frontend / compiler-plugin / consumer, docs, FEATURE_PARITY counts), classify each as (a) liftable now, (b) liftable with a named mechanism, (c) fundamentally impossible with a documented proof; then lift each (a)/(b) one at a time, test-first, with real-library evidence, until the registry holds only proven (c) entries.
- BOUNDS-02 stdlib reach is blocked upstream at scala/scala3#27176: do NOT propose a workaround facade.
- Test-first (RED fixture/acceptance test before implementation); one lift per plan; lifts touching the same files not in the same wave; max 3 parallel executors.
- From the 2026-11-10 note, still standing unless the 2026-11-12 decision supersedes them: D-3 non-last vararg encoding needs research first (research now exists, see below), D-5 = option 4 (hidden private child inside the companion, fallback = open type), D-6 generic value class is worth the L effort (last step of its group, "stays refused" with a measured reason allowed), D-7 remove the enum constant of a fully-supported category together with its tests, fixtures and docs (one change per category, at the close of its lane), D-8 gate = re-sweep of affected libraries only.
- Standing rules (STATE.md): no local full test runs (push and read GitHub CI, one push per day, heavy modules compile only offline locally); single Scala leg (3.9.0 = `kettleScalaLtsVersion` = `kettleScalaLatestVersion`, no `-PscalaTestVersion` leg); shared git index: explicit pathspec commits only; never run `gsd-tools` write subcommands; GSD agents pinned to Sonnet, at most 3 in parallel.

### Claude's Discretion
- Classification (a/b/c) of every entry and sub-shape, mechanism choice for (b), ordering, plan/wave split, effort estimates.

### Deferred Ideas (OUT OF SCOPE)
- None recorded for this phase. (Adjacent, flagged as open questions below: metadata-frontend "extension property" / "unresolved supertype classifier" diagnostics are NOT `UnsupportedConstruct` entries; the receiver-lambda -> context-function DSL is not a refusal.)
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| UNSUP-ZERO-01 | `UnsupportedConstruct` registry minimized to zero: every refusal censused, classified (a)/(b)/(c), every (a)/(b) lifted test-first with real-library evidence, only proven-(c) entries remain | Sections 1-2 (census + classification), 3 (waves), 4 (pitfalls), Validation Architecture |
</phase_requirements>

## Summary

The registry has exactly 18 entries (`kettle-model/.../intermediate/UnsupportedFeature.kt`), raised from 45 call sites in `kettle-mapper` (plus 3 doc-only mentions in `kettle-model`/`kettle-compiler-plugin`, which thread flags to the mapper because "the registry is populated exclusively by `mapper.refuse`"). `kettle-metadata-frontend` raises none of them: it has its own `MetadataDiagnostic` list (extension properties, unresolved supertype classifiers, annotation classes). Both front ends feed the same mapper, so one mapper change lifts a refusal on the compiler-plugin path and the consumer path, but each shape needs a fixture per front end (`new-plugin-derive` and `new-plugin-derive(derived-jar-mode)`).

Only two or three of the 18 look genuinely impossible, and none is proven yet. The 2026-11-10 triage note already concluded "none of the 18 is provably impossible for every case". The realistic end state is a small registry of proven-(c) sub-shapes (candidates: `UNNAMED_PACKAGE`, the `PermittedSubclasses` disagreement cause of `SEALED_HIERARCHY_NOT_EMITTABLE`, the bare-type-parameter value-class return, the call-site-inlining half of `REIFIED_TYPE_PARAMETER`). Every one of those needs a committed measurement as its "documented proof"; nothing may be classified (c) from reasoning alone. One entry is cheaper than the docs suggest: the enum-entry-with-body diagnostic is a located warning for something that is unobservable from outside Kotlin, so it is class (a) (stop reporting it after a kotlinc check).

Because each enum constant stays until every shape under it is lifted (pinned labels), the structure of the phase should be one measurement plan per lane followed by lift plans, with the enum constant, tests, fixture `expected.warnings`, `docs/UNSUPPORTED_CONSTRUCTS.md`, `docs/FEATURE_PARITY.md` row removed in the lane's final plan (D-7). The phase is large (about 30 lifts across 9 lanes); plan for 25-35 plans, mostly S/M, and treat it as multi-day because of the one-push-per-day CI constraint.

**Primary recommendation:** Open with a no-production-code census + spike plan (kotlinc `javap` and real scalac ground truth for every (b) shape, committed as evidence), then lift in the order suspend -> type alias / `Array<*>` / secondary ctor -> vararg -> naming -> nested/sealed -> value class -> bounds -> collisions -> reified (census-gated), always RED fixture first, never removing an enum constant before its lane's last shape is green.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Declaring a refusal (registry, label, render) | `kettle-model` (`UnsupportedFeature.kt`) | none | Only place where categories exist; no compiler dependency |
| Deciding to refuse / lift | `kettle-mapper` (FunctionMapping, ClassDefMapping, ModuleMapping, Scala3TypeMapping, NestedClassRouting, CompanionSynthesis, OverloadCollisionResolution) | front ends thread flags (`KSecondaryConstructor`, `isInner`, `isOuterGeneric`) | The mapper is the single choke point for both front ends |
| Extracting facts the mapper needs (vararg element, secondary ctors, star projection, inner flags) | `kettle-compiler-plugin` IR extractor and `kettle-metadata-frontend` | `kettle-model` decls (additive optional fields only) | Both must populate the same model field or parity tests break |
| Emitting new TASTY shapes (wildcard type arg, `@targetName`, nested object/enum, private child) | `kettle-tasty-emitter` pickler (`Scala3TreePickler`) | `kettle-mapper` Scala3 model | Pickler has hard `require`s (e.g. repeated param must be last) |
| Making emitted members callable at runtime (forwarders, `$default`, mangled names, suspend, varargs) | `kettle-tasty-emitter` runtime backing (`RuntimeBackingSpec`, `*RuntimeBacking`, `ClassFileEditor`) | classfile patching of the derived jar | Forwarder lookup is where suspend/value-class/vararg compounding fails |
| Proving a lift | `kettle-compiler-plugin` fixtures + `kettle-testkit` real-library consumer proofs | `kettle-mapper` unit tests | Real kotlinc + real scalac + JVM run, CI only |

## Standard Stack

No new libraries. Everything is in-repo; this phase changes mapper/emitter code and tests.

### Core (existing, versions from repo)
| Component | Version | Purpose | Why Standard |
|-----------|---------|---------|--------------|
| Kotlin compiler (plugin SPI) | pinned 2.4.0 per prior research [CITED: .planning/notes/2026-11-10-non-last-vararg-research.md]; `gradle/libs.versions.toml` is authoritative | IR extraction, fixtures | Existing |
| Scala 3 (scalac) | 3.9.0, single leg [VERIFIED: gradle.properties `kettleScalaLtsVersion`=`kettleScalaLatestVersion`=3.9.0] | Consumer compile of derived TASTY | Existing |
| Kotest assertions + JUnit 5 | repo-pinned | Tests (Phase 150 convention: Kotest matchers, no raw JUnit assertions) | `kettle-test-authoring`, 150-RULES.md |
| `pluginDeriveFixtures` folders | 418 existing | RED/GREEN fixtures: `setup.properties` (`mode=new-plugin-derive`, `expect=`), `.kt`, `.scala`, `expected.check`, `expected.warnings` | The post-Phase-140 test form; `ScalaOracle.compile` strings are legacy |
| `consumerFixtures/*/setup.properties` (`library=`, `mainJar=`) | existing | Real-library proof | `kettle-testkit` pattern (`Http4kConsumerProofTest` is the working reference) |

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| New fixture folder per shape | `ScalaOracle.compile` string tests | Rejected: Phase 139/140 migrated these; new tests must be fixture folders |
| Hand-written Scala facade for stdlib f-bounded members | any workaround | FORBIDDEN by user (scala/scala3#27176) |

**Installation:** none. **Version verification:** not applicable (no new packages).

## Package Legitimacy Audit

No external packages are installed by this phase. slopcheck not run (nothing to check). *Packages removed due to [SLOP]: none. Packages flagged [SUS]: none.*

## Census: Every Refusal

Legend: **Raised** = `file:line` in `src/main` (read this session; re-grep before citing in a plan, lines drift). **Pinned by** = tests/fixtures that assert the diagnostic or its absence (grep of `src/test`, `docs`). **Hits** = `mapperUnsupported` counts from `docs/FEATURE_PARITY.md` v2.12 sweeps and the 2026-11-10 note (entries = refused declarations). Effort S/M/L = relative plan size. All class/mechanism cells are `[ASSUMED]` unless a source is cited; they are proposals the first measurement plan must confirm.

### 1. Table (one row per enum entry; sub-shapes listed individually where they differ in class)

| # | Enum entry (`trackedAs`) | What is refused | Raised (kettle-mapper unless noted) | Pinned by | Real-library hits | Class | Mechanism / reasoning | Effort | Depends on |
|---|---|---|---|---|---|---|---|---|---|
| 1 | `APPLIED_GENERIC_TYPE` (v1 representability limit) | `kotlin.Array` with type-arg count != 1 (star-projected `Array<*>`) | `Scala3TypeMapping.kt:246` | only `UnsupportedFeatureTest` (kettle-model) builds it by hand; no mapper test | kotest 1 | (b) | Map `Array<*>` to `Array[?]`: needs the star projection to survive for `kotlin.*` targets (`starProjectionSubstitute` returns null today [CITED: 2026-11-10 note]) in both front ends, a model wildcard, and a pickler `TypeBounds`-as-type-argument shape (new TASTY, must be measured). JVM descriptor `[Ljava/lang/Object;` | M | none (touches `Scala3TypeMapping`, `KTypeRef` model, pickler) |
| 2a | `NESTED_CLASS` (v1 representability limit): nested `object` (not a sealed child) | `class Outer { object Registry }` | `NestedClassRouting.kt:221` | `NestedObjectSealedChildTest` ("a nested object inside a NON-sealed class is still refused NESTED_CLASS"), `NestedClassMappingTest`, `UnsupportedFeatureRegistryTest`, `NestedTypeReferenceRefusalAcceptanceTest`, `UnsupportedFeatureSkipAcceptanceTest`, `NestedSealedExhaustivenessAcceptanceTest`, testkit `DataObjectFixtureTest`, `Http4kConsumerProofTest` | ktor 2, exposed-core (Table/Op, many, uncounted) | (b) | Extend companion hosting (already used for nested class/interface/sealed-child object) to plain objects; reference TASTY = what scalac emits for `object Outer { object Registry }` | M | none; same file as 2b/2c/3/4 |
| 2b | `NESTED_CLASS`: nested `enum class` | `class Outer { enum class Mode { A, B } }` | `NestedClassRouting.kt:221` | same as 2a ("a nested enum class is still refused NESTED_CLASS") | exposed-core, ktor | (b) | Host the Scala 3 enum in the companion + enum runtime backing inside a companion (`EnumRuntimeBacking.kt`); parameterised enum has no runtime-accessor backing at all today (FEATURE_PARITY Deferred) | L | 2a (same routing code) |
| 3 | `NESTED_TYPE_REFERENCE` (v1 representability limit) | (i) cascade: reference to a refused nested type (ii) dotted path segment that is not a plain identifier | `KotlinToScala3Mapper.kt:165` (cascade), `Scala3TypeMapping.kt:253` (non-identifier) | `UnsupportedFeatureRegistryTest`, `TypeAliasMappingTest`, `ContextParameterMappingTest`, `NestedTypeReferenceRefusalAcceptanceTest` | ktor 1 | (i) (a) falls out of 2a+2b (cascade list `refusedNestedTypeNames` becomes empty); (ii) (b) | (ii) needs the NON_IDENTIFIER_NAME encoding mechanism applied to type path segments | S after 2, 10 | 2a, 2b, 10 |
| 4a | `INNER_CLASS` (INNER-01): inner `data class` | `inner data class Row(val v: Int)` | `NestedClassRouting.kt:181` (reason from `innerRefusalReason`) | `InnerClassMappingTest`, `InnerClassDeclTest`, `InnerClassShapeAcceptanceTest`, `NestedClassShapeAcceptanceTest` | 0 measured | (b) or (c) | Outer folded into ctor breaks `copy`/`componentN`/`Mirror`. Mechanism: hide the leading outer param from `copy`/`componentN` synthesis (measure real scalac behavior). Could end (c) if the data-class Mirror cannot omit a ctor param; needs proof | M-L | measurement first |
| 4b | `INNER_CLASS`: inner class inside `object`/companion | `object Registry { inner class Entry }` | same | same | 0 | (c)-or-(a) | [ASSUMED] kotlinc may reject `inner` inside an `object`/`interface` outright ("Modifier 'inner' is not applicable inside 'object'"), in which case the arm is dead code, not a refusal. Verify with real kotlinc first (cheap). If accepted by kotlinc, measure as 4a | S | kotlinc probe |
| 4c | `INNER_CLASS`: multi-level chain (`A.B.C`) | two inner levels, reported on the middle class | same | same | 0 | (b) | Generalize "promote outer params onto inner" recursively (single-level and generic-outer already ship) | M | 4a/4b measurement |
| 5 | `SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING` (SUSPEND-02) | `suspend fun` with a defaulted param | `FunctionMapping.kt:376` (`refuseCompoundingShapes`) | `SuspendMappingTest`; fixtures `suspendabi-sc4-scenario-1-*` (`expected.warnings`: `greetDefault`, `SUSPEND-02`, `suspend function with a default-valued parameter`) | ktor 24, arrow-fx most of 44 (all 8 `parZip`), sqldelight 2, kotest 6 (via VC variant). HIGHEST demand | (b) | Suspend-aware default forwarder: reduced-arity Scala overloads whose backing calls `name$default(args..., mask, marker, Continuation)`; both halves ship separately today [CITED: UNSUPPORTED_CONSTRUCTS.md] | M | none |
| 6 | `SUSPEND_VALUE_CLASS_COMPOUNDING` (SUSPEND-02) | suspend fn whose signature has a `@JvmInline value class` | `FunctionMapping.kt:395` | `SuspendMappingTest`, `SuspendExtensionRuntimeRoundTripTest`; fixtures `suspendabi-sc4-scenario-3-*`, `suspendext-value-class-receiver-*-a/b`, `suspendmember-value-class-*` (`expected.warnings` contain `SUSPEND-02`) | kotest 6, arrow-fx NonEmptyList users | (a)/(b) | Reuse the ordinary forwarder's mangled-name resolution (`Forwarder.hostNameResolution` / `KOTLIN_VALUE_CLASS_MANGLED`) in `SuspendRuntimeBacking.verify`; the doc rates it "Yes" | S-M | 5 (same suspend backing code; do after) |
| 7a | `REIFIED_TYPE_PARAMETER` (FUTURE-01): "call it like Kotlin" | Scala call site triggering kotlinc inlining | `FunctionMapping.kt:129` | `ReifiedTypeParameterAcceptanceTest`, `KettleTastyPipelineTest`, fixture `gensig-a-reified-declaration-is-refused-with-a` (`expected.warnings`: `nameOf`), testkit proofs for Koin/Jackson/Kotest/MockK | ktor 25, kotest ~52, jackson 19, koin 7, mockk headline (`mockk<T>()`), sqldelight 1, arrow ~9 | (c) | A pre-compiled jar cannot provide call-site inlining; a Scala caller cannot trigger kotlinc's inliner. Needs a committed proof (measured `InvocationTargetException` of the fallback + "Scala `inline` cannot carry Kotlin body" argument) | proof S | none |
| 7b | `REIFIED_TYPE_PARAMETER`: derive a callable variant | a Scala-callable form taking `Class[T]`/`KClass` | same | same | same | (b), census-gated | Mechanism candidates: (route a) rewrite each reified function's bytecode at derivation time into a `Class`-taking variant by replacing `reifiedOperationMarker` sequences (INSTANCEOF/CHECKCAST/LDC class/array/delegation), i.e. what kotlinc's own reified inliner does; (route b) curated hand-written replacements in `kettle-consumer-support`. The user's "inline-site analysis" wording maps to route (a). Census first: classify marker kinds across Kotest/Ktor/Arrow jars; go only if >= ~90% use simple markers [CITED: 2026-11-10 note G11]. See open question 1 (D-4 earlier said DEFER, 2026-11-12 goal lists it as (b)) | L-XL | census; do LAST |
| 8a | `VALUE_CLASS` (FUTURE-05): generic value class | `value class Box<T>(val v: T)` (except `kotlin.Result`) | `ClassDefMapping.kt:160` (class), `Scala3TypeMapping.kt:239` (reference) | `ValueClassMappingTest` ("a value class declaring its own type parameter is refused at the class level"), `Scala3TypeMappingTest`, `TypeAliasMappingTest`, `ValueClassRuntimeBackingSpecTest` | sqldelight `QueryResult.Value<T>` (call-site blocker), arrow `NonEmptyList` | (b) | User D-6: worth L. Likely needs a new emitter form (Scala class with boxed field + `apply`; erasure of `Box<T>` is `Object`, so `opaque type` is probably not usable) [ASSUMED]; a measured "stays refused" is an allowed outcome and would then be (c) with proof | L | measurement; last of VC lane |
| 8b | `VALUE_CLASS`: value-class fn + defaulted param | `fun scaled(m: Meters, by: Double = 2.0): Meters` | `FunctionMapping.kt:362` | `ValueClassMappingTest` ("a value-class function with a default parameter is a documented refused gap") | okio `Unsigned.write*` (7), kotest | (b) | Reduced-arity overload needs kotlinc's mangled `$default` name; derive deterministically from `InlineClassAbi.mangleSignature` (read kotlinc source, measure on pinned 2.4.0) | M | share mangled-name resolution with 6 |
| 8c | `VALUE_CLASS`: bare type-parameter return | `fun <T> f(m: Meters): T` | `FunctionMapping.kt:409` | `ValueClassMappingTest` ("...bare type-parameter return stays refused") | 0 | (c) candidate | Whether the result is boxed depends on the call site's type argument (user: "always box" or stays refused, needs user decision). A spike measuring kotlinc's boxing for `T=String`/`T=Int` decides; may be (b) "always-box bridge" | S spike + M | measurement |
| 8d | `VALUE_CLASS`: value-class `vararg` | `vararg ids: UserId` | `FunctionMapping.kt:278` | `ValueClassMappingTest` | 0 | (b) | Depends on vararg decision D-3 (element array is `UserId[]`? vs erased underlying) | M | vararg lane (9) |
| 8e | `VALUE_CLASS`: non-public primary ctor | `value class V internal constructor(...)` | `CompanionSynthesis.kt:286` | `ValueClassMappingTest` ("an internal-constructor value class gets no companion apply") | 0 | (a)/(c) | The class already derives; only construction is refused, deliberately (visibility). Lifting it would expose a constructor the author hid. Likely (c)-by-design: record as "not a representability limit": an author's `internal`/`private` constructor is an access decision, not a gap. Needs user confirmation | S (doc/decision) | user decision |
| 9 | `VALUE_CLASS_MEMBER_BRIDGE` (VALCLASS-07) | value-class member with no instance-dispatchable form: extension receiver, context param, suspend, default, vararg, direct `Result` | `FunctionMapping.kt:146`, `:455` (reason from `valueClassMemberBridgeGap`) | `ValueClassMemberBridgeAcceptanceTest` (compiler-plugin), `ValueClassMemberBridgeRuntimeBackingTest` (emitter), "shape-1"/"shape-2 residual" tests in `ValueClassMappingTest` | 0 in real libs (synthetic fixtures only) | (b) | Extend the instance bridge patched onto the class per shape; six shapes, each its own measurement. Overlaps with 5/6/8b (suspend, default) | L total (6 x S/M) | 5, 6, 8b, vararg |
| 10 | `NON_IDENTIFIER_NAME` (v1 representability limit) | function / context-param name not `[A-Za-z_][A-Za-z0-9_]*` (backticked, Unicode) | `FunctionMapping.kt:161`, `:202` | `ContextParameterMappingTest` | 0 measured | (b) | Emit a Scala-legal name + `@targetName("<real JVM name>")`; spike must confirm scalac accepts non-identifier strings in `@targetName` and TASTY carries it [ASSUMED]. Also unlocks 3(ii) and hyphen-mangled names | S-M | spike |
| 11 | `TYPE_ALIAS` (v1 representability limit) | generic alias not expanding to a platform class; alias to unrepresentable type | `ModuleMapping.kt:504` | `TypeAliasMappingTest` + `PlatformTypeAliasMappingTest` (two pin the "type lambda" wording), `TypeAliasExtractionTest`, `UnsupportedFeatureMatchersTest` | ktor 3, arrow-fx 2 (`RaiseHandler`), kotest 1 | (a) | The emitter already writes `LAMBDAtpt` and real scalac accepts it (`GenericTypeAliasShapeAcceptanceTest`); only the mapper gate (`!expandsToPlatformClass`) remains. BEWARE: 2026-11-10 note says `GenericTypeAliasGroundTruthTest` was red at base (fixture collapse); re-run it first | S | none |
| 12 | `UNNAMED_PACKAGE` (v1 representability limit) | `.kt` with no `package` | `ModuleMapping.kt:422` | `UnsupportedFeatureRegistryTest` ("a declaration in the default package is refused as UNNAMED_PACKAGE") | 0 | (c) candidate | Name table writer rejects an empty name; a named-package Scala consumer cannot reference empty-package definitions (Scala/Java rule, inferred, NOT measured). Proof must be a committed scalac measurement that (1) the emitter cannot pickle the empty package or (2) the result is unreachable. A consumer in the empty package could technically use it, so the proof must cover that case honestly | S proof | none |
| 13 | `SEALED_HIERARCHY_NOT_EMITTABLE` (SEALED-01) | sealed type with an unemittable child -> emitted open | `ClassDefMapping.kt:330` (reason from `SealedHierarchySynthesis.unrepresentableReason`) | `SealedRefusalTest`, `PermittedSubclassesDisagreementTest` (kettle-consumer), `PermittedSubclassesPrecedenceTest`, `NestedObjectSealedChildTest`, testkit `DataObjectFixtureTest`/`Http4kConsumerProofTest`/`SqldelightRuntime...ProofTest`; fixture `sealed-a-hierarchy-with-a-nested-subclass-is-emitted` | kotlinx-io 3, okio 2, sqldelight 1, exposed-core `ForUpdateOption` | mixed | (i) nested object/enum child: closes with 2a/2b (a). (ii) no subclass in module / child not mappable: follows the child's own refusal (a, falls out). (iii) non-public child: (b) per D-5 option 4: keep `sealed`, emit the hidden child as a PRIVATE nested class in the companion; measured with scalac 3.9.0 that a client sees the private child (E029 warning for non-exhaustive match) [CITED: 2026-11-10 note D-5 addendum]; fallback open type if the emitter cannot pickle PRIVATE + children list. (iv) `@Metadata` vs `PermittedSubclasses` disagreement: (c) by design (inconsistent input; picking a side is unsound) | (iii) M-L | 2a, 2b for (i) |
| 14 | `MEMBER_NAME_COLLISION` (v1 representability limit) | five unrelated causes | `ModuleMapping.kt:105,133,182,343,366,390`, `FunctionMapping.kt:231,435`, `CompanionSynthesis.kt:380`, `OverloadCollisionResolution.kt:17,38` | `CrossFileToplevelMergeTest`, `CompanionFactoryRelocationTest`, `OperatorAliasMappingTest`, `DataClassMappingTest`, `ValueClassMappingTest`, `UnsupportedFeatureMatchersTest` | kotest 9 (cross-file same erased signature) | (a)/(b) per cause | (14a) receiver/context-param name equals a param name: rename the synthesized Scala param (a, S). (14b) cross-file same-erasure top-level: per-file object or `@targetName` (b, M; see `kettle-toplevel-name-collisions`). (14c) companion `apply` re-homing for extension/suspend/context-param/duplicate (b, M). (14d) operator alias collision (`get(Int)`+`invoke(Int)` -> `apply`): keep one as `apply`, other via `@targetName` (b, S-M). (14e) synthesized companion member colliding with a declared one (b, S) | M total | 14a first; avoid `ModuleMapping.kt` clash with 11 in the same wave |
| 15 | `DEFAULT_ARGUMENT` (FIDELITY-01): secondary constructor with a default | `constructor(a: Int, b: Int = 0) : this(a)` | `ClassDefMapping.kt:297` (`diagnoseSecondaryConstructors`); model `KSecondaryConstructor` (`KotlinDecls.kt:411`), extractor `IrModuleExtractor.kt:370` | `ConstructorDefaultMappingTest`; fixture `ctordefault-secondary-ctor-refused` (`expected.warnings`: `Labeled`, `Labeled.kt`, `[default argument; tracked as FIDELITY-01]`) | 0 measured | (b) | Model secondary constructors (new field on `KClassDecl`, additive optional, both front ends) and emit companion `apply` overloads or auxiliary ctors. Secondary ctors WITHOUT defaults are ignored silently today, so modelling them is also a behaviour change for existing fixtures | M | `KotlinDecls.kt` is the hot file: one lift per wave |
| 16 | `DEFAULT_ARGUMENT`: overload JVM-erasure collision | `fun clash(a: Int, b: Int = 1, c: Int, d: Int = 2)` | `OverloadCollisionResolution.kt:75` | `DefaultArgumentMappingTest`, `DefaultArgumentCollisionAcceptanceTest` (`warning shouldContain "[default argument; tracked as FIDELITY-01]"`), `KotlinxHtmlRealLibraryConsumerProofTest` (asserts `html` declarations carry `tracked as FIDELITY-01`), testkit `MockkRealLibraryConsumerProofTest` | ktor 7, okio 12, kotest 5, mockk (`verify`/`internalVerify`) | (b) | JVM limit applies only to the synthesized-overload strategy. Alternative: real Scala default parameters whose default getters invoke kotlinc's `name$default` (needs new TASTY DEFAULTparam + getter backing). Kotlinx-html `html` residual shares this category | L | late; changes the shipped default surface |
| 17 | `CLASS_LEVEL_APPLIED_FBOUND` (BOUNDS-02 residual) | several bounds with an applied one, or a bound naming another type param | `FunctionMapping.kt:711` (`mapTypeParam`, class owner) | `ClassLevelFBoundNarrowingTest`, `EnclosingClassTypeParamBoundRefusalTest`, `ClassLevelFBoundShapeAcceptanceTest`, testkit `Http4kConsumerProofTest`; `FBoundAcceptanceTest` (compiler-plugin) | http4k 2 (`RoutingHandler.Self`, `TemplatedRoute.F`), ktor 1 | (b) | `where T : X, T : Y` -> `T <: X & Y` (per user's 2026-11-10 note, intersection bounds already exist); remaining: sibling-bound TASTY shape (new, measure `class Paired[A, B <: Comparable[A]]`) and erasure reconciliation for multi-bound | M-L | measurement |
| 18 | `FBOUNDED_METHOD_TYPE_PARAMETER` (BOUNDS-02 residual) | multi-bound method type param one of whose bounds names itself | `FunctionMapping.kt:739` | `FBoundedMethodTypeParamNarrowingTest`, `JvmErasureBoundsTest`, `EnclosingClassTypeParamBoundRefusalTest` | arrow baseline method-level ~9 (2026-08 vintage, order of magnitude) | (b) | kotlinc erases to FIRST bound, scalac `erasedGlb` lexicographic: Kettle's own generated forwarder may carry the Scala-erased descriptor and cast to the Kotlin host descriptor (bridge), never touching dotc erasure. NOT related to scala/scala3#27176 (that is only stdlib `sorted`/`maxOf` via `@JvmMultifileClass` parts): do not cite or work around it | L | measurement |
| 19a | `OTHER` (v1): vararg not last | `fun f(vararg xs: String, flag: Boolean)` | `FunctionMapping.kt:266` | `VarargMappingTest` ("a non-last vararg is refused"), `UnsupportedFeatureSkipAcceptanceTest`, `ExtensionOperatorAliasMapperTest` | ktor 6, mockk `mockkClass`, sqldelight 4 (`addListener`/`removeListener` call-site blockers), kotest 1, clikt | (b) | Research recommendation A: keep the vararg as `Array[T]` on its ORIGINAL position (JVM descriptor identical to host; no forwarder; also fixes interface implementors) [CITED: .planning/notes/2026-11-10-non-last-vararg-research.md sections 2A, 5.3]. Changes the call shape (`Array(..)`); D-3 decision gate | M | D-3 confirmation; pickler stays unchanged for A |
| 19b | `OTHER`: primitive-element vararg | `fun of(vararg data: Byte)` | `FunctionMapping.kt:298` | `VarargMappingTest` ("a primitive-element vararg is refused") | kotest 48, okio `ByteString.of` (call-site blocker) | (b) | P1: keep `T*`, add `NEWARRAY` + `copyToArray` primitive forwarder (`ModuleFacadeRuntimeBacking.loadArgsBridgingTrailingSeq`, `VarargOverloadDisambiguation.descriptorsOf` assumes `params.last()`); the companion-relocation path (Okio `ByteString.Companion`, http4k `PriorityList`) has no Seq forwarder: separate work | M | 19a decision; relocation gap |
| 19c | `OTHER`: empty `enum class` | `enum class Empty` | `CompanionSynthesis.kt:80` | `UnsupportedFeatureSkipAcceptanceTest`/`IrModuleExtractorTest` (grep `OTHER` hits, verify) | 0 | (b) | Scala 3 enum needs >= 1 case [ASSUMED]; emit a sealed abstract class + companion, or an object | S | none |
| 19d | `OTHER`: enum entry with a body | `A { override fun f() = ... }` | `CompanionSynthesis.kt:122` (`mapper.refuse`, a located warning, enum still ships) | `UnsupportedFeatureSkipAcceptanceTest`, `OperatorAliasRuntimeBackingSpecTest` (verify) | 0 | (a) | The derived TASTY sits over the REAL jar, so overrides run correctly at runtime via JVM dispatch; members declared only inside an entry body are not accessible from outside Kotlin (the entry's static type is the enum). The diagnostic reports a loss nobody can observe. Verify with a real kotlinc fixture, then drop the warning | S | kotlinc probe |

**Counts:** 18 entries; 45 mapper raise sites; sub-shapes above: (a) 5 (3(i), 6, 11, 19d, 14a) , (b) about 20, (c)-candidate 6 (7a, 12, 13-iv, 8c, 8e, 4b/4a if measured impossible). These totals are proposals.

### 2. Related refusals that are NOT registry entries (decide scope, do not silently include)
- `kettle-metadata-frontend` `MetadataDiagnostic` (subject/reason/location): extension properties with a receiver (ktor 31, clikt 7, okio 9, arrow-fx 1: the largest single real-library blocker), unresolved supertype classifiers (3 libs), annotation classes out of scope. 2026-11-10 decision D-1 said "TAK, separate group". They do not carry a `tracked as` label and are not in `UnsupportedConstruct`, so the phase goal "registry to zero" does not literally cover them; FEATURE_PARITY.md "Known gaps" does. See Open Question 2.
- Silent non-refusals: class-member extension function gets no default-arg overloads; signatures over `MAX_DEFAULT_SUBSET_CANDIDATES` fall back (cap 64). Not diagnostics; do not count as registry work.
- Receiver-lambda `T.() -> R` as Scala 3 context function + `using` forwarders (candidate mechanism for the kotlinx-html "two-curried-list" residual; memory file `project_kettle_context_function_dsl_candidate.md`): FEATURE_PARITY classifies "Function-literal-with-receiver DSL ergonomics" as NOT a refusal. It maps to no enum entry (the `html` overload ambiguity is category 16). Open Question 3.

## Architecture Patterns

### System Architecture Diagram

```
Kotlin source / jar
   |                          \
   v                           v
compiler-plugin IR extractor   metadata-frontend (kotlin-metadata + ASM)
   \                           /      (own MetadataDiagnostic list)
    v                         v
          kettle-model  (KClassDecl, KFunctionDecl, KTypeRef ... additive fields only)
                  |
                  v
 KotlinToScala3Mapper  --refuse/refuseAndAbort-->  UnsupportedFeature(construct, kind, name, reason, location)
   (FunctionMapping, ClassDefMapping, ModuleMapping,           |  render(): "... [at F.kt:N] [label; tracked as X]"
    Scala3TypeMapping, NestedClassRouting, CompanionSynthesis, |
    OverloadCollisionResolution)                               v
                  |                         compiler WARNING (author path) / mapperUnsupported (consumer path)
                  v
        Scala3 model --> Scala3TreePickler (TASTY) --> RuntimeBackingSpec / *RuntimeBacking (ClassFileEditor patches forwarders into derived jar)
                  |
                  v
   real scalac consumer compile (-Werror) --> real JVM run --> compared to Kotlin-direct result (expected.check)
```
A lift = remove/narrow a `refuse` site in the mapper + (when the shape is new) pickler and/or runtime-backing change + fixtures at both front ends.

### Recommended lift structure per plan (one lift per plan)
1. RED: add fixture folder(s) (plugin + derived-jar mode) in `kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/<name>/` with `expect=success` and an `expected.check` taken from running the Kotlin directly. They must fail today with the refusal. Record the failing evidence (git stash / checkout parent per `kettle-test-authoring`).
2. GREEN: smallest mapper/pickler/backing change.
3. Update every test that pinned the old refusal (flip "stays refused" to positive round trip, do not keep as guard).
4. Real-library re-run of the AFFECTED library only (D-8) in `kettle-testkit` with cleared consumer cache; assert the library's `mapperUnsupported` count dropped by exactly the expected number and no other category moved.
5. Docs: the `UNSUPPORTED_CONSTRUCTS.md` section + row, the `FEATURE_PARITY.md` row/count, `docs/SUPPORT.md`, and class KDoc.

### Anti-Patterns to Avoid
- Removing an enum constant while any shape under it still refuses (pinned labels; `ArrowModuleCompileSmokeTest` requires every warning label to be in `UnsupportedConstruct.entries`).
- A "stays refused" test left as a guard after the lift (flip it to a positive round trip).
- Classifying (c) from reasoning. Every (c) needs a committed measurement (kotlinc `javap`, scalac output or JVM run).
- Treating "diagnostic disappeared" as proof: re-run the real consumer call (`kettle-measurement-first-planning`, Phase 86 `Nothing` example).
- Running two plans in one wave that edit the same file (FunctionMapping.kt is touched by about 11 lifts).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Kotlin value-class name mangling | A new hashing routine | Existing "classfile-prefix plus erased-descriptor scan" resolution used by the ordinary forwarder (`Forwarder.hostNameResolution`, `KOTLIN_VALUE_CLASS_MANGLED`) and read kotlinc `InlineClassAbi.mangleSignature` for the `$default` case | Phase 85 found two hand-synced erasure copies; sibling-mechanism check first |
| JVM descriptors for forwarders | String concatenation | `JvmErasure` / `JvmDescriptors` (skill `kettle-jvm-descriptor-construction`); keep `RuntimeBackingSpec.Companion.buildDefaultForwarder` in step with `DefaultForwarderRuntimeBacking.emitBody` | Non-trailing default slot order bug already happened |
| Classfile edits (PermittedSubclasses, widened ctor, forwarders) | Raw byte patching | `ClassFileEditor`, existing runtime-backing kinds | Hierarchy load errors (`kettle-emitted-hierarchy-load-errors`) |
| Scala generic alias TASTY | New writer | Existing `LAMBDAtpt` writer (`GenericTypeAliasShapeAcceptanceTest`) | Only the mapper gate is missing |
| Repeated-param splice syntax | Version-specific test code | Fixtures compiled by the single 3.9.0 leg; `xs*` form (`: _*` is an error under `-Werror` on 3.9.0) [CITED: vararg research 1.3] | Only known per-version difference |
| Mutually exclusive model fields | parallel nullable flags + `require` | one sealed type (`kettle-derivation-model-rules`) | e.g. new secondary-constructor / vararg-position / wildcard state |

**Key insight:** every lift here is "stop saying no where a measured shape already works". The risk is a wrong guess becoming a runtime trap (`NoSuchMethodError` at the consumer), which is exactly what the refusals prevent. Hence measure, RED, then lift.

## Runtime State Inventory

Not a rename/migration phase. The only runtime-state caveat: the consumer cache `~/.kettle/consumer-cache` keys on `kettleVersion` (`0.1.0-SNAPSHOT`), so pre-lift derived jars keep matching: clear it before any RED -> GREEN decision [CITED: skill `kettle-test-authoring`]. Stored data / live services / OS state / secrets: none. Build artifacts: derived jars in the consumer cache only.

## Common Pitfalls

### Pitfall 1: Pinned diagnostic text and labels
**What goes wrong:** Changing or removing a `reason`/label breaks tests that assert it verbatim.
**Pinned strings (non-exhaustive, from grep):** `"[default argument; tracked as FIDELITY-01]"` (`ConstructorDefaultMappingTest:208,241`, `DefaultArgumentMappingTest:394`, `DefaultArgumentCollisionAcceptanceTest:52`, fixture `ctordefault-secondary-ctor-refused/expected.warnings`); `"[inner class; tracked as INNER-01]"` (`InnerClassDeclTest:46`); `"tracked as FIDELITY-01"` on `html` (`KotlinxHtmlRealLibraryConsumerProofTest:243`); `SUSPEND-02` + `suspend function with a default-valued parameter` (fixtures `suspendabi-sc4-*`, `suspendext-*`, `suspendmember-*`); two mapper tests pin the "type lambda" wording of the TYPE_ALIAS reason; `ArrowModuleCompileSmokeTest:55-60,150` requires every warning to contain `[at ` and a registered `[label; tracked as`; `UnsupportedFeatureTest:41` requires non-blank label/trackedAs.
**How to avoid:** grep `src/test`, `src/test/resources` (`expected.warnings`, `ARROW-COVERAGE-BASELINE.md` per-construct rows), `docs/` for the construct name, the label and the reason text BEFORE flipping any refusal (`kettle-value-class-derivation`, `kettle-derivation-model-rules` "Retiring an UnsupportedConstruct entry"). Do not rename `trackedAs` labels (`SUSPEND-02`, `FUTURE-05`, ...) opportunistically.
**Warning signs:** a plan lists one test file but `grep -rn` finds more.

### Pitfall 2: Enum retirement is a coordinated edit with a go-ahead gate
D-7 says remove fully-lifted constants. The skill requires: grep `UnsupportedConstruct.<NAME>\b` in `src/main` of every module, bare `<NAME>` for `when`/imports, `src/test`, `src/test/resources`, `docs/`; repoint tests that use the entry as a sample value (`UnsupportedFeatureTest` samples; `UnsupportedFeatureMatchersTest` uses NESTED_CLASS/TYPE_ALIAS/MEMBER_NAME_COLLISION as sample values); remove ARROW baseline count-0 rows; iterate with `UnsupportedConstruct.entries`; "report the grep table and get explicit go-ahead before editing" (a checkpoint task per lane). Zero main raise sites is necessary, not sufficient (KDoc "retained but unused" convention).

### Pitfall 3: Lane ends with residual sub-shapes
`VALUE_CLASS`, `OTHER`, `NESTED_CLASS`, `INNER_CLASS`, `DEFAULT_ARGUMENT`, `MEMBER_NAME_COLLISION`, `SEALED_*` each host several unrelated shapes (Census table). One lift removes one sub-shape only; the constant and its KDoc/doc section must be narrowed each time, and the constant stays until the last sub-shape is lifted or proven (c). The `(c)` sub-shapes then keep the constant (e.g. `VALUE_CLASS` for bare-T return) with its KDoc rewritten to state the proof.

### Pitfall 4: Unmeasured "no emitter change needed" predictions
Phase 84 found kotlinc makes a value-class ctor private with a synthetic public twin; erasing the type alone converts `NoSuchMethodError` into an access error. Every plan states what still fails after it lands. Value-class + suspend + default + vararg + `Result` compound shapes must each be measured (`kettle-value-class-derivation`).

### Pitfall 5: Both front ends must agree
Fixtures need a `new-plugin-derive` and a derived-jar variant; model fields are additive-optional, populated in extraction only; the producer-side IR path is "never changed" except where a field must be populated (`kettle-derivation-model-rules`). Run the producer/consumer parity suite in CI.

### Pitfall 6: Emitted-name and hierarchy rules
`@targetName` (NON_IDENTIFIER_NAME, collisions, vararg `$vararg$Element`) must be identical on every override (dotc 3.9 requires identical annotation on all overrides; only one mechanism may own a name: annotation on the abstract declaration OR the property-name bridge by owner kind). Sealed lifts must add the facade to `PermittedSubclasses` of every parent including `interfaceInternalNames` via `ClassFileEditor.addPermittedSubclass` (`kettle-emitted-hierarchy-load-errors`). Declared name vs JVM name: compare `decl.jvmMethodName ?: decl.name`. Inherited `final` accessors cause `IncompatibleClassChangeError`. Derived-facade shadowing: test through the unqualified package call (`pkg.fn(...)`), not `XKt.fn(...)`, otherwise the test never exercises the derivation.

### Pitfall 7: Derived stdlib self-consistency
`ConsumerJarOracle.kotlinStdlibJar` (not `Unit::class.java.protectionDomain.codeSource`) must locate the real stdlib in testkit; a RED/GREEN test that grabs the derived stdlib silently proves nothing. Also the known `ArrayDeque`/`AbstractMutableList` derived-stdlib inconsistency can mask results.

### Pitfall 8: Docs bookkeeping drift
`docs/UNSUPPORTED_CONSTRUCTS.md` (summary table "18 categories", per-category sections, "Reading the tables"), `docs/FEATURE_PARITY.md` (Out-of-scope table row for reified; Deferred rows for f-bounded, value class, default args, "Function-literal-with-receiver"; per-library `mapperUnsupported` counts at lines about 500-644), `docs/SUPPORT.md`, class KDoc and the enum KDoc all restate the same claims. Phase 81 left `SUPPORT.md` stale. Grep every docs page for the symptom, not just the one edited. Reconcile Deferred rows against PROJECT.md Validated. Interim plans must not tick UNSUP-ZERO-01 (multi-plan requirement; `project_kettle_requirements_bug`: executor marks it early). Only the closing plan ticks it, and only if the registry actually holds only proven (c) entries; otherwise PARTIAL with the split named. Note `.planning/REQUIREMENTS.md` already has an uncommitted foreign edit in the working tree (git status at session start): do not touch it in executor commits except the closing plan, and commit with explicit pathspec.

### Pitfall 9: CI cost and local limits
One push per day (Actions ~90% used), no local full suites, heavy modules (compiler-plugin, testkit, emitter) compile offline only; each lift's RED -> GREEN evidence must therefore come from a CI run; plan batches of lifts per push rather than per lift, and make plan-level verification `compileKotlin`/`compileTestKotlin` plus targeted `--tests` only where cheap. Sequence waves so a day's push carries a whole wave. Kotlin/Scala toolchains exist locally for spikes (`kotlinc`, `scalac`, `scala-cli`, `javap` JDK 21 present), but local `kotlinc` is NOT the pinned compiler (prior research used 2.0.21 vs pinned 2.4.0): descriptor facts must be re-confirmed on the pinned compiler in CI.

### Pitfall 10: Measurement-first traps relevant here
Enumeration-scope probe: "any combination" wording (defaults x vararg x suspend x value class) needs mixed-category fixtures. Negative control: every lift adds one sibling shape that must stay refused/unchanged. Candidate fixes applied to measure must be reverted and proven reverted (`git diff --stat` empty for `*/src/main/*` after a RED-only plan). A research "N libraries hit it" count is a prediction: re-derive from a fresh sweep.

## Code Examples

### Raise site pattern (all lifts edit these)
```kotlin
// Source: kettle-mapper/.../FunctionMapping.kt (read this session)
mapper.refuseAndAbort(UnsupportedConstruct.SUSPEND_VALUE_CLASS_COMPOUNDING, "function", fullName, "is a suspend function AND takes or returns a @JvmInline value class; ...")
// refuse(...) = located skip of one declaration; refuseAndAbort = same plus non-local exit from the mapping block
```

### Fixture folder skeleton (RED first)
```
# Source: kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/suspendabi-sc4-scenario-1-suspend-plus-default-argument-s/
setup.properties:  description=...  mode=new-plugin-derive  expect=compile-error|success|runtime-error|compile-success
                   kotlincArgs=@context-parameters  scalaOptions=  consumerClasspath=kettle-runtime,kettle-runtime-derived-stdlib
Suspend.kt, MissingGreetDefault.scala, expected.check (Kotlin-direct reference value), expected.warnings (substrings, one per line)
```
For the lift, flip `expect=success`, delete `expected.warnings` for that shape, and keep a negative-control sibling that still refuses.

### Planned wildcard shape (to be measured, not asserted)
```scala
// Source: 2026-11-10 note G10 / corrections; UNMEASURED TASTY for Array[?] as an argument
def size(a: Array[?]): Int   // descriptor must be ([Ljava/lang/Object;)I to match kotlinc
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Three never-reported enum entries (`HIGHER_KINDED_TYPE`, `CONTEXT_RECEIVER_OR_RAISE`, `ENCLOSING_CLASS_TYPE_PARAM_BOUND`) | Removed; 18 entries remain | before 2026-11-12 [VERIFIED: enum source] | Retiring-an-entry skill procedure was already exercised once |
| Many value-class shapes refused | Erasure + bridges ship broadly (Phase 62-62.2, 83-85) | v2.x | Remaining VC refusals are five named shapes + member bridges |
| Generic alias refused | Emitter writes `LAMBDAtpt`; only mapper gate remains | before this phase | TYPE_ALIAS is the cheapest lift |
| Single self-referential bound refused | Ships (`ClassLevelFBoundNarrowingTest`, `EnclosingClassTypeParamBound...`) | v2.x | Residual bounds are multi-bound / sibling-bound only |
| Scala LTS + nightly matrix | Single newest-LTS leg 3.9.0 | 2026-11 (Phase 145, STATE standing rule) | The 2026-11-10 note's "3.3 floor + 3.9 + next" success criterion is superseded |

**Deprecated/outdated claims to correct while here:** the TYPE_ALIAS reason text ("whose TASTY shape Kettle has not measured") is stale; `docs/UNSUPPORTED_CONSTRUCTS.md` "Could we?" cells marked "(inferred)" are predictions, not facts.

## Recommended Ordering and Plan/Wave Split

Principles: (1) one lift per plan; (2) plans in the same wave must not share a file (hot files: `FunctionMapping.kt`, `ModuleMapping.kt`, `ClassDefMapping.kt`, `CompanionSynthesis.kt`, `NestedClassRouting.kt`, `Scala3TypeMapping.kt`, `KotlinDecls.kt`, `Scala3TreePickler.kt`, `ModuleFacadeRuntimeBacking.kt`, `SuspendRuntimeBacking.kt`, `UnsupportedFeature.kt`, docs); (3) max 3 parallel; (4) docs/enum edits happen in the lane's LAST plan only, never in parallel with another lane's docs plan (all touch the same two docs files: put docs in a sequential closing plan or serialize by wave); (5) order = demand x feasibility / effort, per the 2026-11-10 ranking, adjusted for file locks.

| Wave | Plan | Lift | Files locked | Notes |
|------|------|------|--------------|-------|
| 0 | 151-01 | Census + frozen baseline: re-derive per-category `mapperUnsupported` for ktor-server-core, mockk, kotest-assertions-core, okio, sqldelight-runtime, arrow-fx-coroutines, kotlinx-io, clikt, http4k-core, exposed-core, kotlinx-html from CI; commit as `151-CENSUS.md`; no production code (`git diff --stat -- '*/src/main/*'` empty) | evidence files only | Gates every later "count dropped by N" check |
| 0 | 151-02 | Spike pack for (b)/(c)-candidate shapes: real kotlinc (pinned) `javap` + real scalac probes: suspend+default `$default(...Continuation)`, suspend + mangled name, `Array[?]`, `@targetName` with non-identifier strings, inner-in-object (does kotlinc accept?), enum-entry-body observability, bare-T value-class return boxing, empty-package pickling/consumer, reified marker census | evidence files only | 2 plans parallel with 01 (different evidence files); a third parallel plan could split the reified marker census |
| 1 | 151-03 | SUSPEND_DEFAULT lift (5) | `FunctionMapping.kt`, `SuspendRuntimeBacking`, `RuntimeBackingSpec` | RED fixtures: ktor/arrow style |
| 1 | 151-04 | TYPE_ALIAS lift (11) | `ModuleMapping.kt:504` region, alias tests | re-run `GenericTypeAliasGroundTruthTest` first |
| 1 | 151-05 | enum-entry-body diagnostic removal (19d) + `UnsupportedFeature` unaffected | `CompanionSynthesis.kt` | only if 02 confirms unobservable; empty enum (19c) can join (same file) |
| 2 | 151-06 | SUSPEND_VALUE_CLASS lift (6) | `FunctionMapping.kt`, `SuspendRuntimeBacking` | after 03 |
| 2 | 151-07 | Secondary-ctor defaults (15) | `KotlinDecls.kt`, `ClassDefMapping.kt`, `IrModuleExtractor.kt`, metadata frontend | only model-hot plan in its wave |
| 2 | 151-08 | `Array<*>` wildcard (1) | `Scala3TypeMapping.kt`, `KTypeRef` (check which file), pickler | verify `KTypeRef` is not in `KotlinDecls.kt` before parallelizing with 07 |
| 3 | 151-09 | Vararg not-last + interface vararg (19a, I1) | `FunctionMapping.kt`, pickler untouched (encoding A) | requires D-3 confirmation as a `checkpoint:decision` |
| 3 | 151-10 | NON_IDENTIFIER_NAME via `@targetName` (10) + NESTED_TYPE_REFERENCE (3 ii) | `FunctionMapping.kt` -> conflicts with 09! put in wave 4 | see wave 4 |
| 3 | 151-11 | Nested `object` hosting (2a) | `NestedClassRouting.kt`, `CompanionSynthesis.kt` | |
| 4 | 151-12 | Primitive vararg P1 (19b) | `ModuleFacadeRuntimeBacking`, `VarargOverloadDisambiguation`, `FunctionMapping.kt` | after 09 |
| 4 | 151-13 | NON_IDENTIFIER_NAME + 3(ii) (10) | `FunctionMapping.kt`, `Scala3TypeMapping.kt` | conflicts with 12 on `FunctionMapping.kt`: split to wave 5 or serialize |
| 4 | 151-14 | Nested enum hosting (2b) + cascade closure (3 i) | `NestedClassRouting.kt`, `EnumRuntimeBacking` | after 11 |
| 5 | 151-15..17 | MEMBER_NAME_COLLISION causes (14a-e) | `ModuleMapping.kt`, `FunctionMapping.kt`, `CompanionSynthesis.kt`, `OverloadCollisionResolution.kt` | collisions touch many hot files: serialize across waves or limit to 14a/14d in parallel |
| 5 | 151-18 | SEALED non-public child (13 iii) | `ClassDefMapping.kt`, emitter `PermittedSubclasses` | after 2a/2b; spike confirms PRIVATE + children list pickle |
| 6 | 151-19.. | VALUE_CLASS lane: 8b default (mangled `$default`), 8d vararg, then 9 member bridges per shape, then 8a generic value class last (D-6) | `FunctionMapping.kt`, `Scala3TypeMapping.kt`, `ClassDefMapping.kt`, emitter | one at a time (same files) |
| 7 | 151-2x | INNER_CLASS (4a, 4c; 4b if kotlinc accepts), CLASS_LEVEL_APPLIED_FBOUND (17), FBOUNDED_METHOD (18) | `NestedClassRouting.kt` / `FunctionMapping.kt` / pickler | bounds need new measured TASTY; mark each plan's expected "still fails after this lands" |
| 8 | 151-3x | DEFAULT_ARGUMENT erasure collision via Scala default getters (16) | pickler, mapper defaults, runtime backing | largest behaviour change; last of the mapper lifts |
| 9 | 151-3x | REIFIED (7b): marker-census verdict -> route (a) prototype on three real functions, then gated rollout; else curated `KClass` helpers; produce the (c) proof for 7a | `FunctionMapping.kt:129`, derivation pass (new classfile rewrite), `kettle-consumer-support` | only if Open Question 1 is answered "do it" |
| Final | 151-last | Registry end-state: for each lane remove/narrow enum constants (D-7), rewrite KDoc of retained constants to cite their (c) proof, rewrite `UNSUPPORTED_CONSTRUCTS.md` summary counts, FEATURE_PARITY, SUPPORT.md, ARROW baseline rows; verifier; tick UNSUP-ZERO-01 only if the end state holds | docs + `UnsupportedFeature.kt` | sequential; `gsd-verifier` after closing (the skill says missing VERIFICATION.md blocks the audit) |

(The table lists lanes in dependency order; the planner should finalize wave membership after Plan 151-01/02 evidence, and must re-check file locks with `grep` because several rows above place two `FunctionMapping.kt` edits in one wave on purpose to flag the conflict.)

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | `inner class` inside an `object`/`interface` may be rejected by kotlinc (arm 4b is dead code) | Census 4b | If accepted, 4b needs its own measured shape (M) instead of S |
| A2 | Enum-entry-body members are not observable from outside Kotlin, so the diagnostic reports no real loss | Census 19d | If any consumer path calls entry-only members (e.g. via `Class.getMethod` on the entry class), dropping the warning hides a loss |
| A3 | Scala 3 enum requires at least one case | Census 19c | If not, empty enum maps directly (even cheaper) |
| A4 | `@targetName` accepts JVM-legal non-identifier strings (space, hyphen) and TASTY carries them | Census 10 | If scalac rejects/encodes, NON_IDENTIFIER_NAME stays (c) or needs a different bridge |
| A5 | `Array[?]` is pickleable as `TypeBounds` argument and erases to `[Ljava/lang/Object;` | Census 1 | New pickler form could fail; fall back to `Array[Any]` approximation (wrong for `Array<String>` args) |
| A6 | Empty-package definitions cannot be referenced from a named package in Scala 3 | Census 12 | If wrong, UNNAMED_PACKAGE is (b); if a consumer in the empty package works, the "(c)" claim is only partial |
| A7 | A multi-bound method type param can be bridged by a Kettle-generated forwarder carrying the Scala-erased descriptor | Census 18 | Else (c) with proof (erasure ambiguity) |
| A8 | `KTypeRef` lives in a file other than `KotlinDecls.kt` (affects wave 2 parallelism) | Wave table | If same file, 07 and 08 cannot share a wave |
| A9 | Real-library hit counts (ktor 25 reified, kotest 48 primitive vararg...) are from the v2.12 sweeps and Arrow baseline is 2026-08 vintage | Census | Used only for ordering; re-derived in 151-01 |
| A10 | Line numbers in "Raised" column | Census | Drift: re-grep before citing in a plan (skill: verify citations) |
| A11 | The pinned Kotlin is 2.4.0 | Standard Stack | Local `kotlinc` is not the pinned one; every ABI fact needs re-confirmation in CI |

## Open Questions (RESOLVED)

1. **Reified scope (user decision needed).** 2026-11-10 D-4 said "leave reified in DEFER, no route chosen"; the 2026-11-12 goal text names "reified type parameters via inline-site analysis" as a (b) example. What we know: route (a) bytecode re-inlining is not provably impossible; the general "call it like Kotlin" is (c). What is unclear: whether the user now funds route (a) or only the census. Recommendation: plan the marker-census plan (wave 0) and a go/no-go checkpoint; if the census passes, a three-function prototype; otherwise record route (a) rejected with the census as the (c) proof for that route.
   RESOLVED: route (a) is funded behind the plan 05 census and the plan 09 go/no-go checkpoint; plan 36 builds only simple marker kinds, the rest is user-deferred.
2. **Out-of-registry refusals.** Are the metadata-frontend diagnostics (extension properties: ktor 31 / clikt 7 / okio 9 / arrow-fx 1; unresolved supertype classifiers) in scope? D-1 (2026-11-10) said yes as a separate group, but they are not registry entries. Recommendation: treat as Phase 151 lane "FRONTEND" only if the user confirms; otherwise a follow-up phase; do not let the phase's "registry is zero" criterion silently depend on them.
   RESOLVED: out of scope; recorded in 151-FOLLOWUPS.md by plan 39.
3. **Context-function DSL for `T.() -> R`.** Not a refusal (FEATURE_PARITY says so). It is the candidate mechanism for the kotlinx-html `html` overload residual (category 16, FIDELITY-01) and is unmeasured (needs nested-scoping correctness, interaction with Phase 106 trailing-block overloads, real compile against `kotlinx-html-jvm:0.12.0`). Recommendation: keep as an optional late (b) plan under DEFAULT_ARGUMENT lane; do not block registry closure on it.
   RESOLVED: optional late plan 38; registry closure does not depend on it.
4. **D-3 confirmation.** The 2026-11-10 vararg research recommends encoding A (`Array[T]` at the original position) for non-last and interface varargs, P1 for primitives. The user said "research first" and stays refused until result; research exists now but the user has not recorded acceptance of the call-shape change. Needs a `checkpoint:decision` in the vararg plan.
   RESOLVED: plan 14 checkpoint:decision records the vararg call-shape acceptance.
5. **Non-public value-class constructor (8e) and bare-T value-class return (8c).** Whether to treat these as accepted (c) by design needs user confirmation; both are decisions more than measurements.
   RESOLVED: spike-gated; (c) only after the committed SPIKE-B measurement and its CI confirmation.
6. **PermittedSubclasses disagreement (13-iv).** Treat as (c) "inconsistent input" with the existing tests as the proof, or lift by choosing one side? Recommendation: (c).
   RESOLVED: handled in plan 22 per its measurement; a (c) needs a committed proof.
7. **Scale/time.** About 30 lifts under one push/day is weeks of calendar time; should the phase be split into several phases (suspend+quick wins / vararg+naming / nested+sealed / value class / bounds+defaults / reified)? Recommendation: keep Phase 151 as one phase for requirement traceability but plan it as 6 lanes with a verifier per lane.
   RESOLVED: one phase with per-lane closing plans and verifiers.

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| JDK / `javap` | ABI measurement | yes | 21.0.11 | none needed |
| `kotlinc` (local) | spikes | yes | not the pinned compiler (2.0.21 in prior notes; pinned 2.4.0) | run descriptor-confirming fixture in CI on pinned compiler |
| `scalac` / `scala-cli` | Scala ground-truth probes | yes | 3.9.0 (prior notes) | CI fixtures |
| `gh` | reading CI results | yes | n/a | n/a |
| Gradle test runs | everything | local forbidden by standing rule | n/a | GitHub CI; one push/day |
| MCP `idea` server | n/a | failed to connect (ECONNREFUSED); not needed | n/a | n/a |

**Missing dependencies with no fallback:** none. **With fallback:** pinned-compiler confirmation (CI).

## Validation Architecture

`workflow.nyquist_validation` is `true` in `.planning/config.json`.

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 + Kotest matchers (Phase 150 convention); fixture-driven `pluginDeriveFixtures` (kctfork compile + real scalac + JVM run) |
| Config file | per-module `build.gradle.kts`; fixtures `kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/*/setup.properties`; real-library `kettle-testkit/src/test/resources/consumerFixtures/*/setup.properties` |
| Quick run command | `./gradlew :kettle-mapper:test --tests '*<Name>*' --rerun` (mapper unit; cheap) |
| Full suite command | CI only (`gh run` after the day's push); local full suites forbidden (50-60 min) |

### Phase Requirements -> Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| UNSUP-ZERO-01 | Each lifted shape derives with no refusal, scalac `-Werror` compiles a consumer, JVM result == Kotlin-direct result | fixture (plugin + derived-jar mode) | CI: `:kettle-compiler-plugin:test --tests '*PluginDeriveFixture*' --rerun` (name of runner to confirm) | per lift, Wave 0 of each plan |
| UNSUP-ZERO-01 | Mapper no longer emits the diagnostic for the lifted shape; sibling shape still refused (negative control) | unit | `./gradlew :kettle-mapper:test --tests '*SuspendMappingTest*' --rerun` etc. | exist (flip assertions) |
| UNSUP-ZERO-01 | Affected real library's `mapperUnsupported` drops by exactly N, other categories unchanged, call-site proof executes | consumer proof | CI: `:kettle-testkit:test --tests '*<Library>*ProofTest*' --rerun` with cleared `~/.kettle/consumer-cache` | exist per library |
| UNSUP-ZERO-01 | Every emitted warning still carries `[at ` and a registered `[label; tracked as` | smoke | `:kettle-compiler-plugin:test --tests '*ArrowModuleCompileSmokeTest*'` | exists |
| UNSUP-ZERO-01 | Retired enum constants leave no dangling references | compile + grep gate | `./gradlew compileKotlin compileTestKotlin` for model, mapper, emitter, plugin, consumer, testkit + `grep -rnw <NAME>` over src, resources, docs | per-lane closing plan |
| UNSUP-ZERO-01 | (c) entries have a committed proof | evidence review | measurement files present in the phase dir, each cited from the enum KDoc and docs row | Wave 0 |

### Sampling Rate
- **Per task commit:** `compileKotlin` + `compileTestKotlin` of touched modules; mapper unit class for the lifted shape.
- **Per wave merge:** the wave's fixtures and affected real-library proofs on CI (one push per wave/day).
- **Phase gate:** full CI green (single Scala leg), parity suite unchanged (`unexplained=0` form), per-library re-sweep of affected libraries vs `151-CENSUS.md` baseline, registry audit table, then `gsd-verifier` before `/gsd:verify-work`.

### Wave 0 Gaps
- [ ] `151-CENSUS.md` baseline counts from a fresh CI sweep (no production code)
- [ ] Spike evidence files for each (b) lane (kotlinc `javap` on pinned compiler, scalac outputs)
- [ ] RED fixtures per lift (created inside each lift plan, committed before its implementation)
- [ ] Confirm the exact name of the fixture runner test class in `kettle-compiler-plugin` (not read this session)
- [ ] Confirm which real-library consumer proofs already assert `d.skipped.isEmpty()` / marker constants that a lift must delete (skill: delete marker constants when a skip closes)

## Security Domain

Applicable `security_enforcement`: not set to false, but this phase is a code-generation/derivation tool with no authentication, session, access-control or network surface.

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no | n/a |
| V3 Session Management | no | n/a |
| V4 Access Control | no | n/a |
| V5 Input Validation | yes (derivation consumes untrusted third-party jars) | Existing located-refusal posture: unknown shapes are refused rather than mis-emitted; do not weaken. Bytecode rewriting for reified (route a) and forwarder generation must keep ASM verifier-clean output (load every class of re-derived jar, zero linkage failures) |
| V6 Cryptography | no | n/a (signed-jar hygiene exists: `SignedJarHygieneTest`) |

### Known Threat Patterns
| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Emitting a callable-looking member with no working body (silent forwarder skip -> `NoSuchMethodError`) | Tampering / DoS at consumer runtime | Keep refusals until RED+GREEN real-JVM proof; assert no "runtime backing skipped" message in fixture output |
| Zip/jar entry path handling in derived jars | Tampering | Existing `kettle-zipfile-wrapper` skill rules; no new archive code expected |
| Unsound `sealed` closure (missing `@Child`) | Integrity | D-5 option 4 only with a verified private-child emission; otherwise open type |

## Sources

### Primary (HIGH confidence, read this session)
- `/Users/bartlomiejkozak/IdeaProjects/kettle/kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` (18 entries, KDoc)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/{FunctionMapping,ClassDefMapping,ModuleMapping,Scala3TypeMapping,NestedClassRouting,CompanionSynthesis,OverloadCollisionResolution,KotlinToScala3Mapper}.kt` (raise sites; grep of `UnsupportedConstruct.<NAME>` over all `src/main`)
- `docs/UNSUPPORTED_CONSTRUCTS.md`, `docs/FEATURE_PARITY.md` (Unsupported/Deferred/Known-gaps sections and per-library sweep entries)
- `.planning/ROADMAP.md` Phase 151, `.planning/REQUIREMENTS.md`, `.planning/STATE.md`, `.planning/config.json`
- Project skills: `kettle-derivation-model-rules`, `kettle-emitted-hierarchy-load-errors`, `kettle-value-class-derivation`, `kettle-measurement-first-planning`, `kettle-test-authoring`, `kettle-gsd-phase-workflow`, `kettle-gradle-build-hygiene`, `kettle-toplevel-name-collisions`
- Test/fixture greps: `src/test` over all modules, `pluginDeriveFixtures/*/expected.warnings` (8 files), `ArrowModuleCompileSmokeTest`

### Secondary (MEDIUM)
- `.planning/notes/2026-11-10-support-all-unsupported-constructs.md` (prior group triage G1-G12, user decisions D-1..D-8, D-5 scalac measurement)
- `.planning/notes/2026-11-10-non-last-vararg-research.md` (javap facts on kotlinc 2.0.21, scalac 3.9.0 behavior, encodings A-D, shape matrix S1-S11)
- Memory: `project_kettle_context_function_dsl_candidate`, `project_kettle_v2_6_community_build_gap_candidates`, `project_kettle_v2_5_fidelity_gap_candidates`, `project_kettle_bounds02_upstream_issue` (scala/scala3#27176; fixed upstream in PR #27178, not yet in a release, per FEATURE_PARITY)

### Tertiary (LOW)
- All "Class/Mechanism" cells for (b) and (c)-candidate rows: proposals from code reading, unmeasured.

## Metadata

**Confidence breakdown:**
- Census (entries, raise sites, pinning tests, hit counts): HIGH, minus line-number drift.
- Classification: MEDIUM (a) rows, LOW-MEDIUM (b) mechanisms, LOW (c) candidates until measured.
- Pitfalls: HIGH (from project skills and repo history).
- Wave plan: MEDIUM; file locks need a re-grep, A8 unverified.

**Research date:** 2026-11-12
**Valid until:** about 2026-11-26 (the repo moves fast; line numbers and hit counts drift with every refactor phase)
