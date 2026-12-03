# Modules

Full inventory of every module currently in the repository — `ls -d kettle-*/` is the authoritative list;
this document is generated against that, not the other way around. See [`architecture.md`](architecture.md)
for how these modules compose into the three generation paths and four delivery layers, and
[`usage.md`](../guide/usage.md) for how a consumer actually applies them.

**Current modules (15):** `kettle-util`, `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`,
`kettle-metadata-frontend`, `kettle-compiler-plugin`, `kettle-consumer`, `kettle-consumer-support`,
`kettle-gradle-plugin`, `kettle-testkit`, `kettle-runtime`, `kettle-runtime-reflect`, `kettle-coroutines-runtime`,
`kettle-sbt-plugin`, `kettle-mill-plugin`.

**Gradle-built:** the first thirteen are declared in `settings.gradle.kts`'s `include(...)` and build via
`./gradlew`. **`kettle-sbt-plugin` and `kettle-mill-plugin` are deliberately excluded from that list** —
each is built and published only with its own build tool's native launcher (see their sections below for
why).

---

## `kettle-util`

**Responsibility:** the shared `Nullable`/`Reason` utility types — the `assume`/`assumeNotNull`/`abort`
early-return helpers (`src/main/kotlin/halotukozak/kettle/util/Nullable.kt`,
`src/main/kotlin/halotukozak/kettle/util/Reason.kt`) the rest of the codebase uses to give up on one declaration
with a reason instead of taking a whole run down.

**Dependency rule:** zero project-internal dependencies. Consumed as
`implementation(project(":kettle-util"))` by `kettle-mapper`, `kettle-tasty-emitter`,
`kettle-metadata-frontend`, `kettle-compiler-plugin`, and `kettle-consumer`.

## `kettle-model`

**Responsibility:** the language-neutral intermediate representation (`KModule`, `KClassDecl`,
`KFunctionDecl`, etc. — `src/main/kotlin/halotukozak/kettle/model/intermediate/KotlinDecls.kt`) plus the Scala 3 tree
model both emission and both extraction front-ends target (`src/main/kotlin/halotukozak/kettle/model/scala3/Scala3Tree.kt`).
Also owns `UnsupportedFeature`/`UnsupportedConstruct` (the shared "skip with a located diagnostic, never
silently" vocabulary) and `KettlePluginCoordinates` (the Maven coordinates every other module references by
string rather than project dependency, so a real consumer's own dependency graph never sees a transitive
build-tool-plugin edge).

