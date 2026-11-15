# How Kettle works

How Kettle turns a Kotlin JVM library into TASTy a Scala 3 compiler reads natively — the problem, the modules
and the generation paths.

The internals of the shared pipeline, caching and classpath substitution are in
[`../contributing/architecture.md`](../contributing/architecture.md).

See also: [`../../README.md`](../../README.md) (overview), [`modules.md`](../contributing/modules.md) (module-by-module reference),
[`usage.md`](usage.md) (adoption guide), [`feature-parity.md`](feature-parity.md) (status table),
[`tasty-version-target.md`](../contributing/tasty-version-target.md), [`version-configuration.md`](../contributing/version-configuration.md).

## The problem

A Scala 3 project that depends on a Kotlin JVM library normally sees it through plain Java interop: no case
classes, no exhaustive `match` over sealed hierarchies, no extension-method dot-syntax, `Companion.method()`
instead of `Class.method()`, no named/default arguments. Kettle closes that gap by generating a real
`.tasty` file per class — the same typed-AST serialization format `scalac` itself produces — so a Kotlin
declaration is typechecked as if it had been written in Scala 3.

There is no public, general-purpose TASTy writer to build on; `kettle-tasty-emitter` is a hand-built pickler
written directly against `dotty.tools.tasty`'s format constants (see
[`tasty-version-target.md`](../contributing/tasty-version-target.md) for exactly which TASTy version and why).

## Modules at a glance

- **`kettle-util`** — shared `Nullable`/`Reason` early-return helpers used across the other modules.
- **`kettle-model`** — the language-neutral `KModule` IR plus the Scala 3 tree model both front ends target.
- **`kettle-mapper`** — pure Kotlin-to-Scala-3 semantic translation over that IR.
- **`kettle-tasty-emitter`** — the hand-built TASTy pickler plus the runtime-backing class-file passes.
- **`kettle-metadata-frontend`** — the consumer-side front end (`@Metadata` + ASM, no kotlinc anywhere).
- **`kettle-compiler-plugin`** — the author-side front end (Kotlin IR, via `IrGenerationExtension`).
- **`kettle-consumer`** — `DerivedJarAssembler` plus the headless `ConsumerMain` CLI every delivery layer
  shells out to.
- **`kettle-consumer-support`** — tool-agnostic jar classification (`KotlinJarClassifier`) and the on-disk
  `DerivedJarCache`.
- **`kettle-gradle-plugin`** — both Gradle plugins: `com.halotukozak.kettle` (author-side) and `com.halotukozak.kettle.consumer`
  (consumer-side).
- **`kettle-sbt-plugin`** — the sbt consumer-side delivery layer; built with sbt, not Gradle.
- **`kettle-mill-plugin`** — the Mill consumer-side delivery layer; built with Mill, not Gradle.
- **`kettle-testkit`** — the shared three-tier verification harness; test-only, never shipped.

Per-module responsibilities and dependency rules: [`modules.md`](../contributing/modules.md).

## Three generation paths, one shared core

Kettle has three generation paths: two shipped Kotlin paths that differ only in how declarations are read
in the first place, and a third, deferred Scala 2 path that has not been started. Which Kotlin path applies
depends on who controls the Kotlin library's own build:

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

Both paths feed the **same** `kettle-model` IR, the **same** `kettle-mapper` semantic translation, and the
**same** `kettle-tasty-emitter` pickler. Only the front end — how Kotlin declarations are read in the first
place — differs. This is a deliberate, verified invariant: a differential-equivalence test harness
(`kettle-metadata-frontend`'s test suite) proves the metadata front end reconstructs a
`KModule` structurally equal to what the IR front end produces for the same source, so every fidelity fix
made once in `kettle-mapper`/`kettle-tasty-emitter` benefits both paths.

### Path 1 — author-side (`kettle-compiler-plugin`)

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
   with the `TASTY`/`Scala` class-file attributes scalac's TASTy loader looks for. Without this step scalac
   3.3.8 silently ignores every `.tasty` file — no error, it is just never opened.

### Path 2 — consumer-side (`kettle-metadata-frontend` + `kettle-consumer`)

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

### Path 3 — Scala 2 → TASTy (deferred, not started)

A third generation path — reading an already-compiled **Scala 2** library from its `.class` files plus
Scala 2's own pickled metadata, with no compiler plugin involved, and emitting TASTy through the same
`kettle-mapper`/`kettle-tasty-emitter` core — is part of Kettle's intended scope but has not been started.
The sequencing was deliberate: the Kotlin paths ship first because a Kotlin compiler plugin has full
compiler access and was the faster route to proving the emission core. Nothing in the shared pipeline
assumes a Kotlin-only front end; adding this path means adding a third extractor that produces a `KModule`,
not changing anything downstream of it.
