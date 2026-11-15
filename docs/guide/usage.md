# Usage

An adoption guide with one subsection per build tool that has a working delivery path. Every snippet comes from a
tested fixture, and the text names the source file so you can check it. [`overview.md`](overview.md) explains why
each mechanism looks the way it does. [`feature-parity.md`](feature-parity.md) lists what is validated, deferred and
not started.

**What works today:**

- Gradle, author-side: a Kotlin library you build with Kettle in its own project.
- Gradle, consumer-side: a Scala 3 project that depends on someone else's published, plain Kotlin jar.
- sbt and Mill, consumer-side: the same scenario from an sbt or Mill build.
- scala-cli, through a documented manual redirect via sbt or Mill (see the last section).

**What does not exist:** automatic, in-process scala-cli integration. It will never exist, for the architectural
reason given below. `feature-parity.md` holds the evidence behind each claim on this page.

---

## Gradle, author-side: you control the Kotlin library's build

Use this when you write the Kotlin library and want Scala 3 to consume it natively.

Apply the `com.halotukozak.kettle` plugin alongside the ordinary Kotlin Gradle plugin
(`kettle-gradle-plugin/src/test/kotlin/halotukozak/kettle/gradle/support/KettleSampleProject.kt`, the real fixture
`KettleGradlePluginFunctionalTest` builds and runs):

```kotlin
// build.gradle.kts
plugins {
    kotlin("jvm") version "<kotlin-version>"
    id("com.halotukozak.kettle") version "<kettle-version>"
}

kotlin {
    jvmToolchain(21)
}
```

The fixture takes `<kotlin-version>` from `kettleKotlinVersion` in `gradle.properties`; the tested Kotlin lines are in [`COMPATIBILITY.md`](../COMPATIBILITY.md). No other configuration block is needed. Every JVM Kotlin compilation in the project now also emits a `.tasty`
file next to each `.class` file, and a post-compile task patches the class files with the attributes that scalac's
TASTY loader needs. `./gradlew jar` produces a jar that a Scala 3 project can depend on directly.

**What a Scala 3 consumer sees** after adding your jar as a plain dependency: case classes with `copy` and
`unapply`, exhaustive `match` over sealed hierarchies, extension-method dot-syntax, named and default arguments, and
`object` and companion linkage. [`feature-parity.md`](feature-parity.md) has the full construct table. This path
needs no configuration or plugin on the consumer's side, because the jar you publish already carries the TASTY.

## Gradle, consumer-side: you depend on someone else's plain Kotlin jar

Use this when you have a Scala 3 project and want to consume a published Kotlin library whose author never used
Kettle, such as `io.arrow-kt:arrow-core`.

Apply `com.halotukozak.kettle.consumer` next to the `scala` plugin and add the Kotlin library as an ordinary
dependency. The sample comes from
`kettle-gradle-plugin/src/test/kotlin/halotukozak/kettle/gradle/support/KettleConsumerSampleProject.kt::writeArrow`,
the fixture that `ArrowTransformAcceptanceTest` builds and runs against published Arrow:

```kotlin
// build.gradle.kts
plugins {
    scala
    id("com.halotukozak.kettle.consumer") version "<kettle-version>"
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

A dependency from Maven Central needs no `flatDir` or extra `repositories` block. The fixture adds one only because
its Arrow jar is a locally built test fixture, not a published artifact. `implementation(...)` stays an ordinary
dependency declaration. The `com.halotukozak.kettle.consumer` plugin registers a Gradle artifact transform on both
`compileClasspath` and `runtimeClasspath`. The transform replaces each original jar with a Kettle-derived jar that
carries TASTY, whenever the original carries Kotlin `@Metadata` and is not itself a Kotlin runtime jar
(`kotlin-stdlib` and similar jars pass through unchanged). The substitution is transparent: `./gradlew compileScala`
and normal execution work as usual. Gradle's transform cache stores the derived jars, keyed on the jar content, the
Kettle version and the Scala version.

If a project never applies the `scala` plugin, `com.halotukozak.kettle.consumer` does nothing. You can keep it in a
multi-module build where only some subprojects use Scala.

## sbt, consumer-side

Use this for the same consumer-side scenario from an sbt build instead of Gradle.

Add one line to `project/plugins.sbt`. It comes from
`kettle-gradle-plugin/src/test/kotlin/halotukozak/kettle/gradle/spike/SbtPluginFixture.kt`, the harness that every
`SbtPlugin*Test` in that package runs against a real `sbt` launcher:

```scala
// project/plugins.sbt
addSbtPlugin("com.halotukozak" % "kettle-sbt-plugin" % "<kettle-version>")
```

Then depend on the Kotlin library as an ordinary `libraryDependencies` entry. No other Kettle setting is needed.
The shape comes from `SbtPluginFixture.kt::writeDataEnumConsumer`, adapted to a published library the way
`SbtPluginArrowValidationTest` does with real Arrow:

```scala
// build.sbt
ThisBuild / scalaVersion := "3.9.0"
name := "my-consumer"

