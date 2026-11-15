# Kettle

Kettle generates TASTY, the typed-AST format of Scala 3, from Kotlin JVM libraries. A Scala 3 project can then
depend on Kotlin code and have `scalac` typecheck it from the generated TASTY, without a Java-interop fallback.
Scala code gets case classes with `copy` and `unapply`, exhaustive `match` over sealed hierarchies, extension-method
dot-syntax, named and default arguments, and more.

Which path you use depends on who controls the Kotlin library's build:

- **Author-side:** you build the Kotlin library and apply Kettle's Kotlin compiler plugin in its Gradle build. The
  jar you publish carries the TASTY, so consumers need nothing from Kettle.
- **Consumer-side:** you depend on a published, plain Kotlin jar (for example `io.arrow-kt:arrow-core`) whose author
  never used Kettle. Your build tool (Gradle, sbt or Mill today) swaps in a Kettle-derived jar automatically. The library
  author does nothing.

Both paths share one translation pipeline: Kotlin extraction, the `kettle-model` IR, `kettle-mapper`, the Scala 3
tree model, `kettle-tasty-emitter`, and `.tasty` bytes. A fidelity fix made once benefits both paths. The full
explanation is in [`docs/guide/overview.md`](docs/guide/overview.md).

**Start here:**

- [`docs/README.md`](docs/README.md): index of the user guide and the contributor docs.
- [`docs/guide/supported.md`](docs/guide/supported.md): what is supported, as a table with code snippets and no
  evidence citations. Read this first.
- [`docs/guide/overview.md`](docs/guide/overview.md): the modules and the generation paths. Caching and classpath
  substitution per build tool are in [`docs/contributing/architecture.md`](docs/contributing/architecture.md).
- [`docs/contributing/modules.md`](docs/contributing/modules.md): each module, its responsibility, its dependency
  rules and its frozen-boundary status.
- [`docs/guide/usage.md`](docs/guide/usage.md): how to adopt Kettle per build tool, with copy-pasteable snippets.
- [`docs/COMPATIBILITY.md`](docs/COMPATIBILITY.md): which Kotlin and Scala 3 versions are tested, per delivery path.
- [`docs/guide/feature-parity.md`](docs/guide/feature-parity.md): what is shipped, deferred and in progress, and the
  known gaps, for every delivery mechanism and Kotlin construct.
- [`docs/guide/unsupported-constructs.md`](docs/guide/unsupported-constructs.md): every refusal diagnostic, with a
  Kotlin example, the reason for the refusal, and what supporting it would take.

## Modules

| Module                     | Role                                                                                                                                                   | Dependency rule                                                                           |
|----------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------|-------------------------------------------------------------------------------------------|
| `kettle-model`             | Language-neutral intermediate representation plus the Scala 3 tree model.                                                                              | Zero compiler/Scala dependencies, enforced by `./gradlew :kettle-model:checkModelPurity`. |
| `kettle-mapper`            | Pure Kotlin-to-Scala-3 semantic translation over `kettle-model`. Shared unchanged by both front ends.                                                  | Depends only on `kettle-model`.                                                           |
| `kettle-tasty-emitter`     | Hand-built TASTy pickler on `tasty-core`, plus the runtime-backing pass that patches `.class` files with the synthetic members a Scala 3 caller needs. | Consumes the Scala 3 tree model, produces `.tasty` bytes + patched class files.           |
| `kettle-compiler-plugin`   | Author-side front end: `CompilerPluginRegistrar` + `IrGenerationExtension` that drives the emitter from Kotlin IR at compile time.                     | `kotlin-compiler` is `compileOnly`.                                                       |
| `kettle-metadata-frontend` | Consumer-side front end: reads `@Metadata` + raw bytecode (ASM) from an already-compiled jar, no kotlinc dependency.                                   | Depends on `kettle-model`, `kotlin-metadata-jvm`, ASM.                                    |
| `kettle-consumer`          | Production derived-jar assembler + headless `ConsumerMain` CLI every delivery layer shells out to.                                                     | Depends on `kettle-metadata-frontend`, `kettle-mapper`, `kettle-tasty-emitter`.           |
| `kettle-consumer-support`  | Tool-agnostic jar classifier + on-disk derived-jar cache, shared by every consumer-side delivery layer.                                                | Zero project-internal or build-tool dependencies (pure JDK).                              |
| `kettle-gradle-plugin`     | Gradle wiring for both delivery paths (`com.halotukozak.kettle` author-side, `com.halotukozak.kettle.consumer` consumer-side).                         | References other modules by Maven coordinates only, never as project dependencies.        |
| `kettle-testkit`           | Three-tier verification harness (structural, semantic, real-compiler round trip).                                                                      | Used by every module's tests; not shipped.                                                |
| `kettle-sbt-plugin`        | sbt wiring for the consumer-side path — one `addSbtPlugin(...)` line.                                                                                  | Built with the real `sbt` launcher only; not in `settings.gradle.kts`.                    |
| `kettle-mill-plugin`       | Mill wiring for the consumer-side path: mix `KettleModule` into a `ScalaModule`.                                                                       | Built with Mill only; not in `settings.gradle.kts`.                                       |

