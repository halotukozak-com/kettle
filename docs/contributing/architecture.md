# Architecture and modules

How the pipeline is built, which module owns which stage, and how derived jars reach each build tool's classpath.
For what Kettle does for users, read [`../guide/overview.md`](../guide/overview.md) first.

Related: [`release.md`](release.md), [`ci.md`](ci.md), [`versions.md`](versions.md), [`test-pins.md`](test-pins.md).

## Pipeline

Kettle reads Kotlin declarations and writes TASTy, the Scala 3 compiler's own interface format, so Scala 3 code can
typecheck against Kotlin APIs. Both front ends produce the same intermediate model, and everything after it is shared.

```
Kotlin IR or compiled jar -> KModule -> Scala 3 tree -> .tasty -> patched .class files
   (front end)             (model)     (mapper)      (emitter)   (class-file passes)
```

| Stage | Module | Input | Output |
|---|---|---|---|
| Extraction | `kettle-compiler-plugin` (`IrModuleExtractor`) or `kettle-metadata-frontend` (`MetadataModuleExtractor`) | Kotlin IR, or `.class` files plus `@Metadata` | `KModule` |
| Mapping | `kettle-mapper` (`KotlinToScala3Mapper`) | `KModule` | Scala 3 tree model, plus a list of `UnsupportedFeature` |
| TASTy emission | `kettle-tasty-emitter` (`Scala3TastyEmitter`) | Scala 3 tree model | `.tasty` files |
| Class-file passes | `kettle-tasty-emitter` (`RuntimeBackingPass`) | the `.class` files already compiled by kotlinc | patched `.class` files |

Two properties explain most of the source layout.

- Method bodies are not translated. TASTy carries signatures for the Scala compiler's typechecking, and at run time
  calls dispatch to the bytecode kotlinc already produced.
