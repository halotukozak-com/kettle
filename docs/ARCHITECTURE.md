# Architecture

How Kettle turns a Kotlin JVM library into TASTY a Scala 3 compiler reads natively — the generation paths,
the shared translation pipeline, caching, and per-build-tool classpath substitution.

See also: [`../README.md`](../README.md) (overview), [`MODULES.md`](MODULES.md) (module-by-module reference),
[`USAGE.md`](USAGE.md) (adoption guide), [`FEATURE_PARITY.md`](FEATURE_PARITY.md) (status table),
[`tasty-version-target.md`](tasty-version-target.md), [`version-configuration.md`](version-configuration.md).

## The problem

A Scala 3 project that depends on a Kotlin JVM library normally sees it through plain Java interop: no case
classes, no exhaustive `match` over sealed hierarchies, no extension-method dot-syntax, `Companion.method()`
instead of `Class.method()`, no named/default arguments. Kettle closes that gap by generating a real
`.tasty` file per class — the same typed-AST serialization format `scalac` itself produces — so a Kotlin
declaration is typechecked as if it had been written in Scala 3.

There is no public, general-purpose TASTY writer to build on; `kettle-tasty-emitter` is a hand-built pickler
written directly against `dotty.tools.tasty`'s format constants (see
[`tasty-version-target.md`](tasty-version-target.md) for exactly which TASTY version and why).

## Modules at a glance

- **`kettle-util`** — shared `Nullable`/`Reason` early-return helpers used across the other modules.
- **`kettle-model`** — the language-neutral `KModule` IR plus the Scala 3 tree model both front ends target.
- **`kettle-mapper`** — pure Kotlin-to-Scala-3 semantic translation over that IR.
- **`kettle-tasty-emitter`** — the hand-built TASTY pickler plus the runtime-backing class-file passes.
- **`kettle-metadata-frontend`** — the consumer-side front end (`@Metadata` + ASM, no kotlinc anywhere).
- **`kettle-compiler-plugin`** — the author-side front end (Kotlin IR, via `IrGenerationExtension`).
- **`kettle-consumer`** — `DerivedJarAssembler` plus the headless `ConsumerMain` CLI every delivery layer
  shells out to.
- **`kettle-consumer-support`** — tool-agnostic jar classification (`KotlinJarClassifier`) and the on-disk
  `DerivedJarCache`.
- **`kettle-gradle-plugin`** — both Gradle plugins: `dev.kettle` (author-side) and `dev.kettle.consumer`
  (consumer-side).
- **`kettle-sbt-plugin`** — the sbt consumer-side delivery layer; built with sbt, not Gradle.
- **`kettle-mill-plugin`** — the Mill consumer-side delivery layer; built with Mill, not Gradle.
- **`kettle-testkit`** — the shared three-tier verification harness; test-only, never shipped.

Per-module responsibilities and dependency rules: [`MODULES.md`](MODULES.md).

## Three generation paths, one shared core

Kettle has three generation paths: two shipped Kotlin paths that differ only in how declarations are read
in the first place, and a third, deferred Scala 2 path that has not been started. Which Kotlin path applies
depends on who controls the Kotlin library's own build:

```mermaid
flowchart TB
    subgraph AS["Author-side path (kettle-compiler-plugin) — v1.0/v1.1"]
        A1["Kotlin source"] --> A2["kotlinc + Kettle compiler plugin\n(IrGenerationExtension, Fir2Ir output)"]
        A2 --> A3["IrModuleExtractor"]
    end
    subgraph CS["Consumer-side path (kettle-metadata-frontend + kettle-consumer) — v1.2+"]
        C1["Already-published plain Kotlin jar\n(.class + @Metadata, no cooperation needed)"] --> C2["MetadataModuleExtractor\n(kotlin-metadata-jvm + ASM, no kotlinc)"]
    end
    A3 --> M["KModule\n(kettle-model IR)"]
    C2 --> M
    M --> MAP["KotlinToScala3Mapper\n(kettle-mapper)"]
    MAP --> TREE["Scala3Tree\n(kettle-model's Scala 3 tree model)"]
    TREE --> EMIT["Scala3TastyEmitter\n(kettle-tasty-emitter)"]
    EMIT --> OUT[".tasty bytes + runtime-backing .class patches"]
```