libraryDependencies += "io.arrow-kt" % "arrow-core-jvm" % "2.2.3"
```

The coordinate is `arrow-core-jvm` instead of `arrow-core` because sbt and Ivy have no Gradle-style variant
selection. An sbt consumer names the JVM artifact directly, which is the jar Gradle's variant resolution selects
on its own.

The plugin triggers with `allRequirements`, so the one `addSbtPlugin` line above is all it needs. It substitutes the
derived jar on both the `Compile` and `Runtime` classpaths. Derivation runs in a forked subprocess, and
`DerivedJarCache` from `kettle-consumer-support` caches the result on disk. A second consecutive build does nothing,
which the tests prove with identical file mtimes across runs. If `run` should execute in a forked JVM, set the
option below. It is recommended, and the classpath substitution reaches `run` only in a forked JVM (see
`../contributing/architecture.md`):

```scala
Compile / run / fork := true
```

**Overriding defaults**, all optional (`KettlePlugin.scala`'s `autoImport` settings):

| Setting / env var | Purpose | Default |
|---|---|---|
| `kettleToolRepo` setting / `KETTLE_TOOL_REPO` env / `-Dkettle.tool.repo` | resolver URL `com.halotukozak:kettle-consumer` (the tool artifact) resolves from | the repo the plugin itself was published from |
| `kettleCacheRoot` setting / `KETTLE_CACHE_DIR` env / `-Dkettle.cache.dir` | on-disk `DerivedJarCache` root | `<user.home>/.kettle/consumer-cache` |

**Scope:** sbt 1.x only. sbt 1.x and sbt 2.x plugin artifacts are incompatible with each other. A plugin published
for sbt 1.x (cross-suffixed `_2.12_1.0`) does not resolve under sbt 2.x, which requests a different cross-suffix
(`_sbt2_3`). If your build runs on sbt 2.x, the plugin is not available to you. sbt 2.x support is an unscoped
candidate for a future milestone, and no work on it is in progress.

**Distribution:** `kettle-sbt-plugin` is not published to Maven Central or any public sbt plugin registry. It exists
only in the project's local test repository. That is a packaging gap, not a functional one: the plugin works end to
end against published Arrow (see `feature-parity.md`).

## Mill, consumer-side

Use this for the same consumer-side scenario from a Mill build instead of Gradle or sbt. The target is **Mill
1.0.6** (`.mill-version` set to `1.0.6-jvm`).

Add the plugin as a build-level dependency with a header line and mix the trait into your module. The sample comes
from `kettle-gradle-plugin/src/test/kotlin/halotukozak/kettle/gradle/spike/MillPluginFixture.kt`, the harness that
every `MillPlugin*Test` in that package runs against a self-bootstrapped Mill 1.0.6:

```scala
// build.mill
//| mvnDeps: ["com.halotukozak:kettle-mill-plugin_mill1_3:<kettle-version>"]
package build

import mill.*
import mill.scalalib.*
import halotukozak.kettle.mill.KettleModule