Full detail, including current frozen-boundary status per module: [`docs/contributing/modules.md`](docs/contributing/modules.md).

## Toolchain and pinned versions

| Component                      | Version                                                                   |
|--------------------------------|---------------------------------------------------------------------------|
| Gradle                         | 9.6.1 (wrapper)                                                           |
| JDK (toolchain)                | 21                                                                        |
| Kotlin                         | 2.5.0-Beta2 (build; tested Kotlin lines: see docs/COMPATIBILITY.md)       |
| Scala 3 — floor leg            | 3.3.9 (TASTy 28.3-0 acceptance)                                           |
| Scala 3 — LTS leg              | 3.9.0                                                                     |
| Scala 3 — next leg             | newest release above the LTS, blocking (resolved when CI runs)        |
| tasty-query                    | 1.10.0                                                                    |
| tasty-core                     | 3.8.4                                                                     |
| JUnit Jupiter                  | 5.14.4                                                                    |
| kctfork                        | 0.14.0 (0.4.1 / 0.6.0 / 0.7.1 / 0.9.0 / 0.12.1 / 0.14.0 for the 1.9 / 2.0 / 2.1 / 2.2 / 2.3 / 2.4 test lines) |
| sbt (kettle-sbt-plugin target) | 1.10.7 (sbt 1.x line; sbt 2.x out of scope, see `docs/guide/feature-parity.md`) |

`tasty-core` is Kettle's own production compile dependency (see below) and stays at `3.8.4` although the Scala 3
LTS leg moved to `3.9.0`. The two rows are independent pins.

Kotlin and Scala 3 versions live in `gradle.properties` as Gradle properties; everything else lives in
`gradle/libs.versions.toml`. Neither file permits version ranges: a range would let JUnit resolve to a 6.x release,
and neither kctfork nor the Kotlin test framework is verified against JUnit 6 yet.

