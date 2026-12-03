# Usage

A practical adoption guide — one subsection per build tool that currently has a working delivery path. Every
snippet below is copied from a real, tested fixture (never invented), with its source file named so you can
verify it yourself. See [`overview.md`](overview.md) for why each mechanism looks the way it does, and
[`features.md`](features.md) for what is supported and [`unsupported-constructs.md`](unsupported-constructs.md) for what is not.

**What works today:** Gradle, author-side (a Kotlin library you build with Kettle in its own project).
Gradle, consumer-side (a Scala 3 project depends on someone else's already-published, plain Kotlin jar).
sbt, consumer-side and Mill, consumer-side (the same, via sbt or Mill instead of Gradle). scala-cli, via a
documented and proven manual redirect through sbt or Mill (see the last section).

**What does not exist yet:** automatic, in-process scala-cli integration — this will never exist, and the
architectural reason is given below. See [`features.md`](features.md) for what is supported.

---

## Gradle, author-side — you control the Kotlin library's build

Use this when *you* are writing the Kotlin library and want it to be natively consumable from Scala 3.

Apply the `com.halotukozak.kettle` plugin alongside the ordinary Kotlin Gradle plugin
(`kettle-gradle-plugin/src/test/kotlin/halotukozak/kettle/gradle/support/KettleSampleProject.kt`, the real fixture
`KettleGradlePluginFunctionalTest` builds and runs):

```kotlin
// build.gradle.kts
plugins {
    kotlin("jvm") version "2.4.0"
    id("com.halotukozak.kettle") version "1.0.0"
}

kotlin {
    jvmToolchain(21)
}
```

That's it — no other configuration block. Every JVM Kotlin compilation in the project now also emits a
`.tasty` file alongside each `.class` file, and a post-compile task patches the class files with the
attributes scalac's TASTy loader needs. Building the jar (`./gradlew jar`) produces a jar a Scala 3 project
can depend on directly.

**What a Scala 3 consumer sees**, once they add your jar as a plain dependency: real case classes with
`copy`/`unapply`, exhaustive `match` over sealed hierarchies, extension-method dot-syntax, named/default
arguments, `object`/companion linkage — see [`features.md`](features.md) for the full construct
table. No configuration or plugin is required on the *consumer's* side for this path — the TASTy is baked
into the jar you publish.

## Gradle, consumer-side — you depend on someone else's plain Kotlin jar

Use this when you are a Scala 3 project and want to consume an already-published Kotlin library whose author
never used Kettle — e.g. real published `io.arrow-kt:arrow-core`.

Apply `com.halotukozak.kettle.consumer` alongside the ordinary `scala` plugin and add the Kotlin library as a completely
normal dependency
(`kettle-gradle-plugin/src/test/kotlin/halotukozak/kettle/gradle/support/KettleConsumerSampleProject.kt::writeArrow`,
the real fixture `ArrowTransformAcceptanceTest` builds and runs against real published Arrow):

```kotlin
// build.gradle.kts
plugins {
    scala
    id("com.halotukozak.kettle.consumer") version "1.0.0"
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
`com.halotukozak.kettle.consumer` plugin registers a Gradle artifact transform that intercepts both `compileClasspath` and
`runtimeClasspath`, substituting a Kettle-derived (TASTy-carrying) jar in place of the original wherever the
original jar carries Kotlin `@Metadata` and is not itself a Kotlin runtime jar (`kotlin-stdlib` and friends
pass through unchanged). The substitution is transparent — `./gradlew compileScala` and normal execution
just work, with derived jars cached by Gradle's own transform cache keyed on `(jar content, Kettle version,
Scala version)`.

If your project never applies the `scala` plugin, `com.halotukozak.kettle.consumer` is inert — safe to have present in a
multi-module build where only some subprojects are Scala.

## sbt, consumer-side

Use this for the identical consumer-side scenario as above, from an sbt build instead of Gradle.

Add exactly one line to `project/plugins.sbt`
(`kettle-gradle-plugin/src/test/kotlin/halotukozak/kettle/gradle/spike/SbtPluginFixture.kt`, the real harness every
`SbtPlugin*Test` in that package drives against a real `sbt` launcher):

```scala
// project/plugins.sbt
addSbtPlugin("com.halotukozak" % "kettle-sbt-plugin" % "1.0.0")
```

Then depend on the Kotlin library as an ordinary `libraryDependencies` entry — no other Kettle-specific
setting is needed (`SbtPluginFixture.kt::writeDataEnumConsumer`'s real minimal shape, adapted here for a
published-library scenario the way `SbtPluginArrowValidationTest` exercises against real Arrow):

```scala
// build.sbt
ThisBuild / scalaVersion := "3.9.0"
name := "my-consumer"

libraryDependencies ++= Seq(
  "io.arrow-kt" % "arrow-core-jvm" % "2.2.3",
  "org.http4k" % "http4k-core" % "6.58.0.0",
  "org.jetbrains.kotlin" % "kotlin-stdlib" % "2.4.0"
)
```

(`arrow-core-jvm` rather than the plain `arrow-core` coordinate: sbt/Ivy has no Gradle-style variant
selection, so an sbt consumer names the JVM artifact directly — the same published jar Gradle's own variant
resolution selects to automatically. `kotlin-stdlib` is listed because Arrow declares it as a runtime-only
dependency, so it is absent from the compile classpath, while Arrow's derived TASTy refers to
`kotlin.jvm.functions.FunctionN`, which scalac must see; the Gradle sample project adds it for the same reason.)

The plugin (`allRequirements`-triggered, so applying it needs nothing beyond the one `addSbtPlugin` line
above) substitutes the derived jar on both `Compile` and `Runtime` classpaths automatically. Derivation runs
in a genuine forked subprocess and is cached on disk via `kettle-consumer-support`'s `DerivedJarCache` (a
second consecutive build is a no-op — proven by identical file mtimes across runs, not inferred from wall-
clock speed alone). If you need `run`'s execution to happen in a forked JVM (recommended, and required for
the classpath substitution to reach it — see `../contributing/architecture.md`), set:

```scala
Compile / run / fork := true
```

**Overriding defaults**, all optional (`KettlePlugin.scala`'s `autoImport` settings):

| Setting / env var | Purpose | Default |
|---|---|---|
| `kettleToolRepo` setting / `KETTLE_TOOL_REPO` env / `-Dkettle.tool.repo` | resolver URL `com.halotukozak:kettle-consumer` (the tool artifact) resolves from | the repo the plugin itself was published from |
| `kettleCacheRoot` setting / `KETTLE_CACHE_DIR` env / `-Dkettle.cache.dir` | on-disk `DerivedJarCache` root | `<user.home>/.kettle/consumer-cache` |

**Scope note:** targets **sbt 1.x only**. sbt 1.x and sbt 2.x plugin artifacts are mutually incompatible: a real
sbt-1.x-published plugin (cross-suffixed `_2.12_1.0`) fails to resolve under a real sbt 2.x consumer, which
requests an entirely different cross-suffix (`_sbt2_3`). If your build runs on sbt 2.x, this plugin is
not available to you today; sbt 2.x support is an unscoped candidate for a future milestone, not something
currently in progress.

**Distribution note:** `kettle-sbt-plugin` is not yet published to Maven Central or any public sbt plugin
registry — today it exists only in the project's own local test repository. This is a packaging/distribution
gap, not a functional one; the plugin itself is proven working end-to-end against real published Arrow (see
`features.md`).

## Mill, consumer-side

Use this for the identical consumer-side scenario as above, from a Mill build instead of Gradle or sbt.
Targets **Mill 1.1.10** (`.mill-version` → `1.1.10-jvm`).

Add the plugin as a build-level dependency via two header lines and mix the trait into your module
(`kettle-gradle-plugin/src/test/kotlin/halotukozak/kettle/gradle/spike/MillPluginFixture.kt`, the real harness every
`MillPlugin*Test` in that package drives against a real self-bootstrapped Mill 1.1.10):

```scala
// build.mill
//| mvnDeps: ["com.halotukozak:kettle-mill-plugin_mill1_3:1.0.0"]
package build

import mill.*
import mill.scalalib.*
import halotukozak.kettle.mill.KettleModule

object myConsumer extends ScalaModule, KettleModule {
  def scalaVersion = "3.9.0"
  def mvnDeps = Seq(mvn"io.arrow-kt:arrow-core-jvm:2.2.3")
}
```

That is the whole configuration — one header line, one mixin. `KettleModule` overrides both
`compileClasspath` and `runClasspath`, substituting the Kettle-derived (TASTy-carrying) jar wherever the
resolved entry carries Kotlin `@Metadata` and is not itself a Kotlin runtime jar. Derivation runs in a
genuine out-of-process fork (proven to hold even across Mill's persistent daemon) and every derived entry
is a `.dest`-rooted `PathRef`, so Mill's own task cache makes a second consecutive build a no-op.

**Overriding defaults**, all optional: `kettleToolRepo` / `kettleCacheRoot` overrides on the module, or the
`KETTLE_TOOL_REPO` / `KETTLE_CACHE_DIR` environment variables.

**Distribution note:** like `kettle-sbt-plugin`, `kettle-mill-plugin` is not yet published to Maven Central
or any public registry — today it exists only in the project's own local test repository. A
packaging/distribution gap, not a functional one (see [`features.md`](features.md)).

## scala-cli — no automatic integration, ever

scala-cli exposes **no post-resolution extension point of any kind** — this is an architectural fact, not a
gap that more engineering time closes. There is no `--plugin`
or hook mechanism in scala-cli that runs after dependency resolution and before compilation, the exact point
every other delivery layer hooks. Kettle will not ship a scala-cli plugin.

The honest answer is a manual redirect: run `scala-cli export --power --sbt` (or `scala-cli export --power --mill`) to
materialize your scala-cli project as a real sbt or Mill project, then apply the corresponding Kettle plugin
documented above to the exported project.

**This redirect is proven, not theoretical.**
`kettle-gradle-plugin/src/test/kotlin/halotukozak/kettle/gradle/spike/ScalaCliExportSbtTest.kt` and
`ScalaCliExportMillTest.kt` are the real harnesses: on every test run each drives a real `scala-cli export`,
then a real sbt / Mill compile and a real forked-JVM run of a TASTy-only Kotlin-consuming construct
(`KETTLE-SCALACLI-RUN=8` / `KETTLE-SCALACLI-MILL-RUN=8`). Note that `scala-cli export` is flagged
**experimental by scala-cli itself** — that is scala-cli's own caveat, not Kettle's, and its exact output
shape may shift between scala-cli releases.

### sbt redirect

```bash
scala-cli export --power --sbt -o exported-sbt .
cd exported-sbt
```

Then three edits:

1. `project/build.properties` → `sbt.version=1.10.7`. scala-cli's own export pins a newer sbt major
   (scala-cli 1.16.0 exports `sbt.version=2.0.1`); sbt 1.x and 2.x plugin artifacts are mutually
   incompatible, so the Kettle plugin cannot resolve under sbt 2.x. This is an sbt-major mismatch to fix by
   hand, not a Kettle bug.
2. create `project/plugins.sbt` (the export does not produce one) containing
   `addSbtPlugin("com.halotukozak" % "kettle-sbt-plugin" % "1.0.0")`.
3. append `Compile / run / fork := true` to `build.sbt` — required for the classpath substitution to reach
   `run`'s forked JVM, and not something the export carries over.

Then `sbt compile run` works. Your `//> using dep` Kotlin dependency and any `//> using repository`
directive survive the export untouched — nothing needs re-declaring.

### Mill redirect

```bash
scala-cli export --power --mill -o exported-mill .
cd exported-mill
```

Then four edits:

1. `.mill-version` → `1.1.10-jvm` (the export's own default is `1.1.7`, an older patch than the `1.1.10` that
   `kettle-mill-plugin` is tested against). The exported `mill` launcher is the generic self-bootstrapping script and picks up whatever
   `.mill-version` names, so no separate launcher download is needed.
2. add the `//| mvnDeps: [...]` header line, the `import halotukozak.kettle.mill.KettleModule` line and the
   `KettleModule` mixin, per the Mill section above.
3. rewrite the generated `repositories` override (if the export produced one for a custom
   `//> using repository` directive) to the function-call form with plain URI strings:
   `override def repositories = super.repositories() ++ Seq("<uri>")`. scala-cli's export template emits a
   `coursier.maven.MavenRepository(...)` form that does not compile against Mill 1.1.10.
4. give the module an explicit `def mainClass = Some("...")` — scala-cli's `@main` top-level function has no
   Mill entry-point wiring.

This is a one-time, mechanical conversion. Kettle will not ship a scala-cli plugin — a scala-cli-native
wrapper would need demonstrated demand to justify building, and nothing is in progress today.

## Kotlin reflection (`kotlin-reflect`) from Scala

This applies to every delivery path above. Kettle patches the Kotlin library's `.class` files in place and
never touches their `@kotlin.Metadata`, so Kotlin's own reflection API works from a Scala 3 consumer exactly
as it does from a Java one. Kettle adds no reflection layer of its own.

**Works with no extra dependency**, using only the `kotlin-stdlib` the Kotlin library already brings:

- `KClass`: `simpleName`, `qualifiedName`, `.java`, `isInstance(...)`
- property references (`KProperty0`, `KProperty1`, `KMutableProperty0`, ...): `.get(...)`, `.name`
- function references: a direct `.invoke(...)` call-through

**Needs `kotlin-reflect` on your runtime classpath:** the rich introspection surface, meaning `KClass.members`,
`KCallable.parameters`, `KCallable.returnType`, `.call(...)`, `.callBy(...)` and anything else that enumerates
a class's declarations. These calls compile without the jar, because the API types live in `kotlin-stdlib`,
but throw `kotlin.jvm.KotlinReflectionNotSupportedError` at runtime when it is missing.

To use the rich surface, add `org.jetbrains.kotlin:kotlin-reflect` to your Scala project as an ordinary
runtime dependency, at the same version as the `kotlin-stdlib` already on your classpath. This is exactly
what a Java project consuming a Kotlin library does. Declare it like any other dependency in the sections
above (`implementation(...)` in Gradle, `libraryDependencies +=` in sbt, `mvnDeps` in Mill). The
consumer-side plugins treat `kotlin-reflect` as a Kotlin runtime jar and pass it through unchanged
(`kettle-consumer-support/src/main/kotlin/halotukozak/kettle/consumer/support/KotlinJarClassifier.kt`).

From Scala, Kotlin properties surface as Java-style getters: `simpleName` is `getSimpleName`, `members` is
`getMembers`, `parameters` is `getParameters`, `returnType` is `getReturnType`, `name` is `getName`. The
consumer below is run both with and without the jar against a Kettle-derived
`class Box(val value: Int) { val doubled: Int get() = value * 2; fun triple(): Int = value * 3 }`
(`kettle-compiler-plugin/src/test/kotlin/halotukozak/kettle/plugin/KReflectRichSurfaceAcceptanceTest.kt`):

```scala
import scala.jdk.CollectionConverters.*

object RichConsumer:
  private def boxClass: kotlin.reflect.KClass[Box] = kotlin.jvm.JvmClassMappingKt.getKotlinClass(classOf[Box])

  def light: String =
    val k = boxClass
    k.getSimpleName + "|" + k.isInstance(new Box(2))

  def rich: String =
    val k = boxClass
    val members = k.getMembers.asScala.toList
    val names = members.map(_.getName).sorted.mkString(",")
    val triple = members.find(_.getName == "triple").get
    val box = new Box(5)
    val called = triple.call(box)
    val calledBy = triple.callBy(java.util.Map.of[kotlin.reflect.KParameter, AnyRef](triple.getParameters.get(0), box))
    names + "|" + triple.getParameters.size + "|" + triple.getReturnType + "|" + called + "|" + calledBy
```

`light` returns `Box|true` with or without the jar. `rich` returns
`doubled,equals,hashCode,toString,triple,value|1|kotlin.Int|15|15` with the jar, and throws
`KotlinReflectionNotSupportedError` without it.

**`KFunction1`, `KFunction2`, ...-typed members.** `KFunction0`, `KFunction1` and so on exist only inside the
Kotlin compiler; there is no class file for any of them. A Kotlin member declared as, say,
`KFunction1<Int, Int>` therefore appears to Scala as the arity-less `kotlin.reflect.KFunction[Int]`, keeping
only the return type. To call it, cast to the matching function interface
(`kettle-compiler-plugin/src/test/kotlin/halotukozak/kettle/plugin/KReflectTypeAcceptanceTest.kt`):

```scala
val f1: kotlin.reflect.KFunction[Int] = FunctionHandles.squareRef
val r1 = f1.asInstanceOf[kotlin.jvm.functions.Function1[Int, Int]].invoke(7)
```

## Calling Kotlin builder lambdas (e.g. Arrow's `Raise` DSL) from Scala

Kotlin builder-style APIs that take a callback typed with declaration-site variance — Arrow's `Raise` DSL
(`either`, `recover`, `eagerEffect`, ...) is the real-world example — need three things from a Scala 3
caller that an ordinary method call doesn't, all proven against real published Arrow
(`kettle-testkit/src/test/kotlin/halotukozak/kettle/testkit/consumer/ArrowConsumerProofTest.kt`):

1. **Pass an un-annotated lambda literal.** Kotlin's declaration-site variance makes kotlinc emit a
   doubly-wildcarded signature for the callback parameter, e.g.
   `Function1<? super Raise<? super Error>, ? extends A>`. Scala 3's SAM conversion accepts a bare
   `raise => ...` literal against that signature but rejects one with an explicit parameter type.
2. **Give explicit type arguments to an overloaded builder family.** `recover`'s real overload family spans
   sync/suspend/curried variants; without `recover[String, Int](...)`, Scala 3's overload resolution can
   pick the wrong candidate.
3. **Call the derived package member, never a bare `XxxKt` class.** Kettle's derived jar keeps the real,
   original `RaiseKt.class` alongside its own new `RaiseKt$package$.class` facade. Importing `RaiseKt` and
   calling `RaiseKt.member(...)` resolves to the real, un-derived class through ordinary Java/Kotlin
   interop and bypasses Kettle entirely — this matters most for a `kotlin.Result` return, which looks
   "broken" only because the wrong, un-boxed method ran.

```scala
import arrow.core.raise.ensure

val positive: Either[String, Int] =
  arrow.core.raise.either(raise => {
    raise.ensure(n >= 0, () => "negative: " + n)
    n
  })
val recovered: Int = arrow.core.raise.recover[String, Int](raise => { raise.ensure(false, () => "boom"); 1 }, e => e.length)
```

## Worked example

[`examples/consumer-showcase`](../../examples/consumer-showcase/README.md) is a real, runnable end-to-end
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

## Configuration

Most builds need no settings: the Gradle plugins and the sbt and Mill integrations work with their defaults. These two apply to
the consumer-side sbt plugin and the Mill module. The Gradle plugins have no equivalent: the author-side plugin has no
configuration block, and the consumer-side plugin keeps derived jars in Gradle's own transform cache.

| Name | What it controls | Default | Where it applies |
|---|---|---|---|
| `kettleCacheRoot` setting, `KETTLE_CACHE_DIR` environment variable, `-Dkettle.cache.dir` system property | the directory of the on-disk `DerivedJarCache` that holds derived jars | `<user.home>/.kettle/consumer-cache` | sbt (`kettleCacheRoot` setting), Mill (`kettleCacheRoot` on the module) |
| `kettleToolRepo` setting, `KETTLE_TOOL_REPO` environment variable, `-Dkettle.tool.repo` system property | the repository URL the `kettle-consumer` tool artifact resolves from; an empty value adds no repository | a default built into the plugin (`KettleBuildInfo.defaultToolRepo`) | sbt (`kettleToolRepo` setting), Mill (`kettleToolRepo` on the module) |

The value comes from the environment variable if it is set, otherwise from the system property, otherwise from the default.

The Kotlin and Scala 3 versions are your own: Kettle reads the Kotlin jars on your classpath and the Scala 3 version your build
already uses. Which combinations are tested is in [`COMPATIBILITY.md`](../COMPATIBILITY.md).

## Troubleshooting

### A declaration is missing from the Scala side

Kettle refuses a construct it cannot translate by leaving that one declaration out and reporting a located line; the rest of the
module still derives. On the author-side compiler plugin the report is a compiler `WARNING`, on the consumer-side path it lands in
the `mapperUnsupported` list of the derivation result. [`unsupported-constructs.md`](unsupported-constructs.md) shows the exact
line for each category, explains how to read the bracketed tail, and says what each refusal would take to lift.

### Which dependencies Kettle would substitute

`kettleDoctor` prints, for the compile and runtime classpaths, which dependencies Kettle would substitute and which it would skip,
and why. It is read-only: it never derives anything.

| Build tool | Command | Applies to |
|---|---|---|
| Gradle | `./gradlew kettleDoctor` | projects with `com.halotukozak.kettle.consumer` applied |
| sbt | `sbt kettleDoctor` | projects with the sbt plugin |
| Mill | `mill <module>.kettleDoctor` | modules that mix in `KettleModule` |

### A fix does not seem to show up

A stale local derived-jar cache can hide a fix that has already landed. Clear `~/.kettle/consumer-cache` (or the directory set by
`kettleCacheRoot`) and build again. This cache is used by sbt and Mill; Gradle keeps derived jars in its own transform cache.

### Known rough edges

[`unsupported-constructs.md`](unsupported-constructs.md#known-rough-edges) lists the rough edges known today: Arrow `Raise`-DSL
members, Scala-constructed `Option` and `Either` values passed into Kotlin code that tests `is None` or `is Left`, and
for-comprehensions over a bare extension-name import.
