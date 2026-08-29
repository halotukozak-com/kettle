# Kettle

Kettle is a Kotlin compiler plugin that emits Scala 3 TASTY so a Scala 3 project can depend on a Kotlin library and have
`scalac` typecheck it directly from the generated TASTY, with no Java-interop fallback.

## Modules

| Module                   | Role                                                                                        | Dependency rule                                                                           |
|--------------------------|---------------------------------------------------------------------------------------------|-------------------------------------------------------------------------------------------|
| `kettle-model`           | Language-neutral intermediate representation plus the Scala 3 tree model.                   | Zero compiler/Scala dependencies, enforced by `./gradlew :kettle-model:checkModelPurity`. |
| `kettle-mapper`          | Pure Kotlin-to-Scala3 semantic translation over `kettle-model`.                             | Depends only on `kettle-model`.                                                           |
| `kettle-tasty-emitter`   | TASTY writer built on `tasty-core`.                                                         | Consumes the Scala 3 tree model, produces `.tasty` bytes.                                 |
| `kettle-compiler-plugin` | `CompilerPluginRegistrar` + `IrGenerationExtension` that drives the emitter from Kotlin IR. | `kotlin-compiler` is `compileOnly`.                                                       |
| `kettle-gradle-plugin`   | Gradle wiring for applying the compiler plugin to a Kotlin build.                           | References the compiler plugin by Maven coordinates only, never as a project dependency.  |
| `kettle-testkit`         | Three-tier verification harness (structural, semantic, real-compiler round trip).           | Used by every module's tests; not shipped.                                                |

## Toolchain and pinned versions

| Component           | Version         |
|---------------------|-----------------|
| Gradle              | 9.6.1 (wrapper) |
| JDK (toolchain)     | 21              |
| Kotlin              | 2.4.0           |
| Scala 3 — LTS floor | 3.3.8           |
| Scala 3 — latest    | 3.8.4           |
| tasty-query         | 1.8.0           |
| tasty-core          | 3.8.4           |
| JUnit Jupiter       | 5.14.4          |
| kctfork             | 0.13.0          |

Kotlin and Scala 3 versions live in `gradle.properties` as Gradle properties; everything else lives in
`gradle/libs.versions.toml`. Version ranges are not permitted in either file: a range would let JUnit resolve to a 6.x
release, and neither kctfork nor the Kotlin test framework are verified against JUnit 6 yet.

| Property (`gradle.properties`) | Drives                                                                                                                                                                                                      | Override                 |
|--------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|--------------------------|
| `kettleKotlinVersion`          | The Kotlin Gradle Plugin applied to every module, `kotlin-compiler` (compiler-plugin SPI + the compiler kctfork drives), `kotlin-gradle-plugin-api`, and the `kettle.kotlinVersion` fixture system property | `-PkotlinVersion=<X>`    |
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

## Running the build

```bash
./gradlew build                                   # default leg (kettleScalaLatestVersion)
./gradlew build -PscalaTestVersion=3.3.8          # LTS floor leg, same as CI
./gradlew build -PkotlinVersion=2.4.0             # override the Kotlin version for one invocation
./gradlew -q printResolvedVersions                # which Kotlin/Scala versions did this build resolve?
./gradlew :kettle-testkit:test                    # harness only
./gradlew :kettle-model:checkModelPurity          # INFRA-04 dependency guard
```

Gradle 9.6.1's daemon needs a supported JDK to run on; on this machine
`export JAVA_HOME=$(/usr/libexec/java_home -v 25)` (or `-v 21`) was needed before invoking the wrapper during Phase 1.
Compilation and tests themselves always run on the JDK 21 toolchain regardless of which JDK launches Gradle.

## CI

`.github/workflows/ci.yml` runs the full build and test suite on both Scala 3 legs for every push and pull request. The
matrix is generated at run time from `kettleScalaLtsVersion`/`kettleScalaLatestVersion` in
`gradle.properties` rather than duplicated in YAML, and a guard step fails the build if any Kotlin or Scala 3 version
literal reappears in a build file, the version catalog, or the workflow itself.

## TASTY version target

Kettle emits TASTY **28.3-0** (the version stamped by Scala 3.3.8, the LTS floor), which is readable by every Scala 3
compiler from 3.3.8 upward. See [docs/tasty-version-target.md](docs/tasty-version-target.md).

## Real-world validation

Kettle is validated against a pinned subset of real `arrow-core` source — Arrow 2.2.3, vendored at
`kettle-compiler-plugin/src/test/resources/arrow/`, with full provenance in that directory's `ARROW-PIN.md` — not only
synthetic per-feature fixtures. A second, standalone example — [`examples/feature-showcase/`](examples/feature-showcase/README.md)
— demonstrates every shipped Kotlin construct end to end (real kotlinc → real Kettle plugin → real `scalac` → real JVM
execution) against Kettle's own feature surface rather than a third-party library; a third,
[`examples/arrow-showcase/`](examples/arrow-showcase/README.md), does the same against real Arrow.

**What a Scala 3 consumer can do today** against a Kotlin library built with Kettle: construct and pattern-match data
classes and sealed hierarchies (including exhaustiveness checking) with genuine `unapply` destructuring; call extension
functions with Scala 3 dot-syntax; call top-level functions/properties with no wrapper class; use declaration-site
variance, named and (trailing-run) default arguments, operator overloading, companion factory patterns, delegated and
mutable properties, `internal` visibility, context parameters, `fun interface`/SAM conversion, and function-typed
parameters/returns. A real, Gradle-built Kotlin jar can be added as an ordinary dependency and resolved by `scalac`
directly from its generated TASTY, with no Java-interop fallback.

**What it cannot do yet:** [`.planning/FEATURE-PARITY.md`](.planning/FEATURE-PARITY.md) is the authoritative,
continuously-updated tracker — every Kotlin construct, its Scala 3 target shape, and its current status (shipped /
partial / deferred / out of scope), with citations to the acceptance test proving each claim. Don't trust a summary
here to stay current; that file is the one source of truth. As of this writing the largest remaining gaps are
`@JvmInline value class`/unsigned primitives and reified generics (both safely refused with a diagnostic rather than
silently broken) and full mutable-property/generic-constructor edge cases — see that file for specifics.
[`ARROW-COVERAGE-BASELINE.md`](kettle-compiler-plugin/src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md) is the
measured, per-construct list specifically for real vendored Arrow (a ratcheted regression test, not just documentation).

Run it yourself:

```bash
./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.Arrow*" -PscalaTestVersion=3.3.8
cd examples/feature-showcase && ./run.sh     # or examples/arrow-showcase
```

## Status

v1.0 shipped (Phases 1-10: scaffold, TASTY emitter core, IR extraction, core type mapping, data classes/enums, sealed
hierarchies, extension functions, method-body execution, real-world Arrow validation, context parameters/mirror
support). See [`.planning/MILESTONES.md`](.planning/MILESTONES.md) for the full milestone history and
[`.planning/RETROSPECTIVE.md`](.planning/RETROSPECTIVE.md) for what was learned shipping it.

Post-v1.0 work is ad-hoc gap-closure against [`.planning/FEATURE-PARITY.md`](.planning/FEATURE-PARITY.md), verified
the same real-pipeline way as every v1.0 requirement (real kotlinc → real Kettle plugin → real `scalac` → real JVM
execution, both the LTS-floor and latest Scala 3 legs) — not a formal phase/milestone cycle until
`/gsd:new-milestone` defines the next one.