| Property (`gradle.properties`) | Drives                                                                                                                                                                                                      | Override                     |
|--------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|------------------------------|
| `kettleKotlinVersion`          | The Kotlin Gradle Plugin applied to every module, `kotlin-compiler` (compiler-plugin SPI + the compiler kctfork drives), `kotlin-gradle-plugin-api`, and the `kettle.kotlinVersion` fixture system property | `-PkotlinVersion=<X>`        |
| `kettleKotlinLine19Version`    | An older Kotlin line the test matrix compiles fixtures with and runs the compiler-plugin suite against; never used to build Kettle itself                                                                   | n/a (edit gradle.properties) |
| `kettleKotlinLine20Version`    | An older Kotlin line the test matrix compiles fixtures with and runs the compiler-plugin suite against; never used to build Kettle itself                                                                   | n/a (edit gradle.properties) |
| `kettleKotlinLine21Version`    | An older Kotlin line the test matrix compiles fixtures with and runs the compiler-plugin suite against; never used to build Kettle itself                                                                   | n/a (edit gradle.properties) |
| `kettleKotlinLine22Version`    | An older Kotlin line the test matrix compiles fixtures with and runs the compiler-plugin suite against; never used to build Kettle itself                                                                   | n/a (edit gradle.properties) |
| `kettleKotlinLine23Version`    | An older Kotlin line the test matrix compiles fixtures with and runs the compiler-plugin suite against; never used to build Kettle itself                                                                   | n/a (edit gradle.properties) |
| `kettleKotlinLine24Version`    | An older Kotlin line the test matrix compiles fixtures with and runs the compiler-plugin suite against; never used to build Kettle itself                                                                   | n/a (edit gradle.properties) |
| `kettleScalaLatestVersion`     | The default Scala 3 version the `scalaOracle` acceptance harness compiles and executes against                                                                                                              | `-PscalaTestVersion=<X>`     |
| `kettleScalaLtsVersion`        | The CI matrix's LTS leg                                                                                                                                                                                     | `-PscalaTestVersion=<X>`     |
| `kettleScalaPushLegs`          | The Scala versions every push builds: the 3.3.x floor first, then the LTS, then `next` (newest release above the LTS, resolved at run time) | n/a (edit gradle.properties) |
| `kettleScalaNonBlockingLegs`   | Legs allowed to fail without failing the CI run (none by default, so `next` blocks) | n/a (edit gradle.properties) |
| `kettleScalaNightlyRepo`       | Resolves Scala from the nightly repository; used only by the manual nightly workflow | `-PkettleScalaNightlyRepo=true` |

