# Kettle

Kettle generates TASTy — Scala 3's typed-AST serialization format — from Kotlin JVM libraries, so a Scala 3
project can depend on Kotlin code and have `scalac` typecheck it directly from the generated TASTy, with no
Java-interop fallback: real case classes with `copy`/`unapply`, exhaustive `match` over sealed hierarchies,
extension-method dot-syntax, named/default arguments, and more.

There are two ways to get there, depending on who controls the Kotlin library's build:

- **Author-side** — you build the Kotlin library yourself and apply Kettle's Kotlin compiler plugin in its
  own Gradle build. TASTy is baked into the jar you publish; a consumer needs no Kettle involvement at all.
- **Consumer-side** — you depend on an already-published, plain Kotlin jar (e.g. real published
  `io.arrow-kt:arrow-core`) whose author never used Kettle. Your own build tool (Gradle or sbt today)
  substitutes a Kettle-derived jar in place of the original automatically, with no cooperation from the
  library author required.

Both paths feed the same core translation pipeline — Kotlin extraction → `kettle-model` IR →
`kettle-mapper` → Scala 3 tree model → `kettle-tasty-emitter` → `.tasty` bytes — so a fidelity fix made once
benefits both. Full explanation: [`docs/guide/overview.md`](docs/guide/overview.md).

**Start here:**

- [`docs/README.md`](docs/README.md) — index of the user guide and the contributor part.
- [`docs/guide/supported.md`](docs/guide/supported.md) — what's supported, at a glance: a quick table, code snippets, no
  evidence citations. Read this first.
- [`docs/guide/overview.md`](docs/guide/overview.md) — how the whole system works: the modules and the generation
  paths. Caching and classpath substitution per build tool are in
  [`docs/contributing/architecture.md`](docs/contributing/architecture.md).
- [`docs/contributing/modules.md`](docs/contributing/modules.md) — every module, its responsibility, dependency rules, frozen-boundary
  status.
- [`docs/guide/usage.md`](docs/guide/usage.md) — how to actually adopt Kettle today, per build tool, with real
  copy-pasteable snippets.
- [`docs/COMPATIBILITY.md`](docs/COMPATIBILITY.md) — which Kotlin and Scala 3 versions are tested, per
  delivery path.
- [`docs/guide/feature-parity.md`](docs/guide/feature-parity.md) — what's shipped, what's deferred, what's in progress,
  and known gaps, for every delivery mechanism and Kotlin language construct.
- [`docs/guide/unsupported-constructs.md`](docs/guide/unsupported-constructs.md) — every refusal diagnostic: a Kotlin example,
  why it is refused, and what it would take to support it.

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
| `kettle-gradle-plugin`     | Gradle wiring for both delivery paths (`com.halotukozak.kettle` author-side, `com.halotukozak.kettle.consumer` consumer-side).                                                 | References other modules by Maven coordinates only, never as project dependencies.        |
| `kettle-testkit`           | Three-tier verification harness (structural, semantic, real-compiler round trip).                                                                      | Used by every module's tests; not shipped.                                                |
| `kettle-sbt-plugin`        | sbt wiring for the consumer-side path — one `addSbtPlugin(...)` line.                                                                                  | Built with the real `sbt` launcher only; not in `settings.gradle.kts`.                    |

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

`tasty-core` is Kettle's own production compile dependency (see below) and deliberately stays at `3.8.4` even
though `Scala 3 — latest` moved to `3.9.0` — the two rows are independent pins, not a typo.

Kotlin and Scala 3 versions live in `gradle.properties` as Gradle properties; everything else lives in
`gradle/libs.versions.toml`. Version ranges are not permitted in either file: a range would let JUnit resolve to a 6.x
release, and neither kctfork nor the Kotlin test framework are verified against JUnit 6 yet.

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

`tastyCore` in `gradle/libs.versions.toml` is deliberately NOT one of these: it is Kettle's own production compile
dependency (`kettle-tasty-emitter`'s pickler primitives) and is pinned independently, so changing the test matrix can
never silently change what Kettle itself compiles against.

`./gradlew -q printResolvedVersions` prints the Kotlin and Scala 3 versions a given invocation actually resolved.
See [docs/contributing/version-configuration.md](docs/contributing/version-configuration.md).

## Verification tiers

Kettle verifies emitted TASTy in three tiers, all implemented in `kettle-testkit`:

1. **Tier 1/2 — structural + semantic read-back.** `TastyInspector` wraps
   `tasty-query`'s `Context` over arbitrary classpath entries and exposes TASTy-only facts (case-class flag,
   sealed-hierarchy parent linkage, declared members). `TastyQueryReadBackTest` proves emitted TASTy loads and reads
   back correctly as a real semantic model, not just opaque bytes.
2. **Tier 3 — real-compiler round trip.** `ScalaOracle` compiles a hand-written Scala 3 consumer against emitted TASTy
   output and executes it, asserting the actual runtime value. `RealCompilerRoundTripTest`
   exercises the happy path plus two negative cases (a type error and a lost sealed-exhaustivity warning under
   `-Werror`).