object myConsumer extends ScalaModule, KettleModule {
  def scalaVersion = "3.9.0"
  def mvnDeps = Seq(mvn"io.arrow-kt:arrow-core-jvm:2.2.3")
}
```

That is the whole configuration: one header line and one mixin. `KettleModule` overrides both `compileClasspath`
and `runClasspath`. It substitutes the Kettle-derived jar, which carries TASTY, wherever the resolved entry carries
Kotlin `@Metadata` and is not itself a Kotlin runtime jar. Derivation runs in a separate process, and the tests
show that this holds across Mill's persistent daemon. Every derived entry is a `.dest`-rooted `PathRef`, so Mill's
task cache makes a second consecutive build do nothing.

**Overriding defaults** (all optional): the `kettleToolRepo` and `kettleCacheRoot` overrides on the module, or the
`KETTLE_TOOL_REPO` and `KETTLE_CACHE_DIR` environment variables.

**Distribution:** like `kettle-sbt-plugin`, `kettle-mill-plugin` is not published to Maven Central or any public
registry. It exists only in the project's local test repository. That is a packaging gap, not a functional one (see
`feature-parity.md`).

## scala-cli — no automatic integration, ever

scala-cli has **no post-resolution extension point**. No `--plugin` option or hook runs after dependency resolution
and before compilation, which is the point where every other delivery layer attaches. More engineering time does not
change that, so Kettle will not ship a scala-cli plugin.

The supported answer is a manual redirect. Run `scala-cli export --power --sbt` (or `scala-cli export --power --mill`)
to turn your scala-cli project into a real sbt or Mill project, then apply the matching Kettle plugin from above to
the exported project.

The redirect is tested.
`kettle-gradle-plugin/src/test/kotlin/halotukozak/kettle/gradle/spike/ScalaCliExportSbtTest.kt` and
`ScalaCliExportMillTest.kt` are the harnesses. On every test run each one drives a real `scala-cli export`, then a
real sbt or Mill compile, then a forked-JVM run of a Kotlin-consuming construct that only TASTY can express
(`KETTLE-SCALACLI-RUN=8` and `KETTLE-SCALACLI-MILL-RUN=8`). scala-cli itself flags `scala-cli export` as
**experimental**, so its output shape may change between scala-cli releases.

### sbt redirect

```bash
scala-cli export --power --sbt -o exported-sbt .
cd exported-sbt
```

Then three edits:

1. Set `project/build.properties` to `sbt.version=1.10.7`. scala-cli's export pins a newer sbt major (scala-cli
   1.16.0 exports `sbt.version=2.0.1`), and the Kettle plugin cannot resolve under sbt 2.x because sbt 1.x and 2.x
   plugin artifacts are incompatible. Fix this by hand. It is an sbt-major mismatch, not a Kettle bug.
2. Create `project/plugins.sbt`, which the export does not produce, containing
   `addSbtPlugin("com.halotukozak" % "kettle-sbt-plugin" % "<kettle-version>")`.
3. Append `Compile / run / fork := true` to `build.sbt`. The classpath substitution reaches `run` only in a forked
   JVM, and the export does not carry the setting over.

Then `sbt compile run` works. The `//> using dep` Kotlin dependency and any `//> using repository` directive
survive the export untouched, so nothing needs re-declaring.

### Mill redirect

```bash
scala-cli export --power --mill -o exported-mill .
cd exported-mill
```

Then four edits:

1. Set `.mill-version` to `1.0.6-jvm`. The export defaults to `1.1.7`, which `kettle-mill-plugin` does not target.
   The exported `mill` launcher is the generic self-bootstrapping script and uses whatever `.mill-version` names, so
   you need no separate launcher download.
2. Add the `//| mvnDeps: [...]` header line, the `import halotukozak.kettle.mill.KettleModule` line and the
   `KettleModule` mixin, as in the Mill section above.
3. If the export generated a `repositories` override for a custom `//> using repository` directive, rewrite it to the
   function-call form with plain URI strings:
   `override def repositories = super.repositories() ++ Seq("<uri>")`. The export template emits a
   `coursier.maven.MavenRepository(...)` form that does not compile against Mill 1.0.6.
4. Give the module an explicit `def mainClass = Some("...")`. scala-cli's top-level `@main` function has no Mill
   entry-point wiring.

The conversion is a one-time, mechanical edit. Kettle will not ship a scala-cli plugin: a scala-cli-native wrapper
would need demonstrated demand to justify building, and no work on one is in progress.

## Kotlin reflection (`kotlin-reflect`) from Scala

This applies to every delivery path above. Kettle patches the Kotlin library's `.class` files and leaves their
`@kotlin.Metadata` untouched, so Kotlin's reflection API works from a Scala 3 consumer as it does from a Java one.
Kettle adds no reflection layer of its own.

**Works with no extra dependency**, using only the `kotlin-stdlib` the Kotlin library already brings:

- `KClass`: `simpleName`, `qualifiedName`, `.java`, `isInstance(...)`
- property references (`KProperty0`, `KProperty1`, `KMutableProperty0`, ...): `.get(...)`, `.name`
- function references: a direct `.invoke(...)` call-through