**Dependency rule:** zero compiler/Scala dependencies, enforced by `./gradlew :kettle-model:checkModelPurity`
— a task that scans `compileClasspath`/`runtimeClasspath`/`testCompileClasspath`/`testRuntimeClasspath` for
any artifact matching a denylist (`kotlin-compiler`, `scala3-`, `scala-library`, `tasty-`, plus
`kotlin-metadata`/`asm`/`kctfork`, a tripwire against `kettle-model` ever learning to read `@Metadata` or
bytecode itself, which is `kettle-metadata-frontend`'s job alone). This is the seam between "reading Kotlin"
and "writing TASTy" — both front ends, and the pickler, depend on it; it depends on nothing project-internal.

## `kettle-mapper`

**Responsibility:** pure Kotlin-to-Scala-3 semantic translation over `kettle-model` — `KotlinToScala3Mapper`
plus focused synthesis helpers (`CaseClassSynthesis`, `EnumSynthesis`, `SealedHierarchySynthesis`,
`Scala3TypeMapping`, `JvmErasure`). Turns a `KModule` into the Scala 3 tree model plus an `UnsupportedFeature`
list for anything it cannot represent. This is where every "what Scala 3 shape does this Kotlin construct
become" decision lives, and it is shared unchanged by both front ends — a fidelity fix made once here
benefits the author-side and consumer-side paths simultaneously.

**Dependency rule:** depends only on `kettle-model` (`api`, since its public surface returns
`halotukozak.kettle.model.scala3` types). No knowledge of how the `KModule` it receives was produced.

## `kettle-tasty-emitter`

**Responsibility:** the TASTy writer (`Scala3TastyEmitter`, and the low-level pickler in `pickle/*` —
`ClassPickler`, `NameTableWriter`, `Scala3TreePickler`, `TastyFileWriter`, `TastyVersionTarget`) built
directly against `tasty-core`'s buffer/tag/hash primitives — there is no public general-purpose TASTy writer
to build on, so this is a hand-built pickler, not a wrapper around one. Also owns **runtime backing**
(`classfile/*RuntimeBacking.kt`, `RuntimeBackingPass`, `TastyAttributionPass`): patching the `.class` files
kotlinc already produced with the class-file attributes and synthetic forwarders (case-class accessors,
operator aliases, module/companion facades, default-argument forwarders) a Scala 3 caller needs at the JVM
level, since TASTy alone only affects what `scalac` sees at compile time. `TastyAttributionMain` is the
headless out-of-process entry point `kettle-gradle-plugin`'s author-side path shells out to.

**Dependency rule:** `implementation(project(":kettle-model"))` plus `tasty-core`, `tasty-query` (stdlib
symbol lookup for the emitter itself), and ASM (`ClassFileEditor` only). Test-only dependencies on
`kettle-mapper`/`kettle-metadata-frontend`/`kettle-testkit` exist so its own acceptance tests can drive a real
mapped model — never a production dependency in that direction (this module is downstream of the mapper and
front ends in the real pipeline, never upstream of them).

## `kettle-compiler-plugin`

**Responsibility:** the author-side front end. `KettlePluginRegistrar`/`KettleCommandLineProcessor` implement
Kotlin's `CompilerPluginRegistrar`/`CommandLineProcessor` SPI (both `@ExperimentalCompilerApi`);
`KettleIrGenerationExtension` hooks `IrGenerationExtension.generate` (fires once per module, after Fir2Ir,
before JVM lowering); `IrModuleExtractor` reads the raw Kotlin IR into a `KModule`; `KettleTastyPipeline` is
the map-and-emit orchestration linking extraction to `kettle-mapper`/`kettle-tasty-emitter` inside the
running Kotlin compiler process. This module is applied to a Kotlin build via `kettle-gradle-plugin`'s
`com.halotukozak.kettle` plugin — it is never a project dependency of a consumer, only a Maven-coordinate SPI artifact
Kotlin's own subplugin mechanism loads.

**Dependency rule:** `kotlin-compiler` is `compileOnly` (SPI only — must not leak transitively, enforced the
same way `kettle-model`'s purity check is, informally, by never adding it as `implementation`).
`implementation` on `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`.

## `kettle-metadata-frontend`

**Responsibility:** the consumer-side front end — reads an already-compiled Kotlin jar's `@Metadata`
annotations (via JetBrains' `kotlin-metadata-jvm`) plus raw bytecode (via ASM, for JVM-level facts
`@Metadata` omits: erased descriptors, mangled default-argument/value-class forwarder names,
`PermittedSubclasses`) and reconstructs the same `KModule` shape `IrModuleExtractor` would, for the same
source. Key classes: `MetadataModuleExtractor` (entry point, mirrors `IrModuleExtractor` function-for-
function), `MetadataClassExtractor`/`MetadataMemberExtractor`/`MetadataTypeMapperImpl`, `AsmClassFacts`/
`JvmSignatureFacts` (the ASM half), `ClasspathIndex` (classifier resolution across a jar plus its
transitive classpath roots), `MetadataReader`/`MetadataReaderCeiling` (version-skew tolerance —
`readLenient`/`readStrict`), `MetadataDiagnostics` (the located-refusal vocabulary this front end emits).

**Dependency rule:** `implementation` on `kettle-model`, `kotlin-metadata-jvm`, ASM (`asm` + `asm-tree`).
**No kotlinc dependency of any kind** — enforced by its own `checkFrontendPurity` task, a denylist scan
(`kotlin-compiler`, `scala3-`, `dotty`, `kctfork`, etc.) across all four classpaths. Note this denylist
deliberately does *not* forbid `asm`/`kotlin-metadata` (unlike `kettle-model`'s) — those are this module's own
legitimate, load-bearing dependencies.

## `kettle-consumer`

**Responsibility:** the production home of the derived-jar assembler for the consumer-side path.
`DerivedJarAssembler` orchestrates one plain jar end to end: copy-first into a Kettle-owned work directory
(never patching a shared dependency-cache artifact in place), extract via `kettle-metadata-frontend`, map via
the unchanged `kettle-mapper`, emit via the unchanged `kettle-tasty-emitter`, run the unchanged
`RuntimeBackingPass`/`TastyAttributionPass` over the copy, then deterministically re-jar (sorted entry
names, zeroed timestamps — byte-identical input always produces a byte-identical output, load-bearing for
content-hash caching). `MultiReleaseJarSupport` and `SignedJarHygiene` handle MRJAR versioned-copy patching
and signed-jar-signature stripping respectively. `ConsumerMain` is the headless CLI entry point every
delivery layer shells out to: `ConsumerMain <plainJar> <outJar> [classpathRoot...]`.

**Dependency rule:** `implementation` on `kettle-metadata-frontend`, `kettle-mapper`, `kettle-tasty-emitter` —
**never** on `kettle-testkit` (that would invert the real dependency direction; `kettle-testkit`'s own tests
depend on `kettle-consumer`, not the reverse).

## `kettle-consumer-support`

**Responsibility:** the shared, tool-agnostic support library every consumer-side delivery layer reuses
rather than reimplementing per build tool. Two pieces:

- `KotlinJarClassifier` — `carriesKotlinMetadata(File)` / `isKotlinRuntimeJar(File)`, a verbatim hoist of
  what previously lived, duplicated risk included, inside `kettle-gradle-plugin`'s transform.
- `DerivedJarCache` — the on-disk `(jarContentHash, kettleVersion, scalaVersion) → derivedJarPath` cache
  format, for build tools that lack their own native content-hash task cache (sbt 1.x and 2.x today; scala-cli
  potentially later). The Gradle delivery layer does **not** use this — it keeps its own, already-superior
  `@CacheableTransform`-based cache; there was no extractable duplicate cache-key logic to replace there.

**Dependency rule:** pure `java.util.zip`/`java.nio.file`/`java.security` code — **zero project-internal
dependencies and zero build-tool API dependencies**, enforced by its own `checkConsumerSupportPurity` task (a
denylist of Gradle-API artifact-name prefixes). This is the one module explicitly designed to be resolvable
from a non-Gradle build (sbt today; Mill/scala-cli as those land) — its purity guard is the tripwire for that
promise, not `kettle-model`'s (which forbids Kotlin-compiler/Scala artifacts, a different concern).

## `kettle-gradle-plugin`

**Responsibility:** all Gradle-specific wiring, for both delivery paths, as **two separate Gradle plugins in
one module**:

- **`com.halotukozak.kettle`** (`KettleGradlePlugin`, implements `KotlinCompilerPluginSupportPlugin`) — the author-side
  path. Applies the compiler-plugin SPI artifact to every JVM Kotlin compilation, and registers the
  post-compile `kettleAttachTasty<Compilation>` task that runs `TastyAttributionMain` out-of-process.
- **`com.halotukozak.kettle.consumer`** (`KettleConsumerGradlePlugin`) — the consumer-side path. A plain `Plugin<Project>`
  (not a Kotlin-compiler-plugin-support plugin — it applies to Scala-only projects with no Kotlin plugin
  present at all), registering `KettleDerivedJarTransform` (a `@CacheableTransform` artifact transform)
  against a dedicated `halotukozak.kettle.derived` attribute on both `compileClasspath` and `runtimeClasspath`
  independently. If no `scala` plugin is ever applied, this plugin is inert by design (the attribute schema
  is registered but nothing ever requests it), not an error.

**Dependency rule:** `implementation` on `kettle-consumer-support` (classification + cache-key delegation);
references `kettle-compiler-plugin`/`kettle-consumer`/`kettle-tasty-emitter`/`kettle-mapper` by
**Maven coordinate only, never as a project dependency** — the whole point of the split is that a real
consumer's own build never transitively resolves those internals. `kotlin-gradle-plugin-api` is
`compileOnly`, for the same reason `com.halotukozak.kettle.consumer` must stay usable with no Kotlin plugin applied at
all (referencing `KettleGradlePlugin`'s class from `KettleConsumerGradlePlugin` would force-load
`kotlin-gradle-plugin-api` classes and throw `NoClassDefFoundError` on a Scala-only consumer — this is
why the two plugin classes read a shared version-properties resource independently rather than one
referencing the other).

## `kettle-testkit`

**Responsibility:** the shared three-tier verification harness used by every other module's own test suite
— never shipped to a consumer. `TastyInspector` (wraps `tasty-query`'s `Context` for structural/semantic
TASTy read-back facts — Tier 1/2), `ScalaOracle` (loads a real, isolated Scala 3 compiler in its own
`URLClassLoader` to compile-and-execute a hand-written Scala 3 consumer against emitted output — Tier 3, real
compiler round trip), plus fixture helpers (`ScalaFixtures`, `ConsumerFixtures`, `ConsumerJarOracle`,
`ClassFileFacts`, `ScalaInterop`, `ScalaVersions`).

**Verification tiers:**

1. **Tier 1/2, structural and semantic read-back.** `TastyInspector` wraps `tasty-query`'s `Context` over arbitrary
   classpath entries and exposes TASTy-only facts (case-class flag, sealed-hierarchy parent linkage, declared
   members). `TastyQueryReadBackTest` proves emitted TASTy loads and reads back correctly as a real semantic model,
   not just opaque bytes.
2. **Tier 3, real-compiler round trip.** `ScalaOracle` compiles a hand-written Scala 3 consumer against emitted TASTy
   output and executes it, asserting the actual runtime value. `RealCompilerRoundTripTest` exercises the happy path
   plus two negative cases (a type error and a lost sealed-exhaustivity warning under `-Werror`).

`ScalaOracle` loads the Scala 3 compiler in an isolated `URLClassLoader`, so the version under test is exactly the one
selected by `-PscalaTestVersion` and is unaffected by `tasty-query`'s own transitive Scala 3 library.

Every feature is held to the same bar: real Kotlin/jar input, the real Kettle mechanism, real `scalac`, real JVM
execution, never typecheck-only success.

**Dependency rule:** used (test-scope) by every other module; itself has no production consumers. Not
published, not shipped.

## `kettle-runtime`

**Responsibility:** the Scala-side bridge a Scala caller needs to actually invoke a Kettle-derived Kotlin
`suspend fun`. A derived suspend member compiles to the real post-CPS-lowering JVM shape (`Continuation[T]`
as a trailing parameter, `T | CoroutineSuspended` as the return), which a plain Scala call site cannot
satisfy directly. `suspend[T, R]` builds the `kotlin.jvm.functions.Function2` a real Kotlin suspend-lambda
parameter expects (e.g. `FlowKt.onEach`'s `action`), and `FutureContinuation` completes a
`scala.concurrent.Future` from a suspend call's `Continuation`, either synchronously or via a later
`resumeWith`. Production Scala sources; Kotlin is applied only to compile the module's own tests.

**Dependency rule:** no project-internal dependencies — a small, standalone Scala library. Depended on by
`kettle-coroutines-runtime` and by any consumer that calls a derived `suspend fun` directly.

## `kettle-runtime-reflect`

**Responsibility:** `KTypeOf[T]`, a Scala 3 macro-derived given whose `value` is the `kotlin.reflect.KType` that
kotlinc's `typeOf<T>()` would produce for the same type. It is a separate, opt-in artifact so a consumer that only
calls derived `suspend` functions does not take the macro on. Production Scala sources; Kotlin is applied only to
compile the module's own tests.

**Dependency rule:** no project-internal dependencies, only `kotlin-stdlib`.

## `kettle-coroutines-runtime`

**Responsibility:** full `kotlinx-coroutines-core` primitive support for a Scala caller — real `Job`,
`CoroutineScope`, `Deferred`, `Dispatchers`, a reverse-CPS bridge for `launch`/`async`, and real
`Flow`/`FlowCollector` construction and collection, including parent-cancels-child cancellation semantics.
Built on `kettle-runtime`'s `suspend`/`FutureContinuation` primitives. Production Scala sources; Kotlin is
applied only to compile the module's own tests.

**Dependency rule:** depends on `kettle-runtime`. No other project-internal dependencies.

## `kettle-sbt-plugin`

**Responsibility:** the sbt consumer-side delivery layer, the sbt analogue of
`kettle-gradle-plugin`'s `com.halotukozak.kettle.consumer`. `KettlePlugin` is an `AutoPlugin`
(`trigger = allRequirements` — one `addSbtPlugin(...)` line is the entire setup) that resolves
`com.halotukozak:kettle-consumer` into a **hidden Ivy configuration** (`config("kettle-tool").hide`) nothing on
`Compile`/`Runtime` extends, and overrides `Compile`/`Runtime`'s `managedClasspath` (the measured-correct
override point — see `architecture.md`) via `KettleClasspathOverride`, which classifies (via
`kettle-consumer-support`'s `KotlinJarClassifier`), checks the cache (`DerivedJarCache`), and on a miss
derives via a genuine `sbt.Fork.java` subprocess invocation of `ConsumerMain`.

**Dependency rule:** a **real, genuine compile dependency on `kettle-consumer-support`** (its classifier/cache
calls are in-process — that module is designed to be safe for exactly this). `com.halotukozak:kettle-consumer` is
deliberately **absent** as a build dependency of this plugin itself — it exists only as a `ModuleID` string
value inside a setting, resolved lazily by the *consumer's own* `update` task into the hidden config, so it
never reaches this plugin's own meta-build classpath.

**Not in `settings.gradle.kts`.** This is deliberate, not an oversight: an sbt plugin publishes under sbt's
own Ivy cross-version convention (a `_2.12_1.0`-style suffix — sbt 1.x plugins compile against Scala 2.12
regardless of the *consumer* project's own Scala version — and `_sbt2_3` for sbt 2.x, which compiles plugins
against Scala 3), which has no Gradle-buildable equivalent. It is built and published only with the real `sbt` launcher
(`kettle-sbt-plugin/build.sbt`'s own `publish`/`publishTo`), currently to the same local
`build/kettle-test-repo` the Gradle modules publish into — **not yet to Maven Central or an sbt plugin
registry** (an explicitly deferred distribution concern, not a delivery-correctness gap — see
`feature-parity.md`). The snapshot version in `build.sbt` is a hand-maintained literal kept in sync with the root
Gradle build's own `version` (a release replaces it with `-DreleaseVersion`) — there is no automated single
source of truth across the Gradle/sbt boundary today.

## `kettle-mill-plugin`

**Responsibility:** the Mill consumer-side delivery layer, the Mill analogue of `kettle-gradle-plugin`'s
`com.halotukozak.kettle.consumer`. `KettleModule` is a `ScalaModule` mixin trait overriding both `compileClasspath` and
`runClasspath` — Mill resolves those independently, so both must be wired. `KettleClasspathOverride`
classifies each resolved entry (via `kettle-consumer-support`'s `KotlinJarClassifier`), checks the
`DerivedJarCache`, and on a miss derives via an out-of-process invocation of `ConsumerMain` — a genuine
fork, which holds even across Mill's persistent daemon. Every derived entry is returned as a `.dest`-rooted
`PathRef`, so Mill's own task cache makes a second consecutive build a no-op one layer above
`DerivedJarCache`'s own per-artifact hit.

**Dependency rule:** a real compile dependency on `kettle-consumer-support` (its classifier/cache calls run
in-process — that module is designed to be safe for exactly this). `com.halotukozak:kettle-consumer` is a
coordinate resolved at derivation time, never a build dependency of the plugin itself.

**Not in `settings.gradle.kts`.** This repo's Gradle build has no Scala-compilation support, and a Mill
plugin publishes under Mill's own cross-version convention — one suffix per Mill major line
(`platformSuffix = "_mill1"`) plus the Scala binary suffix, so the published artifact is
`kettle-mill-plugin_mill1_3`. It is built and published only with a real self-bootstrapped Mill 1.1.10
launcher (`kettle-mill-plugin/build.mill`), currently into the same local `build/kettle-test-repo` the
Gradle modules publish to — **not yet to Maven Central or any public registry** (a distribution gap, not a
delivery-correctness one — see `feature-parity.md`). `snapshotVersion` in `build.mill` is a hand-maintained
literal kept in sync with the root Gradle build's own `version` (a release replaces it with
`-DreleaseVersion`); there is no automated single source of truth across the Gradle/Mill boundary.

The published coordinates of every module and both plugins are listed in [`publishing.md`](publishing.md).

**Not yet added (planned or explicitly out of scope):**

- **A scala-cli plugin/wrapper** — not planned. scala-cli exposes no post-resolution extension point at all,
  so there is nothing for an automatic integration to hook. The shipped answer is the documented
  `scala-cli export --sbt|--mill` redirect (see [`usage.md`](../guide/usage.md) and
  [`architecture.md`](architecture.md)), not a new module.
