# Usage

A practical adoption guide — one subsection per build tool that currently has a working delivery path. Every
snippet below is copied from a real, tested fixture (never invented), with its source file named so you can
verify it yourself. See [`ARCHITECTURE.md`](ARCHITECTURE.md) for why each mechanism looks the way it does, and
[`FEATURE_PARITY.md`](FEATURE_PARITY.md) for what is validated versus deferred versus not started.

**What works today:** Gradle, author-side (a Kotlin library you build with Kettle in its own project).
Gradle, consumer-side (a Scala 3 project depends on someone else's already-published, plain Kotlin jar).
sbt, consumer-side and Mill, consumer-side (the same, via sbt or Mill instead of Gradle). scala-cli, via a
documented and proven manual redirect through sbt or Mill (see the last section).

**What does not exist yet:** automatic, in-process scala-cli integration — this will never exist, and the
architectural reason is given below. See `FEATURE_PARITY.md` for the exact requirement IDs and gate
evidence behind every claim below.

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
    scalaVersion = "3.9.0"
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
ThisBuild / scalaVersion := "3.9.0"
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

**Scope note:** targets **sbt 1.x only**. sbt 1.x and sbt 2.x plugin artifacts are mutually incompatible: a real
sbt-1.x-published plugin (cross-suffixed `_2.12_1.0`) fails to resolve under a real sbt 2.x consumer, which
requests an entirely different cross-suffix (`_sbt2_3`). If your build runs on sbt 2.x, this plugin is
not available to you today; sbt 2.x support is an unscoped candidate for a future milestone, not something
currently in progress.

**Distribution note:** `kettle-sbt-plugin` is not yet published to Maven Central or any public sbt plugin
registry — today it exists only in the project's own local test repository. This is a packaging/distribution
gap, not a functional one; the plugin itself is proven working end-to-end against real published Arrow (see
`FEATURE_PARITY.md`, SBT-04).

## Mill, consumer-side

Use this for the identical consumer-side scenario as above, from a Mill build instead of Gradle or sbt.
Targets **Mill 1.0.6** (`.mill-version` → `1.0.6-jvm`).

Add the plugin as a build-level dependency via two header lines and mix the trait into your module
(`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/MillPluginFixture.kt`, the real harness every
`MillPlugin*Test` in that package drives against a real self-bootstrapped Mill 1.0.6):

```scala
// build.mill
//| mvnDeps: ["dev.kettle:kettle-mill-plugin_mill1_3:<kettle-version>"]
package build

import mill.*
import mill.scalalib.*
import dev.kettle.mill.KettleModule

object myConsumer extends ScalaModule, KettleModule {
  def scalaVersion = "3.9.0"
  def mvnDeps = Seq(mvn"io.arrow-kt:arrow-core-jvm:2.2.3")
}
```

That is the whole configuration — one header line, one mixin. `KettleModule` overrides both
`compileClasspath` and `runClasspath`, substituting the Kettle-derived (TASTY-carrying) jar wherever the
resolved entry carries Kotlin `@Metadata` and is not itself a Kotlin runtime jar. Derivation runs in a
genuine out-of-process fork (proven to hold even across Mill's persistent daemon) and every derived entry
is a `.dest`-rooted `PathRef`, so Mill's own task cache makes a second consecutive build a no-op.

**Overriding defaults**, all optional: `kettleToolRepo` / `kettleCacheRoot` overrides on the module, or the
`KETTLE_TOOL_REPO` / `KETTLE_CACHE_DIR` environment variables.

**Distribution note:** like `kettle-sbt-plugin`, `kettle-mill-plugin` is not yet published to Maven Central
or any public registry — today it exists only in the project's own local test repository. A
packaging/distribution gap, not a functional one (see `FEATURE_PARITY.md`, MILL-01..03).

## scala-cli — no automatic integration, ever

scala-cli exposes **no post-resolution extension point of any kind** — this is an architectural fact, not a
gap that more engineering time closes. There is no `--plugin`
or hook mechanism in scala-cli that runs after dependency resolution and before compilation, the exact point
every other delivery layer hooks. Kettle will not ship a scala-cli plugin.

The honest answer is a manual redirect: run `scala-cli export --sbt` (or `scala-cli export --mill`) to
materialize your scala-cli project as a real sbt or Mill project, then apply the corresponding Kettle plugin
documented above to the exported project.

**This redirect is proven, not theoretical.**
`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ScalaCliExportSbtTest.kt` and
`ScalaCliExportMillTest.kt` are the real harnesses: on every test run each drives a real `scala-cli export`,
then a real sbt / Mill compile and a real forked-JVM run of a TASTY-only Kotlin-consuming construct
(`KETTLE-SCALACLI-RUN=8` / `KETTLE-SCALACLI-MILL-RUN=8`). Note that `scala-cli export` is flagged
**experimental by scala-cli itself** — that is scala-cli's own caveat, not Kettle's, and its exact output
shape may shift between scala-cli releases.

### sbt redirect

```bash
scala-cli export --sbt -o exported-sbt .
cd exported-sbt
```

Then three edits:

1. `project/build.properties` → `sbt.version=1.10.7`. scala-cli's own export pins a newer sbt major
   (scala-cli 1.16.0 exports `sbt.version=2.0.1`); sbt 1.x and 2.x plugin artifacts are mutually
   incompatible, so the Kettle plugin cannot resolve under sbt 2.x. This is an sbt-major mismatch to fix by
   hand, not a Kettle bug.
2. create `project/plugins.sbt` (the export does not produce one) containing
   `addSbtPlugin("dev.kettle" % "kettle-sbt-plugin" % "<kettle-version>")`.
3. append `Compile / run / fork := true` to `build.sbt` — required for the classpath substitution to reach
   `run`'s forked JVM, and not something the export carries over.

Then `sbt compile run` works. Your `//> using dep` Kotlin dependency and any `//> using repository`
directive survive the export untouched — nothing needs re-declaring.

### Mill redirect

```bash
scala-cli export --mill -o exported-mill .
cd exported-mill
```

Then four edits:

1. `.mill-version` → `1.0.6-jvm` (the export's own default is `1.1.7`, a line `kettle-mill-plugin` does not
   target). The exported `mill` launcher is the generic self-bootstrapping script and picks up whatever
   `.mill-version` names, so no separate launcher download is needed.
2. add the `//| mvnDeps: [...]` header line, the `import dev.kettle.mill.KettleModule` line and the
   `KettleModule` mixin, per the Mill section above.
3. rewrite the generated `repositories` override (if the export produced one for a custom
   `//> using repository` directive) to the function-call form with plain URI strings:
   `override def repositories = super.repositories() ++ Seq("<uri>")`. scala-cli's export template emits a
   `coursier.maven.MavenRepository(...)` form that does not compile against Mill 1.0.6.
4. give the module an explicit `def mainClass = Some("...")` — scala-cli's `@main` top-level function has no
   Mill entry-point wiring.

This is a one-time, mechanical conversion. Kettle will not ship a scala-cli plugin — `SCALACLI-02`, a
scala-cli-native wrapper, is a v2 candidate gated on demonstrated demand, not in progress.

## Worked example

[`examples/consumer-showcase`](../examples/consumer-showcase/README.md) is a real, runnable end-to-end
reference for the sbt consumer-side path: one `addSbtPlugin` line, no producer-side step at all, and four
real, already-published, unmodified libraries pulled straight from Maven Central —
`org.http4k:http4k-core`, `org.jetbrains.kotlinx:kotlinx-datetime-jvm`, `com.squareup.okhttp3:okhttp-jvm`,
and `io.arrow-kt:arrow-core-jvm` — driving a small event-scheduling service with a real HTTP server and a
real HTTP client.

```bash
cd examples/consumer-showcase
./run.sh        # publishes Kettle locally, then builds and runs the example
./verify.sh     # asserts the expected output fragments
```

Its README also records what the exercise found — which constructs work for real today, and which are still
residual — kept current with the example itself rather than restated here.