**Needs `kotlin-reflect` on your runtime classpath:** the rich introspection surface, which is `KClass.members`,
`KCallable.parameters`, `KCallable.returnType`, `.call(...)`, `.callBy(...)` and anything else that enumerates a
class's declarations. These calls compile without the jar, because the API types live in `kotlin-stdlib`. At runtime
they throw `kotlin.jvm.KotlinReflectionNotSupportedError` when the jar is missing.

To use the rich surface, add `org.jetbrains.kotlin:kotlin-reflect` to your Scala project as a runtime dependency, at
the same version as the `kotlin-stdlib` on your classpath. A Java project that consumes a Kotlin library does the
same. Declare it like any other dependency from the sections above: `implementation(...)` in Gradle,
`libraryDependencies +=` in sbt, `mvnDeps` in Mill. The consumer-side plugins treat `kotlin-reflect` as a Kotlin
runtime jar and pass it through unchanged
(`kettle-consumer-support/src/main/kotlin/halotukozak/kettle/consumer/support/KotlinJarClassifier.kt`).

From Scala, Kotlin properties appear as Java-style getters: `simpleName` is `getSimpleName`, `members` is
`getMembers`, `parameters` is `getParameters`, `returnType` is `getReturnType` and `name` is `getName`. The
consumer below runs with and without the jar against a Kettle-derived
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

**Members typed `KFunction1`, `KFunction2` and so on.** `KFunction0`, `KFunction1` and the rest exist only inside the
Kotlin compiler and have no class file. A Kotlin member declared as `KFunction1<Int, Int>` therefore appears to Scala
as the arity-less `kotlin.reflect.KFunction[Int]`, which keeps only the return type. To call it, cast to the
matching function interface
(`kettle-compiler-plugin/src/test/kotlin/halotukozak/kettle/plugin/KReflectTypeAcceptanceTest.kt`):

```scala
val f1: kotlin.reflect.KFunction[Int] = FunctionHandles.squareRef
val r1 = f1.asInstanceOf[kotlin.jvm.functions.Function1[Int, Int]].invoke(7)
```

## Calling Kotlin builder lambdas (such as Arrow's `Raise` DSL) from Scala

Kotlin builder-style APIs take a callback typed with declaration-site variance. Arrow's `Raise` DSL (`either`,
`recover`, `eagerEffect` and others) is the main example. A Scala 3 caller must do three things that an ordinary
method call does not require. Tests prove all three against published Arrow
(`kettle-testkit/src/test/kotlin/halotukozak/kettle/testkit/consumer/ArrowConsumerProofTest.kt`):

1. **Pass a lambda literal without type annotations.** Declaration-site variance makes kotlinc emit a doubly
   wildcarded signature for the callback parameter, for example `Function1<? super Raise<? super Error>, ? extends A>`.
   Scala 3's SAM conversion accepts a bare `raise => ...` literal against that signature and rejects one with an
   explicit parameter type.
2. **Give explicit type arguments to an overloaded builder family.** The overloads of `recover` span sync, suspend and
   curried variants. Without `recover[String, Int](...)`, Scala 3's overload resolution can pick the wrong candidate.
3. **Call the derived package member, never a bare `XxxKt` class.** The derived jar keeps the original `RaiseKt.class`
   next to its own new `RaiseKt$package$.class` facade. Importing `RaiseKt` and calling `RaiseKt.member(...)`
   resolves to the original, underived class through ordinary Java and Kotlin interop, and it bypasses Kettle. The
   effect is most visible with a `kotlin.Result` return, which looks broken only because the wrong, unboxed method
   ran.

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

[`examples/consumer-showcase`](../../examples/consumer-showcase/README.md) is a runnable end-to-end reference for the
sbt consumer-side path. It uses one `addSbtPlugin` line and no producer-side step. Four unmodified, published
libraries come straight from Maven Central: `org.http4k:http4k-core`, `org.jetbrains.kotlinx:kotlinx-datetime-jvm`,
`com.squareup.okhttp3:okhttp-jvm` and `io.arrow-kt:arrow-core-jvm`. Together they drive a small event-scheduling
service with an HTTP server and an HTTP client.

```bash
cd examples/consumer-showcase
./run.sh        # publishes Kettle locally, then builds and runs the example
./verify.sh     # asserts the expected output fragments
```

Its README also records what the exercise found: which constructs work today and which gaps remain. It stays in
step with the example, so this page does not repeat it.
