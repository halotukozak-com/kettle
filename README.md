# Kettle

Kettle generates TASTY — Scala 3's typed-AST serialization format — from Kotlin JVM libraries, so a Scala 3
project can depend on Kotlin code and have `scalac` typecheck it directly from the generated TASTY, with no
Java-interop fallback: real case classes with `copy`/`unapply`, exhaustive `match` over sealed hierarchies,
extension-method dot-syntax, named/default arguments, and more.

There are two ways to get there, depending on who controls the Kotlin library's build:

- **Author-side** — you build the Kotlin library yourself and apply Kettle's Kotlin compiler plugin in its
  own Gradle build. TASTY is baked into the jar you publish; a consumer needs no Kettle involvement at all.
- **Consumer-side** — you depend on an already-published, plain Kotlin jar (e.g. real published
  `io.arrow-kt:arrow-core`) whose author never used Kettle. Your own build tool (Gradle or sbt today)
  substitutes a Kettle-derived jar in place of the original automatically, with no cooperation from the
  library author required.

Both paths feed the same core translation pipeline — Kotlin extraction → `kettle-model` IR →
`kettle-mapper` → Scala 3 tree model → `kettle-tasty-emitter` → `.tasty` bytes — so a fidelity fix made once
benefits both. Full explanation: [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md).

**Start here:**

- [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) — how the whole system works, both delivery paths, caching,
  classpath substitution per build tool.
- [`docs/MODULES.md`](docs/MODULES.md) — every module, its responsibility, dependency rules, frozen-boundary
  status.
- [`docs/USAGE.md`](docs/USAGE.md) — how to actually adopt Kettle today, per build tool, with real
  copy-pasteable snippets.
- [`docs/COMPATIBILITY.md`](docs/COMPATIBILITY.md) — which Kotlin and Scala 3 versions are tested, per
  delivery path.
- [`docs/FEATURE_PARITY.md`](docs/FEATURE_PARITY.md) — delivery-mechanism status: shipped, deferred, in
  progress, known gaps.
- [`.planning/FEATURE-PARITY.md`](.planning/FEATURE-PARITY.md) — the finer-grained, continuously-updated
  per-Kotlin-construct fidelity tracker (which Kotlin feature maps to which Scala 3 shape, and its exact
  status).

## Modules

| Module | Role | Dependency rule |
|---|---|---|
| `kettle-model` | Language-neutral intermediate representation plus the Scala 3 tree model. | Zero compiler/Scala dependencies, enforced by `./gradlew :kettle-model:checkModelPurity`. |
| `kettle-mapper` | Pure Kotlin-to-Scala-3 semantic translation over `kettle-model`. Shared unchanged by both front ends. | Depends only on `kettle-model`. |
| `kettle-tasty-emitter` | Hand-built TASTY pickler on `tasty-core`, plus the runtime-backing pass that patches `.class` files with the synthetic members a Scala 3 caller needs. | Consumes the Scala 3 tree model, produces `.tasty` bytes + patched class files. |
| `kettle-compiler-plugin` | Author-side front end: `CompilerPluginRegistrar` + `IrGenerationExtension` that drives the emitter from Kotlin IR at compile time. | `kotlin-compiler` is `compileOnly`. |
| `kettle-metadata-frontend` | Consumer-side front end: reads `@Metadata` + raw bytecode (ASM) from an already-compiled jar, no kotlinc dependency. | Depends on `kettle-model`, `kotlin-metadata-jvm`, ASM. |
| `kettle-consumer` | Production derived-jar assembler + headless `ConsumerMain` CLI every delivery layer shells out to. | Depends on `kettle-metadata-frontend`, `kettle-mapper`, `kettle-tasty-emitter`. |
| `kettle-consumer-support` | Tool-agnostic jar classifier + on-disk derived-jar cache, shared by every consumer-side delivery layer. | Zero project-internal or build-tool dependencies (pure JDK). |
| `kettle-gradle-plugin` | Gradle wiring for both delivery paths (`dev.kettle` author-side, `dev.kettle.consumer` consumer-side). | References other modules by Maven coordinates only, never as project dependencies. |
| `kettle-testkit` | Three-tier verification harness (structural, semantic, real-compiler round trip). | Used by every module's tests; not shipped. |
| `kettle-sbt-plugin` | sbt wiring for the consumer-side path — one `addSbtPlugin(...)` line. | Built with the real `sbt` launcher only; not in `settings.gradle.kts`. |

Full detail, including current frozen-boundary status per module: [`docs/MODULES.md`](docs/MODULES.md).

## Toolchain and pinned versions