`ScalaOracle` loads the Scala 3 compiler in an isolated `URLClassLoader`, so the version under test is exactly the one
selected by `-PscalaTestVersion`
and is unaffected by `tasty-query`'s own transitive Scala 3 library.

Every feature is held to the same bar: real Kotlin/jar input → the real Kettle mechanism → real `scalac` →
real JVM execution, never typecheck-only success.

## Running the build

```bash
./gradlew build                                   # default leg (kettleScalaLatestVersion)
./gradlew build -PscalaTestVersion=3.9.0          # LTS leg, same as CI
./gradlew build -PkotlinVersion=2.4.20            # override the Kotlin version for one invocation
./gradlew -q printResolvedVersions                # which Kotlin/Scala versions did this build resolve?
./gradlew :kettle-testkit:test                    # harness only
./gradlew :kettle-model:checkModelPurity          # fails the build if kettle-model gains a compiler/Scala dependency
```

Gradle 9.6.1's daemon needs a supported JDK to run on. If your `JAVA_HOME` points at an unsupported JDK, set
it explicitly before invoking the wrapper, e.g. `export JAVA_HOME=$(/usr/libexec/java_home -v 21)` on macOS.
Compilation and tests themselves always run on the JDK 21 toolchain regardless of which JDK launches Gradle.

`kettle-sbt-plugin` is intentionally **not** part of this Gradle build (it is not in `settings.gradle.kts`'s
`include(...)`) — it is built and published only via the real `sbt` launcher, because sbt plugins publish
under sbt's own Ivy cross-version convention, which has no Gradle-buildable equivalent. See
[`docs/contributing/modules.md`](docs/contributing/modules.md) for why.

## CI

`.github/workflows/ci.yml` runs the build and the lint guards on the LTS leg, and the Kotlin-line suites, plugin, testkit and showcase
jobs on three Scala 3 legs (the 3.3 floor leg, the 3.9.0 LTS leg and a blocking `next` leg) for every push to `main`; pull
requests run the LTS leg only. The legs are generated at run time from `kettleScalaPushLegs` in
`gradle.properties` rather than duplicated in YAML, and a guard step fails the build if any Kotlin or Scala 3 version
literal reappears in a build file, the version catalog, or the workflow itself.

## TASTy version target

Kettle emits TASTy **28.3-0** (the version stamped by Scala 3.3.8), which is readable by every Scala 3
compiler from 3.3.8 upward. See [docs/contributing/tasty-version-target.md](docs/contributing/tasty-version-target.md).

## Real-world validation

Kettle is validated against real, published Arrow on **both** delivery paths:

- **Author-side**: a pinned subset of real `arrow-core` source — Arrow 2.2.3, vendored at
  `kettle-compiler-plugin/src/test/resources/arrow/`, with full provenance in that directory's `ARROW-PIN.md`.
  [`examples/feature-showcase/`](examples/feature-showcase/README.md) demonstrates every shipped Kotlin
  construct end to end (real kotlinc → real Kettle plugin → real `scalac` → real JVM execution).
- **Consumer-side**: real published `io.arrow-kt:arrow-core:2.2.3` from Maven Central — zero Kettle anywhere
  in Arrow's own build — consumed via the Gradle `com.halotukozak.kettle.consumer` plugin and via the `kettle-sbt-plugin`
  sbt plugin, both compiling `-Werror` and executing `Either`/`Option`/`Ior`/extension-function/variance
  usage correctly on a real JVM on 3.9.0 (LTS), on the 3.3 floor leg (TASTy acceptance) and on `next`.

**What a Scala 3 consumer can do today**, on either path: construct and pattern-match data classes and
sealed hierarchies (including exhaustiveness checking) with genuine `unapply` destructuring; call extension
functions with Scala 3 dot-syntax; call top-level functions/properties with no wrapper class; use
declaration-site variance, named and default arguments, operator overloading, companion factory patterns,
delegated and mutable properties, `internal` visibility, context parameters, `fun interface`/SAM conversion,
and function-typed parameters/returns.

**What it cannot do yet:** see [`docs/guide/feature-parity.md`](docs/guide/feature-parity.md) for the full, current
list of shipped, deferred, and in-progress features by delivery mechanism and by Kotlin construct.
[`ARROW-COVERAGE-BASELINE.md`](kettle-compiler-plugin/src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md) is the
measured, per-construct list specifically for real vendored Arrow (a ratcheted regression test, not just documentation).

Run it yourself:

```bash
./gradlew :kettle-compiler-plugin:test --tests "halotukozak.kettle.plugin.Arrow*" -PscalaTestVersion=3.9.0
cd examples/feature-showcase && ./run.sh
```

## Status

Kettle is under active development. Both delivery paths (author-side compiler plugin, consumer-side for
Gradle/sbt/Mill) are shipped and validated against real published libraries, including Arrow. For exactly
what's supported today, what's deferred, and known gaps, see [`docs/guide/feature-parity.md`](docs/guide/feature-parity.md) —
that file is the single source of truth and is kept current as the project evolves.

## License

Apache License 2.0. See [LICENSE](LICENSE) and [NOTICE](NOTICE).
