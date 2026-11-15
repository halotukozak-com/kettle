# How Kettle works

How Kettle turns a Kotlin JVM library into TASTY that a Scala 3 compiler reads natively: the problem, the modules
and the generation paths.

The internals of the shared pipeline, caching and classpath substitution are in
[`../contributing/architecture.md`](../contributing/architecture.md).

See also: [`../../README.md`](../../README.md) (overview), [`modules.md`](../contributing/modules.md) (module-by-module reference),
[`usage.md`](usage.md) (adoption guide), [`feature-parity.md`](feature-parity.md) (status table),
[`tasty-version-target.md`](../contributing/tasty-version-target.md), [`version-configuration.md`](../contributing/version-configuration.md).

## The problem

A Scala 3 project that depends on a Kotlin JVM library normally sees it through plain Java interop. It gets no case
classes, no exhaustive `match` over sealed hierarchies, no extension-method dot-syntax and no named or default
arguments, and it calls `Companion.method()` instead of `Class.method()`. Kettle closes that gap by generating a
`.tasty` file per class, in the same typed-AST format `scalac` itself produces. A Kotlin declaration then typechecks
as if someone had written it in Scala 3.

No public, general-purpose TASTY writer exists. `kettle-tasty-emitter` is a hand-built pickler written directly
against the format constants of `dotty.tools.tasty` (see [`tasty-version-target.md`](../contributing/tasty-version-target.md)
for the TASTY version and the reason for it).

## Modules at a glance

- **`kettle-util`**: the shared `Nullable` and `Reason` early-return helpers the other modules use.
- **`kettle-model`**: the language-neutral `KModule` IR, plus the Scala 3 tree model both front ends target.
- **`kettle-mapper`**: pure Kotlin-to-Scala-3 semantic translation over that IR.
- **`kettle-tasty-emitter`**: the hand-built TASTY pickler and the runtime-backing class-file passes.
- **`kettle-metadata-frontend`**: the consumer-side front end (`@Metadata` and ASM, no kotlinc).
- **`kettle-compiler-plugin`**: the author-side front end (Kotlin IR, through `IrGenerationExtension`).
- **`kettle-consumer`**: `DerivedJarAssembler` and the headless `ConsumerMain` CLI that every delivery layer
  shells out to.
- **`kettle-consumer-support`**: tool-agnostic jar classification (`KotlinJarClassifier`) and the on-disk
  `DerivedJarCache`.
- **`kettle-gradle-plugin`**: both Gradle plugins, `com.halotukozak.kettle` (author-side) and
  `com.halotukozak.kettle.consumer` (consumer-side).
- **`kettle-sbt-plugin`**: the sbt consumer-side delivery layer, built with sbt instead of Gradle.
- **`kettle-mill-plugin`**: the Mill consumer-side delivery layer, built with Mill instead of Gradle.
- **`kettle-testkit`**: the shared three-tier verification harness. It is test-only and never shipped.

Per-module responsibilities and dependency rules are in [`modules.md`](../contributing/modules.md).

## Three generation paths, one shared core

Kettle has three generation paths. Two Kotlin paths ship and differ only in how they read declarations. A third,
Scala 2 path is deferred and has not been started. Which Kotlin path applies depends on who controls the Kotlin
library's build:

```mermaid
flowchart TB
    subgraph AS["Author-side path (kettle-compiler-plugin)"]
        A1["Kotlin source"] --> A2["kotlinc + Kettle compiler plugin\n(IrGenerationExtension, Fir2Ir output)"]
        A2 --> A3["IrModuleExtractor"]
    end
    subgraph CS["Consumer-side path (kettle-metadata-frontend + kettle-consumer)"]
        C1["Already-published plain Kotlin jar\n(.class + @Metadata, no cooperation needed)"] --> C2["MetadataModuleExtractor\n(kotlin-metadata-jvm + ASM, no kotlinc)"]
    end
    A3 --> M["KModule\n(kettle-model IR)"]
    C2 --> M
    M --> MAP["KotlinToScala3Mapper\n(kettle-mapper)"]
    MAP --> TREE["Scala3Tree\n(kettle-model's Scala 3 tree model)"]
    TREE --> EMIT["Scala3TastyEmitter\n(kettle-tasty-emitter)"]
    EMIT --> OUT[".tasty bytes + runtime-backing .class patches"]
```

Both paths feed the same `kettle-model` IR, the same `kettle-mapper` translation and the same `kettle-tasty-emitter`
pickler. Only the front end, meaning how Kotlin declarations are first read, differs. A differential-equivalence
test harness in the `kettle-metadata-frontend` test suite verifies this: it proves that the metadata front end
rebuilds a `KModule` structurally equal to the one the IR front end produces for the same source. Every fidelity fix
made once in `kettle-mapper` or `kettle-tasty-emitter` therefore benefits both paths.