| Component           | Version         |
|---------------------|-----------------|
| Gradle              | 9.6.1 (wrapper) |
| JDK (toolchain)     | 21              |
| Kotlin              | 2.4.20 (build; tested Kotlin lines: see docs/COMPATIBILITY.md) |
| Scala 3 — LTS floor | 3.9.0           |
| Scala 3 — latest    | 3.9.0           |
| tasty-query         | 1.9.0           |
| tasty-core          | 3.8.4           |
| JUnit Jupiter       | 5.14.4          |
| kctfork             | 0.14.0 (0.4.1 / 0.6.0 for the 1.9 / 2.0 test lines) |
| sbt (kettle-sbt-plugin target) | 1.10.7 (sbt 1.x line; sbt 2.x out of scope, see `docs/FEATURE_PARITY.md`) |

`tasty-core` is Kettle's own production compile dependency (see below) and deliberately stays at `3.8.4` even
though `Scala 3 — latest` moved to `3.9.0` in Phase 35 — the two rows are independent pins, not a typo.

Kotlin and Scala 3 versions live in `gradle.properties` as Gradle properties; everything else lives in
`gradle/libs.versions.toml`. Version ranges are not permitted in either file: a range would let JUnit resolve to a 6.x
release, and neither kctfork nor the Kotlin test framework are verified against JUnit 6 yet.

| Property (`gradle.properties`) | Drives                                                                                                                                                                                                      | Override                 |
|--------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|--------------------------|
| `kettleKotlinVersion`          | The Kotlin Gradle Plugin applied to every module, `kotlin-compiler` (compiler-plugin SPI + the compiler kctfork drives), `kotlin-gradle-plugin-api`, and the `kettle.kotlinVersion` fixture system property | `-PkotlinVersion=<X>`    |
| `kettleKotlinLine19Version`    | An older Kotlin line the test matrix compiles fixtures with and runs the compiler-plugin suite against; never used to build Kettle itself | n/a (edit gradle.properties) |
| `kettleKotlinLine20Version`    | An older Kotlin line the test matrix compiles fixtures with and runs the compiler-plugin suite against; never used to build Kettle itself | n/a (edit gradle.properties) |
| `kettleScalaLatestVersion`     | The default Scala 3 version the `scalaOracle` acceptance harness compiles and executes against                                                                                                              | `-PscalaTestVersion=<X>` |
| `kettleScalaLtsVersion`        | The CI matrix's LTS-floor leg                                                                                                                                                                               | `-PscalaTestVersion=<X>` |

`tastyCore` in `gradle/libs.versions.toml` is deliberately NOT one of these: it is Kettle's own production compile
dependency (`kettle-tasty-emitter`'s pickler primitives) and is pinned independently, so changing the test matrix can
never silently change what Kettle itself compiles against.

`./gradlew -q printResolvedVersions` prints the Kotlin and Scala 3 versions a given invocation actually resolved.
See [docs/version-configuration.md](docs/version-configuration.md).

## Verification tiers

Kettle verifies emitted TASTY in three tiers, all implemented in `kettle-testkit`:

1. **Tier 1/2 — structural + semantic read-back.** `TastyInspector` wraps
   `tasty-query`'s `Context` over arbitrary classpath entries and exposes TASTY-only facts (case-class flag,
   sealed-hierarchy parent linkage, declared members). `TastyQueryReadBackTest` proves emitted TASTY loads and reads
   back correctly as a real semantic model, not just opaque bytes.
2. **Tier 3 — real-compiler round trip.** `ScalaOracle` compiles a hand-written Scala 3 consumer against emitted TASTY
   output and executes it, asserting the actual runtime value. `RealCompilerRoundTripTest`
   exercises the happy path plus two negative cases (a type error and a lost sealed-exhaustivity warning under
   `-Werror`).

`ScalaOracle` loads the Scala 3 compiler in an isolated `URLClassLoader`, so the version under test is exactly the one
selected by `-PscalaTestVersion`
and is unaffected by `tasty-query`'s own transitive Scala 3 library.

Every requirement across every milestone is held to the same "measured, not assumed" bar: real Kotlin/jar input →
the real Kettle mechanism → real `scalac` → real JVM execution, never typecheck-only success.

## Running the build

```bash
./gradlew build                                   # default leg (kettleScalaLatestVersion)
./gradlew build -PscalaTestVersion=3.9.0          # LTS floor leg, same as CI
./gradlew build -PkotlinVersion=2.4.20            # override the Kotlin version for one invocation
./gradlew -q printResolvedVersions                # which Kotlin/Scala versions did this build resolve?
./gradlew :kettle-testkit:test                    # harness only
./gradlew :kettle-model:checkModelPurity          # INFRA-04 dependency guard
```

Gradle 9.6.1's daemon needs a supported JDK to run on; on this machine
`export JAVA_HOME=$(/usr/libexec/java_home -v 25)` (or `-v 21`) was needed before invoking the wrapper during Phase 1.
Compilation and tests themselves always run on the JDK 21 toolchain regardless of which JDK launches Gradle.

