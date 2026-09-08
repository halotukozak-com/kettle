# Usage

A practical adoption guide — one subsection per build tool that currently has a working delivery path. Every
snippet below is copied from a real, tested fixture (never invented), with its source file named so you can
verify it yourself. See [`ARCHITECTURE.md`](ARCHITECTURE.md) for why each mechanism looks the way it does, and
[`FEATURE_PARITY.md`](FEATURE_PARITY.md) for what is validated versus deferred versus not started.

**What works today:** Gradle, author-side (a Kotlin library you build with Kettle in its own project).
Gradle, consumer-side (a Scala 3 project depends on someone else's already-published, plain Kotlin jar). sbt,
consumer-side (the same, via sbt instead of Gradle).

**What does not exist yet:** Mill (planned, Phase 28 — not started). scala-cli automatic integration (will
never exist — no post-resolution extension point; a documented manual redirect is planned for Phase 29, not
yet written). See `FEATURE_PARITY.md` for the exact requirement IDs and gate evidence behind every claim
below.

---

## Gradle, author-side — you control the Kotlin library's build

Use this when *you* are writing the Kotlin library and want it to be natively consumable from Scala 3.

Apply the `dev.kettle` plugin alongside the ordinary Kotlin Gradle plugin
(`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleSampleProject.kt`, the real fixture
`KettleGradlePluginFunctionalTest` builds and runs):

```kotlin
// build.gradle.kts
plugins {
    kotlin("jvm") version "2.4.0"
    id("dev.kettle") version "<kettle-version>"
}

kotlin {
    jvmToolchain(21)
}
```

That's it — no other configuration block. Every JVM Kotlin compilation in the project now also emits a
`.tasty` file alongside each `.class` file, and a post-compile task patches the class files with the
attributes scalac's TASTY loader needs. Building the jar (`./gradlew jar`) produces a jar a Scala 3 project
can depend on directly.

**What a Scala 3 consumer sees**, once they add your jar as a plain dependency: real case classes with
`copy`/`unapply`, exhaustive `match` over sealed hierarchies, extension-method dot-syntax, named/default
arguments, `object`/companion linkage — see [`FEATURE_PARITY.md`](FEATURE_PARITY.md) for the full construct
table. No configuration or plugin is required on the *consumer's* side for this path — the TASTY is baked
into the jar you publish.

## Gradle, consumer-side — you depend on someone else's plain Kotlin jar

Use this when you are a Scala 3 project and want to consume an already-published Kotlin library whose author
never used Kettle — e.g. real published `io.arrow-kt:arrow-core`.

Apply `dev.kettle.consumer` alongside the ordinary `scala` plugin and add the Kotlin library as a completely
normal dependency
(`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleConsumerSampleProject.kt::writeArrow`,
the real fixture `ArrowTransformAcceptanceTest` builds and runs against real published Arrow):

```kotlin
// build.gradle.kts
plugins {
    scala
    id("dev.kettle.consumer") version "<kettle-version>"
}

repositories {
    mavenCentral()
}

java {
    toolchain { languageVersion.set(JavaLanguageVersion.of(21)) }
}

scala {
    scalaVersion = "3.8.4"
}

dependencies {
    implementation("io.arrow-kt:arrow-core:2.2.3")
}
```

No `flatDir`/`repositories` block beyond your normal ones is required for a real Maven Central dependency —
the fixture above adds one only because its own Arrow jar is a locally-built test fixture, not a published
artifact. Nothing else changes: `implementation(...)` is an ordinary dependency declaration. The
`dev.kettle.consumer` plugin registers a Gradle artifact transform that intercepts both `compileClasspath` and
`runtimeClasspath`, substituting a Kettle-derived (TASTY-carrying) jar in place of the original wherever the
original jar carries Kotlin `@Metadata` and is not itself a Kotlin runtime jar (`kotlin-stdlib` and friends
pass through unchanged). The substitution is transparent — `./gradlew compileScala` and normal execution
just work, with derived jars cached by Gradle's own transform cache keyed on `(jar content, Kettle version,
Scala version)`.

If your project never applies the `scala` plugin, `dev.kettle.consumer` is inert — safe to have present in a
multi-module build where only some subprojects are Scala.

## sbt, consumer-side

Use this for the identical consumer-side scenario as above, from an sbt build instead of Gradle.

Add exactly one line to `project/plugins.sbt`
(`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtPluginFixture.kt`, the real harness every
`SbtPlugin*Test` in that package drives against a real `sbt` launcher):

```scala
// project/plugins.sbt
addSbtPlugin("dev.kettle" % "kettle-sbt-plugin" % "<kettle-version>")
```

Then depend on the Kotlin library as an ordinary `libraryDependencies` entry — no other Kettle-specific
setting is needed (`SbtPluginFixture.kt::writeDataEnumConsumer`'s real minimal shape, adapted here for a
published-library scenario the way `SbtPluginArrowValidationTest` exercises against real Arrow):

```scala
// build.sbt
ThisBuild / scalaVersion := "3.8.4"
name := "my-consumer"

