# Usage

One section per build tool that has a working delivery path. The snippets come from the plugins' own functional tests. See [How it works](overview.md) for why each mechanism looks the way it does, [Features](features.md) for what is supported and [Unsupported features](unsupported-constructs.md) for what is not.

| Situation | Tool | Section |
|---|---|---|
| You build a Kotlin library and want Scala 3 to use it natively | Gradle | [Gradle, author-side](#gradle-author-side) |
| A Scala 3 project depends on someone else's plain Kotlin jar | Gradle | [Gradle, consumer-side](#gradle-consumer-side) |
| Same, from sbt or Mill | sbt, Mill | [sbt](#sbt-consumer-side), [Mill](#mill-consumer-side) |
| Same, from scala-cli | scala-cli | [scala-cli](#scala-cli) |

Calling a derived `suspend` function, or a reified function that takes `KTypeOf` or `KClassOf`, needs the Kettle runtime on the classpath. No plugin adds it for you; see [Runtime](runtime.md).

## Gradle, author-side

Use this when you write the Kotlin library. Apply the `com.halotukozak.kettle` plugin alongside the ordinary Kotlin Gradle plugin:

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

There is no other configuration. Every JVM Kotlin compilation in the project now also emits a `.tasty` file next to each `.class` file, and a post-compile task patches the class files with the attributes scalac's TASTy loader needs. `./gradlew jar` produces a jar a Scala 3 project can depend on directly, with no plugin on the consumer's side: the TASTy is in the jar you publish.

## Gradle, consumer-side

Use this when you are a Scala 3 project consuming a published Kotlin library whose author never used Kettle, such as `io.arrow-kt:arrow-core`. Apply `com.halotukozak.kettle.consumer` next to the `scala` plugin and declare the library as a normal dependency:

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

The plugin registers a Gradle artifact transform on both `compileClasspath` and `runtimeClasspath`. It substitutes a Kettle-derived jar, carrying TASTy, for every jar that has Kotlin `@Metadata` and is not itself a Kotlin runtime jar (`kotlin-stdlib` and friends pass through). `./gradlew compileScala` and normal execution just work, and derived jars are cached in Gradle's transform cache, keyed on the jar content, the Kettle version and the Scala version. In a project that never applies `scala` the plugin does nothing, so it is safe in a multi-module build where only some subprojects are Scala.

## sbt, consumer-side

The same scenario from an sbt build. Add one line to `project/plugins.sbt`:

```scala
// project/plugins.sbt
addSbtPlugin("com.halotukozak" % "kettle-sbt-plugin" % "1.0.0")
```

Then depend on the Kotlin library as an ordinary `libraryDependencies` entry:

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

Two details of that list. sbt has no Gradle-style variant selection, so you name the JVM artifact (`arrow-core-jvm`) directly. And `kotlin-stdlib` is listed because Arrow declares it as a runtime-only dependency, while Arrow's derived TASTy refers to `kotlin.jvm.functions.FunctionN`, which scalac must see.

The plugin substitutes the derived jar on the `Compile` and `Runtime` classpaths by itself. Derivation runs in a forked subprocess and is cached on disk, so a second consecutive build does nothing. To have `run` use the substituted classpath, run in a forked JVM:

```scala
Compile / run / fork := true
```

It works under sbt 1.x and sbt 2.x. The two lines need different plugin artifacts, and Kettle publishes both under the same `addSbtPlugin` coordinate, so sbt picks the right one.

## Mill, consumer-side

Targets Mill 1.1.10. Add the plugin as a build-level dependency and mix `KettleModule` into your module:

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

`KettleModule` overrides `compileClasspath` and `runClasspath` and substitutes the derived jar on both. Derivation runs out of process, and every derived entry is a `PathRef` under the task's `.dest`, so Mill's own cache makes a second build a no-op.

## scala-cli

scala-cli has no hook that runs after dependency resolution and before compilation, which is the point every other delivery path uses, so Kettle cannot ship a scala-cli plugin. Export the project to sbt or Mill instead, then apply the plugin as above. `scala-cli export` is experimental in scala-cli itself, so the exact output may change between releases. Both redirects below are exercised by tests against a real `scala-cli export`.

### Through sbt

```bash
scala-cli export --power --sbt -o exported-sbt .
cd exported-sbt
```

Then three edits:

1. If `project/build.properties` names sbt 2, set `sbt.version` to a 1.x release. The plugin itself works under sbt 2, but this redirect is tested on sbt 1.x only.
2. Create `project/plugins.sbt` (the export does not produce one) with the `addSbtPlugin` line from the sbt section.
3. Append `Compile / run / fork := true` to `build.sbt`.

`sbt compile run` then works. Your `//> using dep` Kotlin dependencies and any `//> using repository` directive survive the export unchanged.

### Through Mill

```bash
scala-cli export --power --mill -o exported-mill .
cd exported-mill
```

Then four edits:

1. Set `.mill-version` to `1.1.10-jvm` if the export names an older Mill; the exported launcher picks up whatever `.mill-version` says.
2. Add the `//| mvnDeps: [...]` header, the `import halotukozak.kettle.mill.KettleModule` line and the `KettleModule` mixin, as in the Mill section.
3. If the export wrote a `repositories` override for a custom `//> using repository`, rewrite it as `override def repositories = super.repositories() ++ Seq("<uri>")` with plain URI strings; the `coursier.maven.MavenRepository(...)` form the export emits does not compile against Mill 1.1.10.
4. Give the module an explicit `def mainClass = Some("...")`, because scala-cli's `@main` function has no Mill entry-point wiring.

## Kotlin reflection from Scala

Kettle patches class files in place and never touches `@kotlin.Metadata`, so Kotlin's reflection API works from Scala as it does from Java. Kettle adds no reflection layer of its own.

- **Works with the `kotlin-stdlib` already on the classpath:** `KClass` (`simpleName`, `qualifiedName`, `.java`, `isInstance`), property references (`.get`, `.name`) and function references (a direct `.invoke`).
- **Needs `kotlin-reflect` on the runtime classpath:** `KClass.members`, `KCallable.parameters`, `KCallable.returnType`, `.call` and `.callBy`. These compile without the jar but throw `KotlinReflectionNotSupportedError` at run time. Add `org.jetbrains.kotlin:kotlin-reflect` as an ordinary runtime dependency at the same version as your `kotlin-stdlib`; the plugins pass it through unchanged.

From Scala, Kotlin properties appear as Java-style getters (`getSimpleName`, `getMembers`). `KFunction0`, `KFunction1` and so on exist only inside the Kotlin compiler, so a member declared `KFunction1<Int, Int>` appears as the arity-less `kotlin.reflect.KFunction[Int]`. Cast it to the matching function interface to call it:

```scala
val f1: kotlin.reflect.KFunction[Int] = FunctionHandles.squareRef
val r1 = f1.asInstanceOf[kotlin.jvm.functions.Function1[Int, Int]].invoke(7)
```

## Calling Kotlin builder lambdas from Scala

Builder-style Kotlin APIs whose callback is typed with declaration-site variance, such as Arrow's `Raise` DSL (`either`, `recover`, `eagerEffect`), need three things from a Scala 3 caller:

1. **Pass an un-annotated lambda literal.** kotlinc emits a doubly wildcarded signature such as `Function1<? super Raise<? super Error>, ? extends A>`. Scala 3's SAM conversion accepts a bare `raise => ...` against it and rejects one with an explicit parameter type.
2. **Give explicit type arguments to an overloaded builder family.** `recover` spans sync, suspend and curried variants; without `recover[String, Int](...)` overload resolution can pick the wrong candidate.
3. **Call the derived package member, never a bare `XxxKt` class.** The derived jar keeps the real `RaiseKt.class` next to the new `RaiseKt$package$.class` facade. Importing `RaiseKt` resolves to the original class and bypasses Kettle, which matters most for a `kotlin.Result` return.

```scala
import arrow.core.raise.ensure

val positive: Either[String, Int] =
  arrow.core.raise.either(raise => {
    raise.ensure(n >= 0, () => "negative: " + n)
    n
  })
val recovered: Int = arrow.core.raise.recover[String, Int](raise => { raise.ensure(false, () => "boom"); 1 }, e => e.length)
```

## Configuration

Most builds need no settings. The Gradle plugins have none: the author-side plugin has no configuration block, and the consumer-side plugin keeps derived jars in Gradle's transform cache. The sbt plugin and the Mill module take two:

| Name | What it controls | Default |
|---|---|---|
| `kettleCacheRoot` setting (Mill: on the module), `KETTLE_CACHE_DIR` environment variable, `-Dkettle.cache.dir` system property | the directory of the on-disk cache of derived jars | `<user.home>/.kettle/consumer-cache` |
| `kettleToolRepo` setting (Mill: on the module), `KETTLE_TOOL_REPO` environment variable, `-Dkettle.tool.repo` system property | the repository URL the `kettle-consumer` tool artifact resolves from; an empty value adds none | a default built into the plugin |

The environment variable wins over the system property, which wins over the default. The Kotlin and Scala versions are yours: Kettle reads the Kotlin jars on your classpath and the Scala 3 version your build already uses. The tested combinations are in [Compatibility](../COMPATIBILITY.md).

## Troubleshooting

**A declaration is missing from the Scala side.** Kettle leaves out a construct it cannot translate and reports one located line; the rest of the module still derives. The author-side plugin reports a compiler warning, and the consumer-side path lists it in the `mapperUnsupported` list of the derivation result. [Unsupported features](unsupported-constructs.md) shows the line for each category.

**Which dependencies Kettle would substitute.** `kettleDoctor` prints, for the compile and runtime classpaths, what Kettle would substitute and skip, and why. It is read-only and derives nothing.

| Build tool | Command | Applies to |
|---|---|---|
| Gradle | `./gradlew kettleDoctor` | projects with `com.halotukozak.kettle.consumer` |
| sbt | `sbt kettleDoctor` | projects with the sbt plugin |
| Mill | `mill <module>.kettleDoctor` | modules that mix in `KettleModule` |

**A fix does not show up.** A stale derived-jar cache can hide a fix that has already landed. Clear `~/.kettle/consumer-cache` (or the directory `kettleCacheRoot` names) and build again. sbt and Mill use this cache; Gradle keeps derived jars in its own transform cache.

**Rough edges.** See [Known rough edges](unsupported-constructs.md#known-rough-edges).