Both paths feed the **same** `kettle-model` IR, the **same** `kettle-mapper` semantic translation, and the
**same** `kettle-tasty-emitter` pickler. Only the front end — how Kotlin declarations are read in the first
place — differs. This is a deliberate, verified invariant: a differential-equivalence test harness
(`kettle-metadata-frontend`'s test suite) proves the metadata front end reconstructs a
`KModule` structurally equal to what the IR front end produces for the same source, so every fidelity fix
made once in `kettle-mapper`/`kettle-tasty-emitter` benefits both paths.

### Path 1 — author-side (`kettle-compiler-plugin`, shipped v1.0/v1.1)

For a Kotlin library whose own build applies Kettle. `KettleIrGenerationExtension` hooks
`IrGenerationExtension.generate`, which the Kotlin compiler calls once per module, **after Fir2Ir and before
any JVM lowering** — the reason top-level functions/properties are still visible directly on `IrFile`
rather than already folded into a synthetic `FooKt` facade class (see `KettleIrGenerationExtension.kt`'s own
KDoc). `IrModuleExtractor` reads the IR directly and produces a `KModule`.

Delivery has two halves, split across the bytecode boundary (`kettle-gradle-plugin`'s `KettleGradlePlugin`):

1. **During compilation** — the compiler plugin (applied via Kotlin's `KotlinCompilerPluginSupportPlugin`
   SPI, referenced only by Maven coordinate, never as a project dependency) writes `<Root>.tasty` files
   alongside the classes kotlinc is producing, and authors the extra class files kotlinc never emits on its
   own (a plain object's `Solo$.class`, a file facade's `Tops$package.class`).
2. **After compilation** — a `kettleAttachTasty<Compilation>` `JavaExec` task runs
   `TastyAttributionPass` (out-of-process, so `tasty-core`/`dotty.tools.tasty` never lands on the consumer's
   own buildscript classpath) over the same output directory, patching the class files kotlinc *did* write
   with the `TASTY`/`Scala` class-file attributes scalac's TASTY loader looks for. Without this step scalac
   3.3.8 silently ignores every `.tasty` file — no error, it is just never opened.

### Path 2 — consumer-side (`kettle-metadata-frontend` + `kettle-consumer`, shipped v1.2)

For an already-published, plain Kotlin jar the consumer does not control and the author never ran Kettle
against — real published `io.arrow-kt:arrow-core`, for instance. `MetadataModuleExtractor` reads the jar's
`@Metadata` annotations (via JetBrains' own `kotlin-metadata-jvm` library) plus raw `.class` bytecode (via
ASM, for JVM-level facts `@Metadata` alone omits: erased descriptors, mangled default-argument method names,
`PermittedSubclasses`) and reconstructs the same `KModule` shape the IR path would have produced. **No
kotlinc dependency anywhere** — `kettle-metadata-frontend`'s own `checkFrontendPurity` Gradle task fails the
build if a Kotlin-compiler, dotc, or Scala artifact ever resolves onto any of its four classpaths.

`kettle-consumer`'s `DerivedJarAssembler` (invoked via the headless `ConsumerMain` CLI,
`ConsumerMain <plainJar> <outJar> [classpathRoot...]`) orchestrates the whole path for one jar:

1. **Copy-first** — explodes the input jar into a fresh, Kettle-owned work directory. Mandatory: a resolved
   dependency-manager artifact (a Coursier/Ivy cache entry, a Gradle module cache entry) is a shared,
   immutable file; patching it in place would corrupt every other consumer of that same cached artifact.
2. Extract → map → emit, exactly as path 1 does, over the copy.
3. Run the *same* `RuntimeBackingPass`/`TastyAttributionPass` used by the author-side path, patching the
   copied `.class` files.
4. Re-jar deterministically (sorted entry names, `ZipEntry.time = 0`) so byte-identical input always
   produces a byte-identical derived jar — load-bearing for content-hash caching (below).

`DerivedJarAssembler` also handles signed-jar hygiene (a signed jar's signature is invalidated by patching
its class files, so signature entries are stripped rather than left dangling-invalid) and multi-release-jar
support (`META-INF/versions/N/` versioned class copies are patched too, not just the base entries).

Because this path never has compiler cooperation, every construct it cannot represent is a **located
skip-with-warning**, never a silent drop and never a hard failure of the whole derivation — `DerivedJar`
carries `skipped`, `frontEndDiagnostics`, and `mapperUnsupported` lists a caller must inspect. This is the
same "refuse more, ship less" discipline the author-side path applies to genuinely unrepresentable Kotlin
constructs (`UnsupportedFeature`, reported through the compiler's own `MessageCollector` as a `WARNING`,
never escalated to an error — a diagnosable gap must never fail the user's own Kotlin build).

### Path 3 — Scala 2 → TASTY (deferred, not started)

A third generation path — reading an already-compiled **Scala 2** library from its `.class` files plus
Scala 2's own pickled metadata, with no compiler plugin involved, and emitting TASTY through the same
`kettle-mapper`/`kettle-tasty-emitter` core — is part of Kettle's intended scope but has not been started.
The sequencing was deliberate: the Kotlin paths ship first because a Kotlin compiler plugin has full
compiler access and was the faster route to proving the emission core. Nothing in the shared pipeline
assumes a Kotlin-only front end; adding this path means adding a third extractor that produces a `KModule`,
not changing anything downstream of it.

## The shared pipeline in detail

| Stage | Module | Input | Output |
|---|---|---|---|
| Extraction | `kettle-compiler-plugin` (`IrModuleExtractor`) or `kettle-metadata-frontend` (`MetadataModuleExtractor`) | Kotlin IR, or `.class` + `@Metadata` | `KModule` (`kettle-model`) |
| Mapping | `kettle-mapper` (`KotlinToScala3Mapper`) | `KModule` | Scala 3 tree model (`kettle-model`'s `Scala3Tree.kt`) + `UnsupportedFeature` list |
| Emission | `kettle-tasty-emitter` (`Scala3TastyEmitter`) | Scala 3 tree model | `.tasty` bytes on disk |
| Runtime backing | `kettle-tasty-emitter` (`RuntimeBackingPass` / `TastyAttributionPass`, `classfile/*RuntimeBacking.kt`) | the same `.class` files kotlinc/the derived-jar copy already has | patched `.class` bytes (TASTY attribute attached; synthetic forwarders for case-class accessors, operator aliases, module facades, etc.) |

Two structural facts worth calling out because they explain a lot of the source layout:

- **Method bodies are never translated.** Kettle emits a body-less `DEFDEF` for ordinary methods — TASTY
  drives the caller's *typechecking*, but real execution dispatches to kotlinc's own already-correct
  compiled bytecode at runtime (`kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt`'s
  `Scala3DefDef` KDoc). There is no expression/statement IR-to-TASTY translator, and none is planned; this
  is a deliberate scope decision from v1.0 (BODY-01), not a placeholder.
- **"Runtime backing" is a second, separate pass from TASTY emission.** TASTY only affects what `scalac`
  *sees at compile time*. A Scala 3 case-class `copy()`/`unapply`, a module's `MODULE$` field, an operator
  alias (`+` calling through to `plus`) — every one of these needs a real, callable JVM member that kotlinc
  itself never generates, because kotlinc had no reason to produce Scala's shapes. `RuntimeBackingPass`
  patches those in directly, driven by a `RuntimeBackingSpec` computed from the same mapped model.

## Caching (`DerivedJarCache`)

`kettle-consumer-support`'s `DerivedJarCache` is a keyed, content-hash-addressed on-disk cache:

```
(jarContentHash, kettleVersion, scalaVersion) → derivedJarPath
```

- `jarContentHash` is the SHA-256 of the *original* (un-derived) jar's full bytes.
- Entries live at `<cacheRoot>/<hash>-<kettleVersion>-<scalaVersion>.jar`.
- Writes are temp-file-then-`ATOMIC_MOVE`, so a crash mid-write can never leave a file `lookup()` would
  treat as a hit.
- Default root: `<user.home>/.kettle/consumer-cache`, overridable by the caller (each build-tool
  integration exposes its own override — see `USAGE.md`).

The sbt and Mill delivery layers both use this cache. The Gradle consumer path does **not**: Gradle's own
`@CacheableTransform` + `PathSensitivity.NONE` + `@Input`-annotated `kettleVersion`/`scalaVersion`
parameters already give an equivalent, better-integrated cache keyed on the identical three axes, and there
was no duplicate cache-key logic in the Gradle transform to extract. Mill layers its own task cache on top:
a derived entry is a `.dest`-rooted `PathRef`, so a second consecutive Mill build short-circuits one level
above `DerivedJarCache`'s own per-artifact hit.

`kettle-consumer-support` also holds `KotlinJarClassifier` — the jar-classification logic (below) — shared
by every delivery layer.

## Classpath substitution, per build tool

Every delivery layer is a thin, tool-native adapter in front of the same `kettle-consumer` headless CLI
contract (`ConsumerMain <plainJar> <outJar> [classpathRoot...]`), invoked **out-of-process** in every case —
never in-process — so `kettle-consumer`'s own tool dependencies (ASM, `kotlin-metadata-jvm`) never leak onto
the host build's classpath or a neighboring plugin's classpath.

### Classification (shared, `KotlinJarClassifier`)

Before anything is derived, every jar on a substitution-eligible classpath is classified:

1. **`isKotlinRuntimeJar`** — a three-signal denylist (filename prefix, e.g. `kotlin-stdlib*`; a
   `Kotlin-Runtime-Component:` manifest line; a `META-INF/kotlin-stdlib*.kotlin_module` entry). Kotlin
   runtime jars (stdlib and friends) *do* carry `@Metadata` and *are* multi-release jars, so without this
   check running first they would be wrongly sent through derivation. Matched jars pass through byte-
   unchanged — Scala consumes them as ordinary Java interop (`kotlin.jvm.internal.Intrinsics`, etc.).
2. **`carriesKotlinMetadata`** — a jar with no `@Metadata`-referencing `.class` entry has nothing to derive
   (a plain Java library, or `scala3-library_3`/`scala-library` incidentally on the same classpath); passed
   through unchanged.
3. Anything else is sent to `ConsumerMain` for derivation, and the result substitutes the original entry.

### Gradle (`kettle-gradle-plugin`, `dev.kettle.consumer` plugin — shipped v1.2)

An **artifact transform** (`KettleDerivedJarTransform`, `@CacheableTransform`), registered against a
dedicated `dev.kettle.derived` boolean attribute — deliberately not a same-value `jar`→`jar` `artifactType`
self-transform, which Gradle's variant selection was measured to never fire for (it always prefers the
zero-length untransformed match when requested/natural attribute values are identical). `dev.kettle.consumer`
requests `dev.kettle.derived = true` on **both** `compileClasspath` and `runtimeClasspath` independently —
each `Configuration` has its own requested-attribute set; one does not propagate to the other, so both must
be wired explicitly. The transform shells out to `ConsumerMain` via Gradle's `ExecOperations` (`javaexec`),
never in-process.

### sbt (`kettle-sbt-plugin`, `KettlePlugin`/`KettleClasspathOverride` — shipped v1.3)

An `AutoPlugin` (`trigger = allRequirements`, so one `addSbtPlugin(...)` line is the entire consumer-side
setup). Isolation uses a **hidden Ivy configuration** — `config("kettle-tool").hide` — that nothing on
`Compile`/`Runtime` extends; `dev.kettle:kettle-consumer` resolves only into that hidden scope. Derivation
runs via `sbt.Fork.java`, a genuine subprocess invocation of `ConsumerMain`, never sbt's in-process `run`-task
sandbox (which shares the sbt session's own JVM and would leak the tool dependencies right back in).

The measured, load-bearing detail: the *correct* override point is `config / managedClasspath`, not
`config / dependencyClasspath`. The first override attempt (overriding `dependencyClasspath`) loaded without
a cyclic-reference error and correctly fed `compile` — but `sbt run`'s forked-JVM classpath is built from a
*different* task pair (`fullClasspathAsJars` → `dependencyClasspathAsJars`) that reads
`externalDependencyClasspath`/`managedClasspath` directly, bypassing `dependencyClasspath` entirely. A real
`sbt run` failed with `NoClassDefFoundError` against the still-unsubstituted plain jar even though the
preceding `compile` in the same invocation had already substituted correctly. Overriding `managedClasspath`
instead — the common input both task chains are built from — fixed `compile`, `run`, and `test` with one
non-cyclic override point.

sbt 1.x only — see "Scope locks" below.

### Mill (`kettle-mill-plugin`, `KettleModule`/`KettleClasspathOverride` — shipped v1.3)

A `ScalaModule` mixin trait. `KettleModule` overrides both `compileClasspath` and `runClasspath` — Mill
resolves those independently, the same both-scopes lesson the Gradle and sbt layers each learned. Each
resolved entry is classified, looked up in `DerivedJarCache`, and on a miss derived by an out-of-process
fork of `ConsumerMain` — a genuine subprocess, which matters here because Mill runs a persistent daemon that
would otherwise share its JVM. Derived entries are returned as `.dest`-rooted `PathRef`s, so Mill's own task
cache makes a repeat build a no-op. Targets Mill 1.0.6; a Mill plugin carries one cross-suffix per Mill
major line (`_mill1`), notably simpler than sbt's per-minor `_2.12_1.0` convention.

### scala-cli — redirect only, by architecture

scala-cli exposes **no post-resolution extension point of any kind**, so there is no place between
dependency resolution and compilation for a delivery layer to hook — the exact point every other layer uses.
Kettle ships no scala-cli plugin and will not. The supported answer is `scala-cli export --sbt` (or
`export --mill`) followed by the corresponding plugin above. Both redirects are exercised end to end on
every test run by real harnesses (`ScalaCliExportSbtTest`, `ScalaCliExportMillTest`), each driving a real
export, a real sbt/Mill compile, and a real forked-JVM run against a TASTY-only Kotlin construct. The exact
per-export edits are in [`USAGE.md`](USAGE.md).

### Anti-patterns measured and avoided

Two mistakes were made once (Gradle, v1.2) and are now avoided by construction in every later delivery
layer:

1. **Wiring only one classpath scope.** A Kotlin dependency is typically needed on both `compileClasspath`/
   `Compile` (typechecking) and `runtimeClasspath`/`Runtime` (execution); each build tool tracks these as
   genuinely independent resolution graphs, so a substitution mechanism wired to only one silently leaves
   the other serving the original, un-derived jar.
2. **Deriving via an in-process shortcut.** Any build-tool mechanism that runs `ConsumerMain`'s logic inside
   the host build's own JVM (a same-JVM library call, or a task-runner sandbox that still shares the host
   classloader) reintroduces the exact tool-dependency leak out-of-process invocation exists to prevent.
   Every shipped delivery layer's test suite includes a hostile-neighboring-plugin negative control proving
   this holds even against an adversarial classpath.

## Scope locks

Two build-tool-specific facts shape every delivery layer:

- **sbt 1.x and sbt 2.x plugin artifacts are mutually incompatible** — a real published sbt-1.x plugin
  (cross-suffixed `_2.12_1.0`) fails to resolve under a real sbt 2.x consumer, which requests a different
  cross-suffix (`_sbt2_3`) entirely. Kettle targets **sbt 1.x only**; sbt 2.x is an explicit, unscoped
  candidate for a later milestone.
- **A single "GAV-identical shadow Maven repository" substitution mechanism — publishing the derived jar
  under the exact same `group:artifact:version` as the original, so one mechanism could in principle serve
  sbt/Mill/scala-cli identically — is a NO-GO.** A real scratch probe against sbt showed it wins on
  a clean, cold cache, but coursier's per-coordinate caching means a warm cache (the realistic case for any
  repeat build) keeps resolving the *original* jar even after the shadow repo is added, and coursier's
  checksum verification hard-fails outright if the shadow jar's checksum doesn't match the original's
  published one. Every delivery layer therefore implements its own classpath-task/target override
  (Gradle's artifact transform, sbt's `managedClasspath` override, Mill's `PathRef`-returning task
  override) rather than sharing one substitution mechanism.

## Version matrix

Kettle's own toolchain and Scala 3 test-matrix versions are configurable Gradle properties, not hardcoded —
see [`version-configuration.md`](version-configuration.md) for the full mechanism and override flags, and
[`tasty-version-target.md`](tasty-version-target.md) for which TASTY version is emitted and why (28.3-0, the
version stamped by Scala 3.3.8, chosen to maximize downstream `scalac` compatibility via TASTY's
backward-compatible minor-version scheme).
