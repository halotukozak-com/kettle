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

All versions live in `gradle/libs.versions.toml`. Version ranges are not permitted anywhere in the catalog: a range
would let JUnit resolve to a 6.x release, and neither kctfork nor the Kotlin test framework are verified against JUnit 6
yet.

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
./gradlew build                                   # default leg (Scala 3 3.8.4)
./gradlew build -PscalaTestVersion=3.3.8          # LTS floor leg, same as CI
./gradlew :kettle-testkit:test                    # harness only
./gradlew :kettle-model:checkModelPurity          # INFRA-04 dependency guard
```

Gradle 9.6.1's daemon needs a supported JDK to run on; on this machine
`export JAVA_HOME=$(/usr/libexec/java_home -v 25)` (or `-v 21`) was needed before invoking the wrapper during Phase 1.
Compilation and tests themselves always run on the JDK 21 toolchain regardless of which JDK launches Gradle.

## CI

`.github/workflows/ci.yml` runs the full build and test suite on both Scala 3 legs (3.3.8 and 3.8.4) for every push and
pull request.

## TASTY version target

Kettle emits TASTY **28.3-0** (the version stamped by Scala 3.3.8, the LTS floor), which is readable by every Scala 3
compiler from 3.3.8 upward. See [docs/tasty-version-target.md](docs/tasty-version-target.md).

## Status

Phases 1-2 complete (scaffold + verification harness; standalone TASTY emitter core). Kotlin IR extraction and core type
mapping start in Phase 3.