### Path 1: author-side (`kettle-compiler-plugin`)

This path serves a Kotlin library whose own build applies Kettle. `KettleIrGenerationExtension` hooks
`IrGenerationExtension.generate`, which the Kotlin compiler calls once per module, **after Fir2Ir and before any
JVM lowering**. That timing is why top-level functions and properties are still visible directly on `IrFile`
instead of already folded into a synthetic `FooKt` facade class (see the KDoc of `KettleIrGenerationExtension.kt`).
`IrModuleExtractor` reads the IR and produces a `KModule`.

Delivery has two halves, split across the bytecode boundary (`KettleGradlePlugin` in `kettle-gradle-plugin`):

1. **During compilation**, the compiler plugin writes `<Root>.tasty` files next to the classes kotlinc produces. It
   is applied through Kotlin's `KotlinCompilerPluginSupportPlugin` SPI and referenced only by Maven coordinate,
   never as a project dependency. The plugin also writes the extra class files kotlinc never emits on its own, such
   as a plain object's `Solo$.class` and a file facade's `Tops$package.class`.
2. **After compilation**, a `kettleAttachTasty<Compilation>` `JavaExec` task runs `TastyAttributionPass` over the
   same output directory. It runs out of process, so `tasty-core` and `dotty.tools.tasty` never land on the
   consumer's buildscript classpath. The pass patches the class files kotlinc did write with the `TASTY` and
   `Scala` class-file attributes that scalac's TASTY loader looks for. Without this step, scalac on the 3.3 floor ignores every
   `.tasty` file without an error; it never opens them.

### Path 2: consumer-side (`kettle-metadata-frontend` + `kettle-consumer`)

This path serves a published, plain Kotlin jar that the consumer does not control and whose author never ran
Kettle, such as `io.arrow-kt:arrow-core`. `MetadataModuleExtractor` reads the jar's `@Metadata` annotations through
JetBrains' `kotlin-metadata-jvm` library. It also reads the raw `.class` bytecode through ASM, for the JVM-level
facts `@Metadata` omits: erased descriptors, mangled default-argument method names and `PermittedSubclasses`. From
both it rebuilds the `KModule` shape the IR path would have produced. The path has no kotlinc dependency: the
`checkFrontendPurity` Gradle task of `kettle-metadata-frontend` fails the build if a Kotlin-compiler, dotc or Scala
artifact resolves onto any of its four classpaths.

`DerivedJarAssembler` in `kettle-consumer` (invoked through the headless
`ConsumerMain <plainJar> <outJar> [classpathRoot...]` CLI) runs the whole path for one jar:

1. **Copy first.** It explodes the input jar into a fresh work directory that Kettle owns. This step is mandatory: a
   resolved dependency-manager artifact (a Coursier or Ivy cache entry, a Gradle module cache entry) is a shared,
   immutable file, and patching it in place would corrupt every other consumer of that artifact.
2. It extracts, maps and emits exactly as path 1 does, over the copy.
3. It runs the same `RuntimeBackingPass` and `TastyAttributionPass` as the author-side path, patching the copied
   `.class` files.
4. It re-jars deterministically (sorted entry names, `ZipEntry.time = 0`), so byte-identical input always produces a
   byte-identical derived jar. Content-hash caching (below) depends on this.

`DerivedJarAssembler` also handles signed jars and multi-release jars. Patching a signed jar's class files
invalidates its signature, so the assembler strips the signature entries instead of leaving them invalid. It patches
the versioned class copies under `META-INF/versions/N/` as well as the base entries.

This path has no compiler cooperation, so every construct it cannot represent becomes a located skip with a warning.
Nothing is dropped silently, and one unrepresentable construct never fails the whole derivation. `DerivedJar`
carries the `skipped`, `frontEndDiagnostics` and `mapperUnsupported` lists, which a caller must inspect. The
author-side path follows the same "refuse more, ship less" rule for constructs it cannot represent
(`UnsupportedFeature`). It reports them through the compiler's own `MessageCollector` as a `WARNING` and never
escalates to an error, because a diagnosable gap must not fail the user's own Kotlin build.

### Path 3: Scala 2 to TASTY (deferred, not started)

The third path would read an already-compiled **Scala 2** library from its `.class` files and Scala 2's pickled
metadata, with no compiler plugin, and emit TASTY through the same `kettle-mapper` and `kettle-tasty-emitter` core.
It is part of Kettle's intended scope but has not been started. The Kotlin paths came first because a Kotlin
compiler plugin has full compiler access, which made it the faster route to proving the emission core. Nothing in
the shared pipeline assumes a Kotlin-only front end. Adding this path means adding a third extractor that produces a
`KModule`, and nothing downstream of the `KModule` changes.
