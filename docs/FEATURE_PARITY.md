# Feature Parity

Delivery-mechanism and milestone-level status: what is shipped and validated, what is explicitly deferred,
and what is in progress or not started. This complements `.planning/FEATURE-PARITY.md`, which tracks
per-Kotlin-construct fidelity (data classes, sealed hierarchies, generics, etc.) in much finer detail — this
document is the higher-level "which delivery mechanisms exist and are proven" view, plus the known gaps and
limitations found along the way. See [`ARCHITECTURE.md`](ARCHITECTURE.md) for mechanism detail and
[`USAGE.md`](USAGE.md) for how to use what's shipped.

Every status below cites either a requirement ID (traceable in `.planning/REQUIREMENTS.md` or an archived
`.planning/milestones/vX.Y-REQUIREMENTS.md`) or a concrete evidence file.

## Delivery mechanisms — status table

| Mechanism | Status | Requirement IDs | Evidence |
|---|---|---|---|
| Kotlin → TASTY, author-side compiler plugin | **Shipped, validated** (v1.0, deepened v1.1) | TYPE-01..05, DATA-01/02, SEALED-01..03, EXT-01/02, BODY-01/02, ARROW-01..03, CTXREC-01, MIRROR-01, VERSCFG-01..04, plus the full v1.1 fidelity set (FIDELITY-01..14, TYPEALIAS-01/02, DELEG-01, INNER-01, DEFARG-01..03, GENINFER-01/02, VALCLASS-01/02) | `.planning/milestones/v1.0-REQUIREMENTS.md`, `.planning/milestones/v1.1-REQUIREMENTS.md`; real Arrow validation (Phase 8), `examples/feature-showcase`, `examples/arrow-showcase` |
| Kotlin → TASTY, consumer-side (plain published jar) | **Shipped, validated** (v1.2) | CSPIKE-01, EXTRACT-01..06, CPARITY-01..06, DJAR-01..04, DELIVER-01..03, CVALID-01/02 | `.planning/milestones/v1.2-REQUIREMENTS.md`; real published `io.arrow-kt:arrow-core:2.2.3` (zero Kettle in Arrow's own build), both Scala 3 matrix legs, `-Ycheck:all` clean |
| Shared classifier/cache module (`kettle-consumer-support`) | **Shipped, validated** (v1.3 Phase 25) | SHARE-01, SHARE-02, SHARE-03 | `.planning/milestones/v1.3-phases/25-shared-consumer-support-extraction/25-GATE-EVIDENCE.md` — 19 real-jar-fixture unit tests, zero regression in `kettle-gradle-plugin`'s 30-test suite after the refactor |
| sbt/Mill scope-lock spikes | **Shipped, validated** (v1.3 Phase 26) | TSPIKE-01, TSPIKE-02 | `.planning/milestones/v1.3-phases/26-foundation-spikes-sbt-mill-scope-lock/26-SPIKE-VERDICT.md` — real sbt 1.10.7/2.0.4 + real Mill 0.12.5/1.0.6 measured |
| sbt consumer-side delivery (`kettle-sbt-plugin`) | **Shipped, validated** (v1.3 Phase 27) | SBT-01, SBT-02, SBT-03, SBT-04 | `.planning/milestones/v1.3-phases/27-sbt-delivery/27-GATE-EVIDENCE.md` — real sbt 1.10.7, both Compile/Runtime scopes, 3-run cache no-op proof, hostile-neighbor + genuine-fork proof, real published `io.arrow-kt:arrow-core-jvm:2.2.3` executed on a real forked JVM |
| Mill consumer-side delivery (`kettle-mill-plugin`) | **Shipped, validated** (v1.3 Phase 28) | MILL-01, MILL-02, MILL-03 | `.planning/milestones/v1.3-phases/28-mill-delivery/28-GATE-EVIDENCE.md` — real self-bootstrapped Mill 1.0.6, both compileClasspath/runClasspath targets, 3-run cache no-op proof, hostile-neighbor + genuine-fork proof across a persistent daemon, real published `io.arrow-kt:arrow-core-jvm:2.2.3` executed on a real forked JVM |
| scala-cli — honest documented answer | **Shipped, validated** (v1.3 Phase 29) | SCALACLI-01 | `docs/USAGE.md` § "scala-cli" + `.planning/phases/29-scala-cli-honest-answer/evidence/` — real `scala-cli export --sbt` and `--mill`, each retrofitted with the corresponding Kettle plugin, compiling a TASTY-only construct and executing on a real JVM (`KETTLE-SCALACLI-RUN=8` / `KETTLE-SCALACLI-MILL-RUN=8`) |

## Shipped and validated, in detail

### Author-side path (v1.0/v1.1)

- Kotlin classes/interfaces/inheritance, generics with declaration-site variance, top-level functions/
  properties, objects/companions, data classes → Scala 3 case classes, enum classes → Scala 3 enums, sealed
  hierarchies → exhaustive `match`, extension functions → extension methods, context parameters → `using`
  clauses, `Mirror`-based `derives` — all validated against real published Arrow, both Scala 3 matrix legs
  (3.3.8 LTS floor, 3.9.0 latest), real `scalac` compile + real JVM execution (never typecheck-only).
- v1.1 added: `typealias`, interface delegation, single-level `inner class`, full default-argument-value
  support (trailing run, single non-trailing drop, `copy()` partial application, constructor omission),
  `@JvmInline value class`/unsigned-primitive erase-and-forward, generic-constructor type-argument inference.
  22/22 v1.1 requirements Validated at milestone close (`.planning/milestones/v1.1-MILESTONE-AUDIT.md`).

### Consumer-side path (v1.2)

- The same core surface (classes, generics, data/enum/sealed, extension functions, context parameters,
  `Mirror`) reconstructed from `@Metadata` + ASM alone, with **zero kotlinc dependency**, proven
  byte-for-byte structurally equivalent to the IR-plugin oracle via a differential-equivalence test harness.
- The v1.1 fidelity surface layered on additively ("refuse more, ship less" — CPARITY-06): every unreached
  construct is a located skip-with-warning, never silent.
- Falsifiable acceptance bar: real published `io.arrow-kt:arrow-core:2.2.3` (zero Kettle anywhere in Arrow's
  own build) compiles `-Werror` and executes correctly, both matrix legs, `-Ycheck:all` clean both legs
  (CVALID-01); a real two-kotlinc-major version-skew slice (1.9.25 vs 2.4.0) consumed correctly, both legs
  (CVALID-02). 22/22 v1.2 requirements Validated (`.planning/milestones/v1.2-MILESTONE-AUDIT.md`).

### v1.3 delivery-breadth work so far

- **SHARE-01/02/03**: jar classification and the on-disk cache-key format extracted into
  `kettle-consumer-support`, reused unchanged by the Gradle path (now delegating rather than duplicating) and
  by the sbt path.
- **TSPIKE-01/02**: real measured scratch-project probes settled sbt-major scope (1.x only) and ruled out a
  shared "shadow Maven repo" substitution mechanism across tools (see `ARCHITECTURE.md`).
- **SBT-01..04**: one `addSbtPlugin(...)` line substitutes derived jars on both `Compile` and `Runtime`;
  cached (second consecutive build is a no-op, proven by identical file mtimes across a cold/warm/re-derive
  three-run sequence); isolated (a hostile-neighboring-plugin negative control and a genuine
  `Class.forName`-based fork-proof both PASS); validated against real published Arrow executing the exact
  same output string as the v1.2 Gradle precedent, byte-for-byte.
- **MILL-01..03**: one `//| mvnDeps` header line plus a `KettleModule` mixin substitutes derived jars on both
  `compileClasspath` and `runClasspath`; cached (second consecutive build is a no-op via Mill's own task
  cache, every derived entry a `.dest`-rooted `PathRef`); isolated (hostile-neighbor purity and a genuine
  out-of-process fork-proof both hold even across Mill's persistent daemon); validated against the same real
  published Arrow, byte-for-byte with the Gradle and sbt precedents (`28-GATE-EVIDENCE.md`).
- **SCALACLI-01**: no automatic scala-cli integration exists (no post-resolution extension point — an
  architectural fact, not a gap); the honest answer is a proven manual redirect via `scala-cli export
  --sbt|--mill` then the corresponding Kettle plugin, driven end-to-end by `ScalaCliExportSbtTest` /
  `ScalaCliExportMillTest` on every test run.

## Supported Kotlin constructs

Every Kotlin construct Kettle supports, the one-sentence mechanism behind it, and a real evidence file. Rows
are grouped by construct category. Where a `GATE-EVIDENCE.md` file exists for the construct's own work it is
cited; where none exists (that convention started partway through v1.1), the real acceptance-test source file
proving the construct is cited instead.

### Core shapes

| Construct | Mechanism-or-Reason |
|---|---|
| `class`/`interface` + inheritance | Emits a Scala 3 `class`/`trait` carrying the real inheritance edges (`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassShapeAcceptanceTest.kt`, `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InheritanceAndVarianceAcceptanceTest.kt`) |
| Generics with `in`/`out` variance | Maps to Scala 3 `-`/`+` declaration-site variance (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InheritanceAndVarianceAcceptanceTest.kt`, `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/GenericSignatureAcceptanceTest.kt`) |
| Top-level functions/properties | Emits Scala 3 top-level defs directly, with no synthetic wrapper class exposed to the caller (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/TopLevelAndObjectAcceptanceTest.kt`) |
| `object` / companion `object` | Emits a Scala 3 `object` with correct companion linkage (`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ObjectShapeAcceptanceTest.kt`, `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/TopLevelAndObjectAcceptanceTest.kt`) |
| `data class` | Emits a Scala 3 case class with `copy`/`equals`/`hashCode`/`unapply` (`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CaseClassShapeAcceptanceTest.kt`, `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataClassAcceptanceTest.kt`, `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataClassUnapplyAcceptanceTest.kt`) |
| `enum class` | Emits a Scala 3 `enum` (`scala.reflect.Enum`, `values`/`valueOf`/`fromOrdinal`) (`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/EnumShapeAcceptanceTest.kt`, `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SimpleEnumAcceptanceTest.kt`, `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/EnumClassCaseAcceptanceTest.kt`) |
| `sealed class`/`sealed interface` | Emits a Scala 3 `sealed trait` plus its case-class hierarchy, giving real compiler-checked exhaustiveness (`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/SealedShapeAcceptanceTest.kt`, `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SealedHierarchyAcceptanceTest.kt`, `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/MultiFileSealedHierarchyAcceptanceTest.kt`, `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NestedSealedHierarchyAcceptanceTest.kt`) |
| Extension functions (`fun T.foo()`) | Emits Scala 3 extension methods, callable with dot syntax (`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ExtensionShapeAcceptanceTest.kt`, `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionAcceptanceTest.kt`, `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionAmbiguityAcceptanceTest.kt`) |
| Method bodies (control flow) | Emits a body-less `DEFDEF` that drives the caller's typechecking while real execution dispatches to kotlinc's own already-correct `.class` bytecode (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/MethodBodyAcceptanceTest.kt`, `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt`) |
| `when` over a sealed hierarchy | Compiles to a genuine Scala 3 `match` with real compiler-checked exhaustiveness (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/WhenOverSealedAcceptanceTest.kt`) |

### Real-world validation (Arrow)

| Construct | Mechanism-or-Reason |
|---|---|
| A real Scala 3 project depending on a Kettle-built Kotlin library end-to-end | `scalac` resolves and typechecks through the generated TASTY with no Java-interop fallback (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowModuleCompileSmokeTest.kt`, `examples/arrow-showcase/`) |
| Arrow's stable core surface (`Either`/`Option`/`Ior`, extensions, generics with variance) | Compiles and executes against real, unmodified Arrow source (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowEitherAcceptanceTest.kt`, `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowOptionAcceptanceTest.kt`, `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowIorAcceptanceTest.kt`, `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowExtensionFunctionAcceptanceTest.kt`) |
| Module/companion facade classes at runtime | Synthesized facade classes carry a real `MODULE$` field, so a Scala caller's static dispatch resolves at execution time (`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ModuleFacadeRuntimeBackingTest.kt`) |
| Applied generics and method-level type parameters | Applied type constructors and method-level type parameters are pickled directly, unblocking real generic signatures (`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/AppliedGenericShapeAcceptanceTest.kt`) |
| Nested case classes as companion-object members (`Either.Left`/`Right`, `Ior.Both`) | Nested classes are emitted as members of their owner's companion, preserving the Kotlin nesting path (`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/NestedClassShapeAcceptanceTest.kt`) |
| Unsupported-construct handling | Any construct Kettle cannot represent is skipped with a located, categorized diagnostic rather than silently mis-emitted (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/UnsupportedFeatureSkipAcceptanceTest.kt`, `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt`) |

### Extended fidelity

| Construct | Mechanism-or-Reason |
|---|---|
| Default and named parameters | Trailing-run defaults forward via `INVOKESTATIC` to kotlinc's real `$default` method, and named arguments read the real TASTY parameter names (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DefaultArgumentAcceptanceTest.kt`, `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NamedArgumentAcceptanceTest.kt`, `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ConstructorDefaultAcceptanceTest.kt`, `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/CopyPartialApplicationAcceptanceTest.kt`) |
| Operator overloading (`operator fun`) | Patches a real, executable Scala-callable alias (`+`, `-`, `*`, `apply`, `update`, ...) onto the host class, forwarding to the unchanged plain-named method (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/OperatorOverloadAcceptanceTest.kt`) |
| Nullable types (`T?`) | Plain `T` for reference types; a nullable primitive boxes to its real `java.lang` wrapper (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NullableTypeAcceptanceTest.kt`) |
| Delegated properties | Delegated `val`/`var` fall back to invoking the real getter/setter when no same-named backing field exists (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DelegatedPropertyAcceptanceTest.kt`, `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/MutablePropertyAcceptanceTest.kt`) |
| Mutable class-body `var` properties | Real `PUTFIELD`/`INVOKEVIRTUAL` write-side backing under the NameTransformer-encoded JVM setter name (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/MutablePropertyAcceptanceTest.kt`) |
| Companion factory patterns | A companion `operator fun invoke(...)` reuses the operator-alias mechanism to become a Scala `apply` (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/CompanionFactoryAcceptanceTest.kt`) |
| `internal` visibility modifier | Declaration lists are filtered to public members only, so `internal` members are absent from the emitted TASTY entirely (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InternalVisibilityAcceptanceTest.kt`) |
| `@JvmInline value class` (top-level function, primitive or `String` underlying) | Erased everywhere to the underlying type, with a classfile-prefix plus erased-descriptor scan resolving kotlinc's mangled method name (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt`) |
| Unsigned primitives (`UInt`/`ULong`/`UByte`/`UShort`) | Ride the value-class erase-and-mangle mechanism unchanged, erasing to the signed underlying type (raw round-trip value only) (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/UnsignedPrimitiveAcceptanceTest.kt`) |
| Function literals with receiver (`T.() -> R`) — functional use | An ordinary Scala lambda, with the receiver folded into the leading positional parameter (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FunctionLiteralWithReceiverAcceptanceTest.kt`) |
| Callable/property references used as function values | Compile to a synthetic `kotlin.jvm.functions.FunctionN`, callable as an ordinary Scala lambda (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/CallableReferenceAcceptanceTest.kt`) |
| Functional interfaces (`fun interface`, SAM) | An ordinary single-abstract-method JVM interface, with Scala 3's own SAM conversion doing the rest (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FunInterfaceAcceptanceTest.kt`) |
| Type aliases (`typealias`) | A monomorphic top-level alias is emitted as a real Scala 3 top-level `type` alias (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/TypeAliasAcceptanceTest.kt`) |
| Interface delegation (`class X : Y by z`) | kotlinc's own delegated-member forwarders pass extraction unchanged, and the synthetic delegate field is dropped (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InterfaceDelegationAcceptanceTest.kt`) |
| Multiple upper bounds (`where T : A, T : B`) — emission | Emits a real Scala 3 intersection upper bound that `scalac` unpickles and typechecks; the all-interface runtime round trip stays deferred (see the Deferred table) (`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/IntersectionBoundShapeAcceptanceTest.kt`) |
| Generic-constructor type-argument inference | The primary constructor's type-parameter clause is pickled as a shared back-reference to the class's own type-parameter symbol (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/GenericConstructorInferenceAcceptanceTest.kt`) |
| Single-level `inner class` | The outer instance is folded into the primary constructor as a leading value parameter (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassAcceptanceTest.kt`, `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/InnerClassShapeAcceptanceTest.kt`) |

### Context parameters and Mirror support

| Construct | Mechanism-or-Reason |
|---|---|
| Context parameters (`context(name: Type)`) | Emits a leading Scala 3 `using` clause that a caller satisfies with a `given` or an explicit `using` argument (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ContextParameterAcceptanceTest.kt`) |
| Context parameter combined with an extension receiver | Both the context clause and the receiver are populated on the same definition and execute together (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ContextParameterAcceptanceTest.kt`) |
| `data class` `Mirror` support | Scala 3's own typer synthesizes `Mirror.Product` from the case-class shape Kettle already emits, with no Mirror-specific code (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/MirrorAcceptanceTest.kt`) |
| Sealed-hierarchy `Mirror` support | Scala 3's own typer synthesizes `Mirror.Sum`, proven for flat and nested/multi-level hierarchies (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/MirrorAcceptanceTest.kt`) |
| `enum class` Mirror-adjacent scaffolding (partial) | `MirroredMonoType`/`values`/`valueOf`/`fromOrdinal` scaffolding ships for `scala.reflect.Enum`; a full `Mirror.Sum` for a Kotlin `enum class` is narrower than the sealed-hierarchy proof and is not claimed (`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/EnumShapeAcceptanceTest.kt`, `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SimpleEnumAcceptanceTest.kt`) |

### Consumer-side derivation

The same Kotlin constructs listed above are also reachable from a plain, already-published jar with no
compiler plugin in the library's own build. Those constructs are not repeated here — the rows below are the
capabilities that exist only on the consumer path.

| Construct | Mechanism-or-Reason |
|---|---|
| Derivation from a plain, already-published jar | Reconstructs the Kotlin surface from `.class` files plus `@Metadata` via ASM with zero kotlinc dependency, proven equivalent to the compiler-plugin output by a differential harness (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DifferentialEquivalenceTest.kt`) |
| Metadata-version-skew tolerance | Lenient metadata reading spans two real kotlinc majors (1.9.25 and 2.4.0) without a re-publish (`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VersionSkewConsumerProofTest.kt`) |
| Real published Arrow consumed with zero Kettle in Arrow's own build | Compiles under `-Werror`, executes, and passes `-Ycheck:all` on both Scala 3 matrix legs (`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt`) |
| Automatic substitution of derived jars at build time | A Gradle artifact transform swaps in the derived jar before `scalac` runs, cached by the build tool's own transform cache (`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/ConsumerTransformAcceptanceTest.kt`) |

### Kotlin Multiplatform (`expect`/`actual`, JVM `actual` target only)

Kettle reads the already-resolved JVM `actual` target of a multiplatform library (the `-jvm` jar, or the
`jvm()` compilation of a Gradle `kotlin("multiplatform")` build) and nothing else. An `expect` declaration never
reaches a compiled JVM jar, and Kettle has no `expect`/`actual`-aware code path of its own: a compiled `actual`
declaration is ordinary Kotlin/JVM output and goes through the same mechanisms as the rows above. JS, Native and
`.klib` output are ignored entirely.

| Construct | Mechanism-or-Reason |
|---|---|
| `kotlin("multiplatform") { jvm() }` module through the compiler plugin, with or without a second non-JVM target | The plugin attaches to the `jvm()` compilation only (`:compileKotlinJvm`); a `js()` or `linuxX64()` target alongside it still compiles but carries no Kettle output, and the derived `.tasty` set is identical to a plain `kotlin("jvm")` twin (`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/KettleKmpGroundTruthTest.kt`, `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/KettleKmpGroundTruthDualTargetTest.kt`) |
| `actual class`/`fun`/`val`/`object`/`interface` | Derived exactly like the same declaration without `actual`, then compiled `-Werror` by a Scala 3 consumer and executed (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ActualDeclarationKindAcceptanceTest.kt`) |
| `actual annotation class` | Same outcome as any Kotlin annotation class: no `.tasty` is derived for it, matching a plain-JVM control exactly (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ActualDeclarationKindAcceptanceTest.kt`) |
| Monomorphic `actual typealias` | Reuses the ordinary `typealias` mechanism; the derived `.tasty` set is byte-for-byte identical to a plain-typealias control (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ActualTypeAliasAcceptanceTest.kt`, `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MonomorphicActualTypeAliasConsumerProofTest.kt`) |
| `actual typealias` to a generic platform class (`AtomicRef<T> = java.util.concurrent.atomic.AtomicReference<T>`), consumer path | The derived facade names the alias, not its expansion, for any public alias declared in the jar being derived that expands to a Java class; aliases consumed from a dependency, such as the stdlib's `ArrayList`, keep expanding (`kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/AbbreviatedTypeAliasTest.kt`, `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ActualTypeAliasConsumerProofTest.kt`) |
| Default parameter value declared only on the `expect` side | Stays optional in the derived facade with no Kettle-specific handling, because kotlinc copies the default onto the `actual` parameter before Kettle's IR hook runs (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExpectActualDefaultExtractionTest.kt`, `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExpectActualDefaultAcceptanceTest.kt`) |
| `expect class` with an `actual companion object` | The JVM-target companion classfile has zero semantic `javap -v` differences from an ordinary companion and extracts with zero diagnostics. The KT-59644 companion collision is a Native klib metadata-compile frontend error, fixed upstream in Kotlin 1.9.20 (Kettle pins 2.4.0), so it never reaches a JVM jar; investigated and cleared, not an open risk (`.planning/research/COMPANION-SPIKE.md`) |
| Dotted common source-file names (`CompletionHandler.common.kt`) | The file facade gets a legal Scala name, so the file's top-level declarations derive instead of being skipped (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DottedSourceFileFacadeAcceptanceTest.kt`) |
| Real published multiplatform `-jvm` jars | `kotlinx-atomicfu-jvm:0.33.0`, `kotlinx-serialization-core-jvm:1.11.0` and `ktor-client-core-jvm:3.6.0` are consumed end to end on a real JVM, and `kotlinx-datetime-jvm`/`kotlinx-coroutines-core-jvm` are re-checked by `actual` shape, with zero `expect`/`actual`-specific defect (`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/AtomicfuRealLibraryConsumerProofTest.kt`, `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/SerializationCoreRealLibraryConsumerProofTest.kt`, `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KtorClientCoreRealLibraryConsumerProofTest.kt`, `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeExpectActualShapesTest.kt`, `kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/ExpectActualShapesTest.scala`) |
| Current published multiplatform `@Metadata` versions | Every `@Metadata`-bearing class in the three jars above reads leniently; the highest version seen (2.3.0) is below the pinned reader ceiling (2.4.0) (`kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/KmpLibraryMetadataSkewTest.kt`) |

Limits measured along the way, none of them specific to `expect`/`actual`:

- Generic platform-class alias preservation is consumer-path only (the compiler-plugin path still refuses a
  non-platform generic alias), and it is proven against a real multiplatform compile of a synthetic alias, not
  a published library: `kotlinx-atomicfu-jvm:0.33.0`'s `AtomicRef<T>` is now a standalone class.
- Two derived file facades in the same package that both declare a top-level member of the same name collide in
  Scala ("Toplevel definition X is defined in ... and also in ..."), because Scala merges top-level members
  across files where Kotlin keeps each file's in its own `XxxKt` class. Multiplatform source layouts reach this
  often (`kotlinx-datetime`'s `UtcOffset`, re-measured in v2.1; `ktor-client-core`'s `HttpClient`, observed on
  3.1.3 and not re-measured since), but the cause is per-file facade derivation, not `expect`/`actual`. Still
  open.
- An extension property with a receiver type (for example `ktor-client-core`'s `ProxyConfig.type`) is refused
  by the metadata front-end, `actual` or not.
- Only a class's primary constructor is exposed, so a public secondary `actual constructor` behind an
  `internal` primary one (`kotlinx-datetime`'s `FixedOffsetTimeZone`) is unreachable from Scala.
- Every measurement is pinned to Kotlin 2.4.0, the Kotlin Gradle plugin 2.4.0 and Gradle 9.6.1.

### Engine fidelity and interop fixes

Constructs and interop shapes reached by later fidelity work, each proven against a real, unmodified
third-party library rather than a synthetic fixture alone.

| Construct | Mechanism-or-Reason |
|---|---|
| Corrupted derived classfile | A real bytecode-corruption defect in derivation was root-caused and fixed, so the affected classes load (`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CorruptedClassfileFixtureTest.kt`) |
| `data object` | Derived as its own construct rather than folded into plain `object` handling (`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DataObjectFixtureTest.kt`) |
| `ByteArray` parameters in an overloaded factory cluster | A `kotlin.ByteArray` parameter no longer poisons Scala overload resolution for every overload sharing that method name (`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/RequestBodyConsumerProofTest.kt`) |
| Concrete `open` methods with a real body | No longer marked abstract in the derived TASTY, so a Scala subclass is not forced to implement them (`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/AbstractFlagGroundTruthTest.kt`) |
| JVM multi-file classes (`@JvmMultifileClass`/`@JvmName`) | Kettle's derivation replicates kotlinc's own multi-file-class merging, so the merged facade carries every part's members (`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileClassGroundTruthTest.kt`, `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileFacadeFixtureTest.kt`) |
| Applied-type pickling in constructor and method positions | The applied-type TASTY tag is now selected correctly at all four call sites that previously wrote the type-tree tag (`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/A1FixtureProofTest.kt`, `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/A1ClassLevelFBoundShapeAcceptanceTest.kt`) |
| Per-unit derivation robustness | A single unit that throws during derivation is isolated as a located skip instead of aborting the whole derived jar (`kettle-consumer/src/test/kotlin/dev/kettle/consumer/PerUnitEmissionRobustnessTest.kt`) |
| Typed lens APIs with a generic owner (`http4k` `Lens`) | The lens surface is emitted with its real owner instead of a null owner, so a Scala consumer can construct and extract through it (`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt`) |
| Method type-parameter bound referencing an enclosing class type parameter | Supported end-to-end: the earlier mapper refusal was removed, and real unmodified `http4k-core` derives with zero refusals of this shape (`kettle-mapper/src/test/kotlin/dev/kettle/mapper/EnclosingClassTypeParamBoundRefusalTest.kt`, `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/EnclosingClassTypeParamBoundShapeAcceptanceTest.kt`) |
| Bounded method type parameters in module-facade forwarders | A self-referential method-level bound is no longer erased to `Object` in the forwarder descriptor, so the call resolves at runtime (`kettle-mapper/src/test/kotlin/dev/kettle/mapper/FBoundedMethodTypeParamNarrowingTest.kt`) |
| `@JvmField`-hoisted companion constants and companion factory methods | Get real, reachable classfile backing instead of stub-only members, so reading a companion constant or calling a factory executes (`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CompanionFixtureTest.kt`) |
| Kotlin default parameters on the consumer path | The internal default-parameter convention is bridged into a Scala-callable form (`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DefaultBridgeFixtureTest.kt`) |
| Generic-array `vararg` (`vararg x: T`) | Consumable from Scala with real `T*` varargs syntax through disambiguated overloads (`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VarargFixtureTest.kt`) |
| `object X : SomeGenericSuperclass(...)` | The module facade carries the real supertype instead of `java.lang.Object`, removing a real `VerifyError` at first use (`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt`) |
| Scala 3 LTS and latest matrix legs | Every construct above is proven on both the Scala 3 LTS floor and the latest release, never a single leg (`gradle.properties` — `kettleScalaLtsVersion`/`kettleScalaLatestVersion`) |
| `suspend fun` ABI (plain and class/interface members, with or without a receiver) | Derived as a trailing `using Continuation[T]` clause plus a `T \| CoroutineSuspended` return type, matching the real post-CPS-lowering JVM shape (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendAbiConstructionAcceptanceTest.kt`, `SuspendClassMemberRuntimeRoundTripTest.kt`, `SuspendExtensionRuntimeRoundTripTest.kt`, `SuspendMilestoneAcceptanceTest.kt`) |
| `kotlinx-coroutines-core` (`Job`/`CoroutineScope`/`Deferred`/`Dispatchers`, `launch`/`async`, `Flow`/`FlowCollector`) | The real, unmodified jar derives and runs end-to-end — `kettle-runtime`'s `Future.fromSuspend`/`suspend[T,R]` bridge a Scala caller into real suspend call sites, including `FlowKt.onEach`'s raw CPS action parameter with no caller-side cast (`kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/SuspendFlowBridgeTest.scala`, `CoroutineTypesTest.scala`, `DispatchersTest.scala`) |

**On raw JVM-interop pain.** The internal tracker also lists these same constructs a second time under a
"JVM interop pain points" framing — what a Scala caller would have to hand-write without Kettle. That is a
re-grouping of the rows above, not additional coverage: every construct it names appears either in the tables
above or in the unsupported tables below.

## Unsupported, deferred, and out-of-scope constructs

Constructs Kettle does not support, split by whether the boundary is permanent or a v2 candidate. Each row
cites where the reason is recorded.

### Out-of-scope (permanent)

| Construct | Reason |
|---|---|
| Reified type parameters (`inline fun <reified T>`) | Reification happens entirely by inlining the function's source at every call site, a compiler-internal mechanism with no TASTY shape a Scala caller could ever trigger (`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` `REIFIED_TYPE_PARAMETER`; `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ReifiedTypeParameterAcceptanceTest.kt`) |
| Compiler contracts (`contract { ... }`) | A compiler-internal smart-cast hint with zero bytecode or TASTY representation of any kind (`.planning/FEATURE-PARITY.md` § Out of Scope) |
| `@DslMarker` scope isolation | It restricts which implicit receiver is visible inside a nested lambda-with-receiver; Scala 3 has no implicit-receiver-scoped lambda body to restrict (`.planning/FEATURE-PARITY.md` § Out of Scope) |
| `expect` declarations as a derivation input, and JS/Native-aware facades | Kettle reads only the compiled JVM `actual` target, which is supported (see the Kotlin Multiplatform table above); an `expect` declaration never reaches a compiled JVM jar, so there is nothing to derive from it or to check its `actual` against (`.planning/REQUIREMENTS.md` § Out of Scope) |
| Full Java-interop annotation semantics (`@JvmStatic`, `@JvmName`, and friends) | These target `javac`-facing interop, not a Scala 3 caller (`.planning/FEATURE-PARITY.md` § Out of Scope) |
| Higher-kinded-type emulation (`Kind<F, A>`) | A historical pre-0.11 Arrow pattern that current Arrow no longer uses (`kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` `HIGHER_KINDED_TYPE`) |
| Byte-for-bit Scala `lazy val` reconstruction | A plain forwarding getter is functionally correct for a caller, so the bit-level shape buys nothing (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DelegatedPropertyAcceptanceTest.kt`) |
| Unnamed context receivers (`context(Foo)`) | Deprecated upstream; the pinned Kotlin release ships named context parameters instead, which are supported (`.planning/FEATURE-PARITY.md` § Context Parameters & Mirror Support) |
| Unsigned-arithmetic semantics (overflow, unsigned comparison and division) | Only the raw round-trip value ships — a Scala consumer receives the raw bits kotlinc's own unsigned operation produced, nothing more (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/UnsignedPrimitiveAcceptanceTest.kt`) |
| A consumer-side Scala 3 compiler plugin reading `@Metadata` directly | A closed architectural door: a `dotc` plugin phase runs after the frontend has already fixed the classpath and loaded dependency symbols, so it physically cannot inject Kotlin TASTY at that point (`.planning/PROJECT.md` § Out of Scope) |
| A scala-cli-native in-process integration | scala-cli exposes no post-resolution extension point by design; the supported answer is exporting to sbt or Mill and using the matching Kettle plugin (`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ScalaCliExportSbtTest.kt`, `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ScalaCliExportMillTest.kt`) |
| Scala 2 to TASTY generation | A separate, still-unstarted generation path; a sequencing choice rather than a rejection (`.planning/FEATURE-PARITY.md` § Out of Scope; `.planning/PROJECT.md` § Out of Scope) |

### Deferred (v2)

| Construct | Reason |
|---|---|
| Multiple upper bounds, all-interface runtime round trip | Kotlin erases a multi-interface bound to the first bound while Scala's intersection erasure is commutative with a lexicographic tie-break, so the two compilers emit different constructor descriptors — a language-level JVM erasure divergence, not a Kettle defect (`kettle-mapper/src/test/kotlin/dev/kettle/mapper/FBoundedMethodTypeParamNarrowingTest.kt`) |
| F-bounded type parameters, class level | The original tag-selection blocker is fixed, but fixing it unmasked a cyclic-reference error needing a symbol-plus-prefix type-reference writer the pickler does not have (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FBoundAcceptanceTest.kt`) |
| F-bounded type parameters, method level | Hits the same bounded-type-parameter erasure residual as the multiple-upper-bounds case, and is refused with a located diagnostic rather than mis-erased (`kettle-mapper/src/test/kotlin/dev/kettle/mapper/FBoundedMethodTypeParamNarrowingTest.kt`) |
| Value class in a generic, nullable or `Any` position | Refused with a located diagnostic rather than mis-erased; only the top-level-function case over a primitive or `String` ships (`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` `VALUE_CLASS`) |
| Value class over a non-primitive underlying type | Same located refusal — the erase-everywhere mechanism is only proven for a primitive or `String` underlying type (`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` `VALUE_CLASS`) |
| Nested value class, and an interface-implementing value class | Same located refusal; both shapes are outside the proven erase-and-mangle scope (`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` `VALUE_CLASS`) |
| `kotlin.Result` | Carries its own named refusal diagnostic as a value-class deep-cut case (`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` `VALUE_CLASS`) |
| Value class in a class-member, property or constructor-parameter position | Only top-level functions ship; the member positions are refused rather than mis-erased (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt`) |
| Default argument values on abstract or interface members | Only concrete-member defaults ship (`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` `DEFAULT_ARGUMENT`) |
| Arbitrary-subset default-argument omission | The shipped omission set is the trailing run plus a single non-trailing drop; true Scala default-getters for any subset are not built (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DefaultArgumentAcceptanceTest.kt`) |
| `PermittedSubclasses` attribute consumption | Captured during extraction but consumed by no mapping step — real published Arrow's bytecode carries no such attribute, so no acceptance bar forced it (`kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/AsmClassFacts.kt`) |
| Nested plain-class `val` accessor naming | The emitted accessor name differs from kotlinc's real getter name for a non-`data` nested class — a frozen shared naming choice, not a per-construct verdict (`.planning/PROJECT.md` § Deferred to v2) |
| Inner class of a generic outer, on the consumer path | A located skip with a Java-interop fallback, matching the compiler-plugin path's own limit (`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/InnerClassConsumerProofTest.kt`) |
| `class X : Interface<Concrete>` as an applied class-path mixin parent | A latent pickler gap on the applied class-path mixin case, refused rather than emitted wrong (`.planning/PROJECT.md` § Deferred to v2; `.planning/FEATURE-PARITY.md` § Extended Fidelity) |
| Function-literal-with-receiver DSL ergonomics | The functional use ships; Scala 3 has no literal syntax equivalent to Kotlin's implicit-receiver lambda body, so the DSL feel does not carry over (`.planning/FEATURE-PARITY.md` § JVM Interop Pain Points) |
| Reflective callable and property references (`KFunction`, `KProperty`, `.call(...)`) | `simpleName`/`qualifiedName`/`.java`/`isInstance`, property `.get()`/`.name` and function-reference `.invoke(...)` work with no extra jar; `.members`/`.parameters`/`.returnType`/`.call(...)`/`.callBy(...)` need the consumer's own `kotlin-reflect` jar (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KReflectRichSurfaceAcceptanceTest.kt`) |
| The `Raise` DSL surface | The underlying context-parameter mechanism ships; `Raise`'s own DSL usage of it is unaddressed (`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` `CONTEXT_RECEIVER_OR_RAISE`) |
| `org.http4k.lens.Path` companion factory construction | Constructing the lens through its companion factory throws `NoSuchMethodError` at real JVM execution — an open companion-backing-family defect with no owning phase yet (`.planning/PROJECT.md` § Active; `.planning/REQUIREMENTS.md` § v2 Requirements, PATHOF-01) |
| JSON body auto-derivation through `http4k-format-jackson`'s non-inline path | An any-candidate-forces-completion crash reached through a sibling overload in an incompletely derived websocket surface blocks the non-inline alternative (`.planning/PROJECT.md` § Active; `.planning/REQUIREMENTS.md` § v2 Requirements, JSONCOMPLETION-01) |
| Metals/BSP-visible derived symbols for sbt and Mill | A real, unverified risk that a classpath override does not propagate to each tool's independently computed BSP export path; needs its own targeted spike (`.planning/PROJECT.md` § Deferred to v2) |
| A `doctor`/dry-run diagnostic subcommand across delivery layers | Not attempted; tracked as a v2 candidate (`.planning/PROJECT.md` § Deferred to v2) |
| A true scala-cli-native wrapper | Would require the shadow-repository substitution mechanism that a real spike measured as a no-go, plus demonstrated demand (`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ShadowMavenRepoProbeTest.kt`) |
| sbt 2.x support | Measured mutually incompatible with sbt 1.x plugin artifacts, which use a different cross-suffix (`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtMajorVersionSplitProbeTest.kt`) |
| `.klib` (Kotlin/Native and Multiplatform container format) as an input | A separate binary format needing a new front-end; Kettle reads a multiplatform library's JVM `actual` jar instead (`.planning/REQUIREMENTS.md` § v2 Requirements, KMP-08) |
| Kotlin Multiplatform Android (`.aar`) target | A distinct target with its own packaging and API-level desugaring concerns, not a JVM-target detail (`.planning/REQUIREMENTS.md` § v2 Requirements, KMP-09) |

### Audit notes

These tables were built by checking each construct against the shipped code and its evidence file rather than
against the internal tracker's own status cells. Five entries turned out to be stale or filed under the wrong
boundary, and are corrected here:

- **Context parameters are supported.** The internal tracker's out-of-scope table still carries a single line
  covering "context receivers / `Raise` DSL" as deferred-pending-work. Three different things sit behind it,
  with three different statuses: named context parameters ship and are in the supported table; unnamed context
  receivers are permanently out of scope, because the pinned Kotlin release replaced them with named context
  parameters; and only the `Raise` DSL surface is still deferred.
- **Method type-parameter bounds that reference an enclosing class type parameter are supported.** The
  diagnostic enum in `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` still
  carries an entry for this shape labelled as a future candidate, but the refusal behind it was removed and
  real unmodified `http4k-core` now derives with zero refusals of this shape. The enum entry is retained but
  unused; the construct is a supported row.
- **Configurable Scala 3 and Kotlin compiler versions ship.** The internal tracker's build/toolchain table
  still lists them, and the related cross-file same-name extension follow-up, as planned work. Both shipped;
  see [`version-configuration.md`](version-configuration.md).
- **Reified type parameters, compiler contracts and `@DslMarker` are permanent, not deferred.** A coarser
  project-level list groups them with v2 candidates, but each has a real refusal diagnostic behind it and no
  representable Scala 3 shape, so they are listed as permanently out of scope above. The same list's blanket
  entry for callable and property references predates the shipped function-value half, which is why only the
  reflective half appears as deferred.
- **Unsigned arithmetic is a permanent boundary, not a v2 candidate.** A project-level deferral list still
  carries unsigned-arithmetic semantics as an open, unaddressed v2 concern. The per-construct record says the
  opposite, twice and in bold: only the raw round-trip value ships, and unsigned-correct overflow, comparison
  and division semantics are permanently out of scope, confirmed on both matrix legs. The row above follows
  the per-construct verdict and cites it, not the deferral list.
- **`suspend fun`/`kotlinx-coroutines` support ships.** Both tables above carried a row for this (one calling
  it permanently out of scope with "no Scala 3 equivalent exists," the other calling it deferred to "its own
  future milestone") — stale since v1.7 (plain `suspend fun` ABI) and v2.0 (`kotlinx-coroutines-core`: `Job`,
  `CoroutineScope`, `Deferred`, `Dispatchers`, `launch`/`async`, `Flow`/`FlowCollector`). Both rows removed;
  see the new row in "Engine fidelity and interop fixes" above. The same bullet used to call Kotlin Multiplatform `expect`/`actual` a permanent boundary and to blame it for a
  real Ktor jar failing from Scala. Both are stale since v2.1: the JVM `actual` target is supported (see the
  Kotlin Multiplatform table above), and the Ktor failure was a cross-facade top-level name collision on
  `HttpClient` (`.planning/research/post-v2.0-candidates.md`), a general limit listed under that table.

Deliberately not given their own construct rows:

- **Delivery mechanisms** (Gradle, sbt, Mill, the scala-cli export path, the shared classifier/cache module) —
  covered by the delivery-mechanism table at the top of this document, and not Kotlin language constructs.
- **Constructs re-validated a second time on the consumer path** — the same Kotlin construct reached through a
  second delivery path gets one row, not two.
- **The internal tracker's interop-pain-points restatement** — a re-grouping of constructs already tabled here.
- **Build and toolchain configurability** — real, shipped, and documented in
  [`version-configuration.md`](version-configuration.md) and [`USAGE.md`](USAGE.md), but not a Kotlin
  construct.
- **Test-suite breadth commitments** — a project practice, not a construct.

### Citations still pending a permanent product-level artifact

The two tables above cite a real, locatable product-level file wherever one exists (a test class, a mapper
source file, or an `UnsupportedConstruct` enum entry). For the rows below, no such artifact exists yet — each
claim was only ever established through planning-process research, an informal aside inside a
differently-scoped test, or a manual/ad-hoc check rather than a permanent, dedicated test — so the row above
still carries its original `.planning/` citation rather than a fabricated or borrowed product-level one. That
is a real, tracked limitation, not an oversight:

| Construct | Why no product-level artifact exists yet | Current `.planning/` citation |
|---|---|---|
| Compiler contracts (`contract { ... }`) | Erased by kotlinc before Kettle's IR extraction ever sees it — no Kettle code path observes this construct at all, so there is nothing in source to cite | `.planning/FEATURE-PARITY.md` § Out of Scope |
| `@DslMarker` scope isolation | Same as contracts: a source-only annotation with no IR/runtime trace Kettle's extractor ever observes | `.planning/FEATURE-PARITY.md` § Out of Scope |
| Full Java-interop annotation semantics (`@JvmStatic`, `@JvmName`, and friends) | A breadth statement about the boundary as a whole, not one located refusal — no single diagnostic or test covers "full" semantics | `.planning/FEATURE-PARITY.md` § Out of Scope |
| Unnamed context receivers (`context(Foo)`) | The syntax was removed upstream by the pinned Kotlin release, so no Kettle code path ever encounters it to refuse | `.planning/FEATURE-PARITY.md` § Context Parameters & Mirror Support |
| A consumer-side Scala 3 compiler plugin reading `@Metadata` directly | An architectural conclusion about `dotc`'s own plugin-phase ordering, reasoned about rather than exercised by a Kettle test | `.planning/PROJECT.md` § Out of Scope |
| Scala 2 to TASTY generation | A not-yet-started generation path — there is no code to cite | `.planning/FEATURE-PARITY.md` § Out of Scope; `.planning/PROJECT.md` § Out of Scope |
| Nested plain-class `val` accessor naming | Found informally at v1.2 Phase 24 and noted only as an aside comment inside a differently-scoped test (`FidelityReachProofTest.kt`); no dedicated regression test pins the naming divergence itself | `.planning/PROJECT.md` § Deferred to v2 |
| `class X : Interface<Concrete>` as an applied class-path mixin parent | Refused in the mapper, but no dedicated acceptance/unit test isolating this specific applied-mixin-parent shape was located | `.planning/PROJECT.md` § Deferred to v2; `.planning/FEATURE-PARITY.md` § Extended Fidelity |
| Function-literal-with-receiver DSL ergonomics | An absence of matching Scala 3 syntax, not a Kettle refusal — nothing in source to cite | `.planning/FEATURE-PARITY.md` § JVM Interop Pain Points |
| Kotlin `suspend` function support as a future feature | A roadmap commitment for a not-yet-started future milestone — no code exists yet | `.planning/PROJECT.md` § Active; `.planning/REQUIREMENTS.md` § v2 Requirements, SUSPEND-01 |
| `org.http4k.lens.Path` companion factory construction | A known, tracked runtime defect (`NoSuchMethodError`) with no committed regression test reproducing the failure | `.planning/PROJECT.md` § Active; `.planning/REQUIREMENTS.md` § v2 Requirements, PATHOF-01 |
| JSON body auto-derivation through `http4k-format-jackson`'s non-inline path | Same — a tracked open defect with no committed reproducing test | `.planning/PROJECT.md` § Active; `.planning/REQUIREMENTS.md` § v2 Requirements, JSONCOMPLETION-01 |
| Metals/BSP-visible derived symbols for sbt and Mill | An identified risk awaiting its own future spike — nothing has been measured yet | `.planning/PROJECT.md` § Deferred to v2 |
| A `doctor`/dry-run diagnostic subcommand across delivery layers | Not attempted at all — no code exists | `.planning/PROJECT.md` § Deferred to v2 |
| `.klib` (Kotlin/Native and Multiplatform container format) as an input | A future front-end — no code exists | `.planning/REQUIREMENTS.md` § v2 Requirements, KMP-08 |

## Deferred (explicit, with reasons)

| Item | Why deferred |
|---|---|
| sbt 2.x support | Measured mutually incompatible with sbt 1.x plugin artifacts (different cross-suffix, `_2.12_1.0` vs `_sbt2_3` — `26-SPIKE-VERDICT.md` §2); a v1.4+ candidate only if a future spike shows it cheap, not currently in progress. |
| Real Maven Central / sbt-plugin-registry publication of `kettle-sbt-plugin` | A distribution concern, not a delivery-correctness one — `27-CONTEXT.md`'s explicit deferral. The plugin is fully proven working; it is only published to the project's own local test repository today. |
| Metals/BSP-visible derived symbols (navigate-to-definition into synthetic runtime-backing members), sbt and Mill | Tracked as `METALS-01` (v2). A real, unverified risk that a classpath override may not propagate to each tool's independently-computed BSP export path — needs its own targeted spike, not attempted this milestone. |
| `kettle doctor`/`--dry-run` diagnostic subcommand across delivery layers | Tracked as `DOCTOR-01` (v2). Not attempted this milestone. |
| A true scala-cli-native wrapper (pre-resolve + derive + substitute via a shadow repo or `--jar`/`using` rewriting) | Tracked as `SCALACLI-02` (v2). Would require the shadow-Maven-repo idea TSPIKE-02 measured NO-GO, plus demonstrated user demand; not pursued. |
| BOUNDS-01 (all-interface intersection-bound runtime round trip) | A real Kotlin↔Scala JVM erasure divergence (`erasedGlb` commutativity) plus Kettle's own `JvmErasure` erasing a bounded type parameter to `Object` in forwarders — a genuine architectural finding, not a bug fixable in-milestone. Deferred to v2 by explicit 2026-09-03 decision (v1.1 Phase 15). |
| BOUNDS-02 (f-bounded type parameters, class-level and method-level) | Class-level hits a pre-existing TASTY tag-selection bug (`APPLIEDtpt`/162 vs the semantic `APPLIEDtype`/161); method-level hits the same erasure residual as BOUNDS-01. Both refused with a located diagnostic, deferred to v2 in full (v1.1 Phase 16). |
| Value-class deep cut (generic/nullable/`Any` position, non-primitive underlying type, nested value class, interface-implementing value class, `kotlin.Result`, class-member/property/constructor-param positions) | All refused with a located `FUTURE-05` diagnostic rather than mis-erased. Only the top-level-function, primitive/`String`-underlying case ships (v1.1 Phase 17). |
| `EXTRACT-02`'s `PermittedSubclasses` | Captured during extraction but not yet consumed by any mapping step — real Arrow's Java-8 bytecode carries no such attribute, so nothing in v1.2's own acceptance bar forced consumption. Revisit if a future validation target needs it. |
| Nested-plain-class (non-`data`) `val` accessor-name gap | `Owner$Nested.name()` emitted vs kotlinc's real `getName()` — a frozen shared-mapper/emitter naming choice found at v1.2 Phase 24, confirmed orthogonal to metadata-version skew. Closing it is a future shared-mapper change, not scoped to any current milestone. |
| Default argument values on abstract/interface members; arbitrary-subset default omission via true Scala default-getters | v1.1 Phase 14 shipped concrete-member defaults and a bounded omission set (trailing run + one non-trailing drop) only. Both remain deferred v2+. |
| Unsigned-arithmetic semantics (overflow, unsigned comparison/division) | Only the raw round-trip value ships (v1.1 Phase 17) — a Scala consumer gets the raw bits kotlinc's own unsigned op produced, nothing more. Permanently out of scope as currently framed. |
| Reified generics, coroutines/`suspend`, compiler contracts, `@DslMarker` | No representable Scala 3 shape exists for any of these — reclassified out of scope (not merely deferred) once each was confirmed to have zero runtime/TASTY analog (FUTURE-01/03/08/09). |
| Scala 2 → TASTY generation | A third, still-unstarted generation path (`.class` + Scala 2 pickled metadata, no compiler plugin) — a sequencing choice (Kotlin paths ship first), not a rejection. |

## In progress / not started

*Nothing in progress — v1.3's delivery scope is complete. See "Deferred" above for v2 candidates (`SCALACLI-02`, `METALS-01`, `DOCTOR-01`).*

## Known gaps and limitations found along the way

- **Arrow package-facade overload-matching limitation (frozen `kettle-tasty-emitter`/`kettle-mapper` code).**
  A member whose signature takes (or default-argument-bridges to) a `kotlin.jvm.functions.FunctionN`
  parameter, when reached through a Kotlin package-object facade, hits a genuine runtime-backing
  overload-disambiguation limit in the frozen emitter/mapper code — surfaced first at v1.2 Phase 24
  (`Comparison.kt`'s `sort` family, `Option.catch`/`toOption`, the entire Raise-DSL surface,
  `MemoizedDeepRecursiveFunction`), and reproduced identically by the v1.3 sbt delivery layer against the
  same real Arrow jar (`27-GATE-EVIDENCE.md` §4: `arrow/core/Comparison$package$.sort`,
  `arrow/core/Either$package$.NicheAPI`/`RedundantAPI`, `MemoizedDeepRecursiveFunction$default` all recorded
  as `Kettle: skipped` lines). This is a genuine, located limitation of the shared translation core, not a
  delivery-layer bug — it affects both the Gradle and sbt delivery paths identically, and does not touch any
  construct either path's own acceptance bar requires (`Either`/`Option`/`Ior`/extension-function/variance
  usage all derive and execute correctly). No fix is scheduled; it is confined precisely away from every
  shipped acceptance bar to date.
- **`kettle-sbt-plugin` version drift risk.** `kettle-sbt-plugin/build.sbt`'s `kettleVersion` literal must be
  kept in sync by hand with the root Gradle build's own `version` — there is no automated single source of
  truth across the Gradle/sbt tooling boundary (`27-RESEARCH.md` Pitfall C, noted in `MODULES.md`). Not a bug
  today (both are `0.1.0-SNAPSHOT`), but a real maintenance hazard for a future real release.
- **DELIVER-02's cache-invalidation granularity (v1.2, carried forward).** "A dependency-version bump
  invalidates exactly the right targets" is proven only at Gradle-transform-cache-invalidation granularity,
  never at Zinc per-file incremental-compilation granularity. Non-blocking — the narrower requirement wording
  is satisfied — but worth knowing if you rely on fine-grained incremental rebuilds downstream of a derived
  jar changing.
- **Inner class of a generic outer, on the consumer path (v1.2 Phase 24).** A located skip with Java-interop
  fallback, not a crash — matches the pre-existing IR-plugin path's own limits, not a new consumer-path gap.