- TASTy only affects what the Scala compiler sees at compile time. Members that Scala expects but kotlinc never
  generates (case-class `copy`/`unapply`, a module's `MODULE$` field, operator aliases) are added to the class files by
  `RuntimeBackingPass`, driven by the same mapped model.

## The two front ends

- **Compiler plugin** (`kettle-compiler-plugin`, applied by the `com.halotukozak.kettle` Gradle plugin): runs inside
  kotlinc on the author's own sources and walks the Kotlin IR.
- **Metadata front end** (`kettle-metadata-frontend`): runs on an already-compiled jar. It reads `@Metadata` with
  `kotlin-metadata-jvm` and the bytecode with ASM, for the JVM-level facts `@Metadata` omits, and rebuilds the same
  `KModule`.

`kettle-consumer` drives the second path. `ConsumerMain <plainJar> <outJar> [classpathRoot...]` derives one jar:
front end, mapper, emitter, class-file passes, written into a new jar. The build-tool plugins call it as a separate
process, never in-process, so its dependencies (ASM, `kotlin-metadata-jvm`) cannot reach the host build's classpath.

## Modules

Every directory in `settings.gradle.kts` `include(...)`, plus the two plugins built with their own tools.

| Module | Role | Published |
|---|---|---|
| `kettle-util` | Early-return helpers (`Nullable`, `Reason`) shared by the other modules | yes |
| `kettle-model` | `KModule` and the Scala 3 tree model, `UnsupportedFeature`, plugin coordinates | yes |
| `kettle-mapper` | Kotlin-to-Scala-3 translation over the model | yes |
| `kettle-tasty-emitter` | TASTy writer and the class-file passes | yes |
| `kettle-metadata-frontend` | Front end for compiled jars | yes |
| `kettle-compiler-plugin` | Front end inside kotlinc, for the author's own sources | yes |
| `kettle-consumer` | `ConsumerMain` and `DerivedJarAssembler`, derivation of one jar | yes |
| `kettle-consumer-support` | Build-tool-agnostic support shared by the consumer plugins: `KotlinJarClassifier`, `DerivedJarCache` | yes |
| `kettle-gradle-plugin` | Two Gradle plugins: `com.halotukozak.kettle` (author side) and `com.halotukozak.kettle.consumer` (consumer side) | yes |
| `kettle-runtime` | Scala-side bridge for calling derived Kotlin suspend functions | yes |
| `kettle-runtime-reflect` | Scala 3 macro that derives a `kotlin.reflect.KType` for a Scala type | yes |
| `kettle-testkit` | Fixtures and assertions shared by the test suites | no |
| `kettle-coroutines-runtime` | Tests only (no `src/main`) | no |
| `kettle-sbt-plugin` | sbt plugin, built with sbt (`build.sbt`) | yes, by sbt, see [`release.md`](release.md) |
| `kettle-mill-plugin` | Mill plugin, built with Mill (`build.mill`) | yes, by Mill, see [`release.md`](release.md) |

The sbt and Mill plugins are not in `settings.gradle.kts`. Both depend on `kettle-consumer-support` by Maven
coordinate.

### Purity guards

Some modules must stay off certain classpaths. Each has a Gradle task, wired into `check`, that scans the four
compile and runtime classpaths (main and test) for forbidden artifacts:

- `checkModelPurity` (`kettle-model`): no compiler, Scala, TASTy, ASM or Kotlin metadata artifacts. Reading Kotlin and
  writing TASTy meet only through this module.
- `checkFrontendPurity` (`kettle-metadata-frontend`): no kotlinc, Scala 3 or dotty artifacts. ASM and
  `kotlin-metadata-jvm` are allowed, they are its own dependencies.
- `checkConsumerPurity` (`kettle-consumer`) and `checkConsumerSupportPurity` (`kettle-consumer-support`): no Gradle
  API artifacts, so both resolve from sbt and Mill builds.
- `checkRuntimePurity` (`kettle-runtime`) and `checkRuntimeReflectPurity` (`kettle-runtime-reflect`): no
  `kotlinx-coroutines` and no project dependencies, so the runtime artifacts ship standalone.

The task definitions in each module's `build.gradle.kts` list the exact denylists.

## Caching

`DerivedJarCache` (`kettle-consumer-support`) is an on-disk cache keyed by
`(jarContentHash, kettleVersion, scalaVersion)`, where `jarContentHash` is the SHA-256 of the original jar. Entries
are stored as `<cacheRoot>/<hash>-<kettleVersion>-<scalaVersion>.jar` and written through a temporary file, so a
partial write is never read as a hit. The default root is `~/.kettle/consumer-cache`. The sbt and Mill plugins use it.
The Gradle consumer plugin does not: its artifact transform is `@CacheableTransform` with `kettleVersion` and
`scalaVersion` as inputs, which keys Gradle's own cache on the same values.

## Classpath substitution per build tool

Every consumer-side plugin does the same three things, each with its tool's own mechanism. It classifies each jar on
the classpath with `KotlinJarClassifier`, runs `ConsumerMain` out of process on the jars that need derivation, and
puts the derived jar in place of the original.

Classification: Kotlin runtime jars (`kotlin-stdlib` and friends) pass through unchanged, since Scala uses them as
plain Java interop. Jars with no `@Metadata` (Java libraries, `scala3-library`) also pass through. All others are
derived.

Compile and run classpaths are separate resolutions in every tool, so each plugin overrides both.

- **Gradle** (`KettleDerivedJarTransform`): an artifact transform registered against a dedicated boolean attribute,
  `halotukozak.kettle.derived`. The consumer plugin requests it on `compileClasspath` and `runtimeClasspath`.
- **sbt** (`KettlePlugin`, `KettleClasspathOverride`): an `AutoPlugin` that overrides `managedClasspath`, which compile,
  run and test all build on. `kettle-consumer` resolves into a hidden `kettle-tool` configuration that nothing else
  extends, and runs through `sbt.Fork.java`.
- **Mill** (`KettleModule`): a `ScalaModule` mixin that overrides `compileClasspath` and `runClasspath`. Derived jars
  are returned as `PathRef`s under the task's `.dest`, so Mill's own task cache short-circuits repeat builds.
- **scala-cli** has no hook between dependency resolution and compilation, so there is no plugin. Use
  `scala-cli export --sbt` or `--mill` and apply the matching plugin ([`usage.md`](../guide/usage.md)).

sbt 1.x and 2.x plugin artifacts are incompatible, so `kettle-sbt-plugin` builds both from one source tree: Scala 2.12
for sbt 1.x, Scala 3 for sbt 2.x, with version-specific code in `src/main/scala-2.12` and `src/main/scala-3`.