libraryDependencies += "io.arrow-kt" % "arrow-core-jvm" % "2.2.3"
```

(`arrow-core-jvm` rather than the plain `arrow-core` coordinate: sbt/Ivy has no Gradle-style variant
selection, so an sbt consumer names the JVM artifact directly — the same published jar Gradle's own variant
resolution selects to automatically.)

The plugin (`allRequirements`-triggered, so applying it needs nothing beyond the one `addSbtPlugin` line
above) substitutes the derived jar on both `Compile` and `Runtime` classpaths automatically. Derivation runs
in a genuine forked subprocess and is cached on disk via `kettle-consumer-support`'s `DerivedJarCache` (a
second consecutive build is a no-op — proven by identical file mtimes across runs, not inferred from wall-
clock speed alone). If you need `run`'s execution to happen in a forked JVM (recommended, and required for
the classpath substitution to reach it — see `ARCHITECTURE.md`), set:

```scala
Compile / run / fork := true
```

**Overriding defaults**, all optional (`KettlePlugin.scala`'s `autoImport` settings):

| Setting / env var | Purpose | Default |
|---|---|---|
| `kettleToolRepo` setting / `KETTLE_TOOL_REPO` env / `-Dkettle.tool.repo` | resolver URL `dev.kettle:kettle-consumer` (the tool artifact) resolves from | the repo the plugin itself was published from |
| `kettleCacheRoot` setting / `KETTLE_CACHE_DIR` env / `-Dkettle.cache.dir` | on-disk `DerivedJarCache` root | `<user.home>/.kettle/consumer-cache` |

**Scope note:** targets **sbt 1.x only**. sbt 1.x and sbt 2.x plugin artifacts are mutually incompatible —
measured directly (`.planning/phases/26-foundation-spikes-sbt-mill-scope-lock/26-SPIKE-VERDICT.md`, §2): a
real sbt-1.x-published plugin (cross-suffixed `_2.12_1.0`) fails to resolve under a real sbt 2.x consumer,
which requests an entirely different cross-suffix (`_sbt2_3`). If your build runs on sbt 2.x, this plugin is
not available to you today; sbt 2.x support is an unscoped candidate for a future milestone, not something
currently in progress.

**Distribution note:** `kettle-sbt-plugin` is not yet published to Maven Central or any public sbt plugin
registry — today it exists only in the project's own local test repository. This is a packaging/distribution
gap, not a functional one; the plugin itself is proven working end-to-end against real published Arrow (see
`FEATURE_PARITY.md`, SBT-04).

## Mill — not yet available

Mill delivery is planned as v1.3 Phase 28 and **has not started**. When it lands, the plan (per the measured
scope-lock verdict) is a `KettleConsumerModule`-style trait mixed into your Mill module, substituting
`mvnDeps` on both `compileClasspath` and `runClasspath` targets, targeting Mill `1.0.6`. Until then, there is
no Kettle support for Mill builds of any kind — do not assume a `kettle-mill-plugin` module or Mill
`build.mill` syntax works; none exists in this repository yet.

## scala-cli — no automatic integration, ever

scala-cli exposes **no post-resolution extension point of any kind** — this is a measured, architectural
finding (Phase 26's scope-lock research), not a gap that more engineering time closes. There is no `--plugin`
or hook mechanism in scala-cli that runs after dependency resolution and before compilation, the exact point
every other delivery layer hooks. Kettle will not ship a scala-cli plugin.

The intended, honest answer — planned as v1.3 Phase 29, **not yet written or proven end-to-end** — is: run
`scala-cli export --sbt` (or `--mill`) to materialize your scala-cli project as a real sbt or Mill project,
then apply the corresponding Kettle plugin documented above to the exported project. Until Phase 29 lands and
proves this concretely, treat it as the intended direction, not a validated recipe.