`tastyCore` in `gradle/libs.versions.toml` is not one of these properties. It is Kettle's own production compile
dependency (`kettle-tasty-emitter`'s pickler primitives) and is pinned independently, so a change to the test matrix
cannot change what Kettle itself compiles against.

`./gradlew -q printResolvedVersions` prints the Kotlin and Scala 3 versions a given invocation actually resolved.
See [docs/contributing/version-configuration.md](docs/contributing/version-configuration.md).

## Verification tiers

`kettle-testkit` verifies emitted TASTY in three tiers:

1. **Tier 1/2, structural and semantic read-back.** `TastyInspector` wraps `tasty-query`'s `Context` over arbitrary
   classpath entries and exposes TASTY-only facts: the case-class flag, sealed-hierarchy parent linkage and declared
   members. `TastyQueryReadBackTest` proves that emitted TASTY loads and reads back as a semantic model.
2. **Tier 3, real-compiler round trip.** `ScalaOracle` compiles a hand-written Scala 3 consumer against emitted TASTY
   and runs it, asserting the runtime value. `RealCompilerRoundTripTest` covers the happy path and two negative
   cases: a type error and a lost sealed-exhaustivity warning under `-Werror`.

`ScalaOracle` loads the Scala 3 compiler in an isolated `URLClassLoader`. The version under test is the one that
`-PscalaTestVersion` selects, whatever Scala 3 library `tasty-query` pulls in transitively.

Every feature meets the same bar: real Kotlin or jar input, the real Kettle mechanism, real `scalac`, and execution
on a real JVM. A feature that only typechecks does not count.

## Running the build

```bash
./gradlew build                                   # default leg (kettleScalaLatestVersion)
./gradlew build -PscalaTestVersion=3.9.0          # LTS leg, same as CI
./gradlew build -PkotlinVersion=2.4.20            # override the Kotlin version for one invocation
./gradlew -q printResolvedVersions                # which Kotlin/Scala versions did this build resolve?
./gradlew :kettle-testkit:test                    # harness only
./gradlew :kettle-model:checkModelPurity          # fails the build if kettle-model gains a compiler/Scala dependency
```

Gradle 9.6.1's daemon needs a supported JDK. If your `JAVA_HOME` points at an unsupported one, set it before
invoking the wrapper, for example `export JAVA_HOME=$(/usr/libexec/java_home -v 21)` on macOS. Compilation and tests
run on the JDK 21 toolchain whichever JDK launches Gradle.

`kettle-sbt-plugin` is not part of this Gradle build (it is not in the `include(...)` list of
`settings.gradle.kts`). The real `sbt` launcher builds and publishes it, because sbt plugins publish under sbt's own
Ivy cross-version convention, which Gradle cannot reproduce. See
[`docs/contributing/modules.md`](docs/contributing/modules.md).

## CI

`.github/workflows/ci.yml` runs the build, the lint guards and the Kotlin-line suites on the LTS leg. The plugin,
testkit and showcase jobs run on three Scala 3 legs (the 3.3 floor leg, the 3.9.0 LTS leg and a non-blocking `next`
leg) for every push and pull request. The workflow generates the legs at run time from `kettleScalaPushLegs` in
`gradle.properties` instead of repeating them in YAML. A guard step fails the build if a Kotlin or Scala 3 version
literal reappears in a build file, the version catalog or the workflow.

## TASTy version target

Kettle emits TASTY **28.3-0**, the version Scala 3.3.8 stamps. Every Scala 3 compiler from 3.3.8 upward reads it. See [docs/contributing/tasty-version-target.md](docs/contributing/tasty-version-target.md).

## Real-world validation

Kettle is validated against published Arrow on both delivery paths:

- **Author-side:** a pinned subset of real `arrow-core` source (Arrow 2.2.3), vendored at
  `kettle-compiler-plugin/src/test/resources/arrow/`. That directory's `ARROW-PIN.md` records the provenance.
  [`examples/feature-showcase/`](examples/feature-showcase/README.md) demonstrates every shipped Kotlin construct
  end to end: real kotlinc, the real Kettle plugin, real `scalac` and a real JVM.
- **Consumer-side:** `io.arrow-kt:arrow-core:2.2.3` from Maven Central, with no Kettle in Arrow's own build. The Gradle
  `com.halotukozak.kettle.consumer` plugin and the `kettle-sbt-plugin` both consume it. Both compile with `-Werror`
  and run `Either`, `Option`, `Ior`, extension-function and variance code on a real JVM on 3.9.0 (LTS) and on the 3.3
  floor leg (TASTY acceptance), and, without blocking, on `next`.

**What a Scala 3 consumer can do today**, on either path: construct and pattern-match data classes and sealed
hierarchies (with exhaustiveness checking) through `unapply` destructuring; call extension functions with Scala 3
dot-syntax; call top-level functions and properties with no wrapper class; and use declaration-site variance, named
and default arguments, operator overloading, companion factory patterns, delegated and mutable properties,
`internal` visibility, context parameters, `fun interface` SAM conversion, and function-typed parameters and returns.

**What it cannot do yet:** [`docs/guide/feature-parity.md`](docs/guide/feature-parity.md) lists what is shipped,
deferred and in progress, by delivery mechanism and by Kotlin construct.
[`ARROW-COVERAGE-BASELINE.md`](kettle-compiler-plugin/src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md) is the
measured, per-construct list for the vendored Arrow subset. A ratcheted regression test pins it.

Run it yourself:

```bash
./gradlew :kettle-compiler-plugin:test --tests "halotukozak.kettle.plugin.Arrow*" -PscalaTestVersion=3.9.0
cd examples/feature-showcase && ./run.sh
```

## Status

Kettle is under active development. Both delivery paths (the author-side compiler plugin, and consumer-side for
Gradle, sbt and Mill) are shipped and validated against published libraries, including Arrow.
[`docs/guide/feature-parity.md`](docs/guide/feature-parity.md) is the single source of truth for what is supported,
deferred and known to be missing.

## License

Apache License 2.0. See [LICENSE](LICENSE) and [NOTICE](NOTICE).