`kettle-sbt-plugin` is intentionally **not** part of this Gradle build (it is not in `settings.gradle.kts`'s
`include(...)`) — it is built and published only via the real `sbt` launcher, because sbt plugins publish
under sbt's own Ivy cross-version convention, which has no Gradle-buildable equivalent. See
[`docs/MODULES.md`](docs/MODULES.md) for why.

## CI

`.github/workflows/ci.yml` runs the full build and test suite on both Scala 3 legs for every push and pull request. The
matrix is generated at run time from `kettleScalaLtsVersion`/`kettleScalaLatestVersion` in
`gradle.properties` rather than duplicated in YAML, and a guard step fails the build if any Kotlin or Scala 3 version
literal reappears in a build file, the version catalog, or the workflow itself.

## TASTY version target

Kettle emits TASTY **28.3-0** (the version stamped by Scala 3.3.8, the LTS floor), which is readable by every Scala 3
compiler from 3.3.8 upward. See [docs/tasty-version-target.md](docs/tasty-version-target.md).

## Real-world validation

Kettle is validated against real, published Arrow on **both** delivery paths:

- **Author-side**: a pinned subset of real `arrow-core` source — Arrow 2.2.3, vendored at
  `kettle-compiler-plugin/src/test/resources/arrow/`, with full provenance in that directory's `ARROW-PIN.md`.
  [`examples/feature-showcase/`](examples/feature-showcase/README.md) demonstrates every shipped Kotlin
  construct end to end (real kotlinc → real Kettle plugin → real `scalac` → real JVM execution);
  [`examples/arrow-showcase/`](examples/arrow-showcase/) does the same against real vendored Arrow (no
  standalone README in that directory — see its `kotlin-lib/` and `scala-consumer/` subprojects directly).
- **Consumer-side**: real published `io.arrow-kt:arrow-core:2.2.3` from Maven Central — zero Kettle anywhere
  in Arrow's own build — consumed via the Gradle `dev.kettle.consumer` plugin and via the `kettle-sbt-plugin`
  sbt plugin, both compiling `-Werror` and executing `Either`/`Option`/`Ior`/extension-function/variance
  usage correctly on a real JVM, both Scala 3 matrix legs.

**What a Scala 3 consumer can do today**, on either path: construct and pattern-match data classes and
sealed hierarchies (including exhaustiveness checking) with genuine `unapply` destructuring; call extension
functions with Scala 3 dot-syntax; call top-level functions/properties with no wrapper class; use
declaration-site variance, named and default arguments, operator overloading, companion factory patterns,
delegated and mutable properties, `internal` visibility, context parameters, `fun interface`/SAM conversion,
and function-typed parameters/returns.

**What it cannot do yet:** [`.planning/FEATURE-PARITY.md`](.planning/FEATURE-PARITY.md) is the authoritative,
continuously-updated per-construct tracker; [`docs/FEATURE_PARITY.md`](docs/FEATURE_PARITY.md) is the
higher-level delivery-mechanism status (shipped, deferred, in progress, known gaps — including Mill and
scala-cli, neither of which has automatic Kettle support yet).
[`ARROW-COVERAGE-BASELINE.md`](kettle-compiler-plugin/src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md) is the
measured, per-construct list specifically for real vendored Arrow (a ratcheted regression test, not just documentation).

Run it yourself:

```bash
./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.Arrow*" -PscalaTestVersion=3.3.8
cd examples/feature-showcase && ./run.sh     # or examples/arrow-showcase
```

## Status

- **v1.0 "Kotlin-to-Scala 3 TASTY Bridge"** — shipped 2026-08-28 (Phases 1-10): the author-side path,
  end-to-end, validated against real Arrow.
- **v1.1 "Extended Kotlin Fidelity"** — shipped 2026-09-04 (Phases 11-18): deepened author-side fidelity
  (default arguments, value classes, generic-constructor inference, `typealias`, interface delegation, inner
  classes).
- **v1.2 "Consumer-Side TASTY Generation"** — shipped 2026-09-06 (Phases 19-24): the consumer-side path,
  a new metadata-based front end, and Gradle artifact-transform delivery — validated against real published
  Arrow with zero Kettle in Arrow's own build.
- **v1.3 "Build-Tool Delivery Beyond Gradle"** — in progress (Phases 25-29): extends consumer-side delivery
  past Gradle. Shared classifier/cache module and sbt/Mill scope-lock spikes shipped (Phases 25-26); sbt
  delivery measured fully passing (Phase 27, see [`docs/FEATURE_PARITY.md`](docs/FEATURE_PARITY.md) for a
  live bookkeeping note); Mill delivery (Phase 28) and the scala-cli honest answer (Phase 29) not yet
  started.

See [`.planning/MILESTONES.md`](.planning/MILESTONES.md) for the full milestone history,
[`.planning/ROADMAP.md`](.planning/ROADMAP.md) for the current phase-by-phase state, and
[`.planning/RETROSPECTIVE.md`](.planning/RETROSPECTIVE.md) for what was learned shipping v1.0.
