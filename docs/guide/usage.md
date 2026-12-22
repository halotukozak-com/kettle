# Usage

One section per build tool that has a working delivery path. The snippets come from the plugins' own functional tests. See [How it works](overview.md) for why each mechanism looks the way it does, [Features](features.md) for what is supported and [Unsupported features](unsupported-constructs.md) for what is not.

| Situation | Tool | Section |
|---|---|---|
| You build a Kotlin library and want Scala 3 to use it natively | Gradle | [Gradle, author-side](#gradle-author-side) |
| A Scala 3 project depends on someone else's plain Kotlin jar | Gradle | [Gradle, consumer-side](#gradle-consumer-side) |
| Same, from sbt or Mill | sbt, Mill | [sbt](#sbt-consumer-side), [Mill](#mill-consumer-side) |
| Same, from scala-cli | scala-cli | [scala-cli](#scala-cli) |

Calling a derived `suspend` function, or a reified function that takes `KTypeOf` or `KClassOf`, needs the Kettle runtime on the classpath. See [Runtime](runtime.md).

## Requirements

Java 17 or newer, Scala 3.3 or newer, and Kotlin jars built with Kotlin 1.9 or newer. The author-side plugin needs Kotlin 2.0 or newer.

## Gradle, author-side

Use this when you write the Kotlin library. Apply the `com.halotukozak.kettle` plugin alongside the ordinary Kotlin Gradle plugin:

```kotlin
// build.gradle.kts
plugins {
    kotlin("jvm") version "2.4.0"
    id("com.halotukozak.kettle") version "1.0.0"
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

scala {
    scalaVersion = "3.9.0"
}

dependencies {
    implementation("io.arrow-kt:arrow-core:2.2.3")
}
```

Kettle derives each jar for the Scala version set in `scala { scalaVersion }`.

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

import halotukozak.kettle.mill.KettleModule

object myConsumer extends ScalaModule, KettleModule {
  def mvnDeps = Seq(mvn"io.arrow-kt:arrow-core-jvm:2.2.3")
}
```

`KettleModule` overrides `compileClasspath` and `runClasspath` and substitutes the derived jar on both. Derivation runs out of process, and every derived entry is a `PathRef` under the task's `.dest`, so Mill's own cache makes a second build a no-op.

## scala-cli

scala-cli has no hook that runs after dependency resolution and before compilation, which is the point every other delivery path uses, so Kettle cannot ship a scala-cli plugin. Export the project to sbt or Mill instead, then apply the plugin as above.

## Configuration

### Features (Gradle)

Both Gradle plugins read one `kettle { }` block. It switches optional parts of the derived Scala surface; every feature is off until you turn it on.

```kotlin
// build.gradle.kts
kettle {
    // global: applies to every dependency and to the project's own code
    features { curriedInline = true }

    // per library: overrides the global value for one dependency
    library("org.jetbrains.kotlinx:kotlinx-html-jvm") {
        features { curriedInline = false }
    }
}
```

| Feature | Default | What it controls |
|---|---|---|
| `curriedInline` | `false` | Whether a Kotlin function with a trailing lambda also gets the `inline` second-parameter-list overload, so `h.body("c") { b => ... }` compiles next to `h.body("c", b => ...)`. See [Trailing lambda](unsupported-constructs.md#trailing-lambda). |
| `suspendLambdaOverloads` | `false` | Whether a Kotlin function with a `suspend (A) -> R` parameter also gets an `inline` overload taking `A => Suspend[R]`, so `flow.map(_ * 2)` compiles next to the literal form. See [Suspend lambda parameters](unsupported-constructs.md#suspend-lambda-parameters). |
| `valueClassAnyVal` | `false` | Experimental. Whether a Kotlin `@JvmInline value class` that is non-generic, top-level, has no supertype and wraps a primitive is derived as a Scala `AnyVal` class, so Scala passes and returns it unboxed like Kotlin does. A nullable position (`Meters?` as a parameter, return, receiver, class property or constructor parameter, also inside the members of the class itself and on an abstract, defaulted or delegated interface property) is `Meters | Null` in Scala and erases to `Object`: pass `null` or a `Meters`, and read it back with `.nn` or a null check. Context parameters of the class are derived like any other parameter (Kotlin does not allow a `vararg` of a user value class). Top-level functions (also `suspend`, defaulted and `reified` ones) and read-only properties, public methods (also defaulted ones) and read-only properties of the class itself (called as `p.plus(q)`), and members of classes, objects and interface members that take or return it are derived, and a Scala override of an open member or an interface member with a body is reached by Kotlin callers and the other way round; a `suspend` member of the class, an interface member with a body that is `suspend`, `vararg` or defaulted and a mutable or constructor property are refused with a diagnostic. A top-level function over such a class that shares its erased signature with another overload gets the class name appended to its Scala name (`describe$Cents`) and loses its operator alias, while a member overload that does is skipped with a diagnostic. The curried form of a function over such a class is not generated. `kotlin.time.Duration` and the unsigned types (`UInt`, `ULong`, `UByte`, `UShort`) keep their current representation, because they live in the Kotlin standard library that Kettle derives once for every consumer. Every library whose signatures name such a class needs the same setting. |

Each curried overload is one more declaration in the derived surface, about 560 of them for kotlinx-html; [Trailing lambda](unsupported-constructs.md#trailing-lambda) says what they cost. Turn the feature on when you want to write builders in the second-parameter-list form. It is off by default because a twin next to the flat method breaks one flat call: an explicitly typed lambda passed by name after an omitted default, such as `f(7, block = (i: Int) => i)`. With the feature on, leave the lambda's parameter type out (`block = i => i`) or pass it positionally.

**Precedence.** For a dependency, the `library(...)` setting wins over the global `features { }` setting, which wins over the default. A feature a block does not mention is left to the level below it, so `library(...) { features { } }` with nothing set changes nothing. Both directions work: a library can switch a feature off while the global value is on, and on while the global value is off.

**Keys.** A library is named by its Maven coordinates without a version, `group:artifact`; a name with a version or without an artifact fails the build with the expected shape. The key is the module Gradle resolves the dependency to, which for a Kotlin Multiplatform library is usually its JVM module (`kotlinx-html-jvm`) rather than the root one you declared; `./gradlew kettleDoctor` lists the jars on your classpath. A `library(...)` block applies on the consumer path only. The author-side plugin derives your own code and uses the global setting alone.

**A key that matches nothing.** If a `library(...)` coordinate matches no dependency on the compile or runtime classpath, the build still succeeds and prints a warning naming that coordinate, because a dependency that was removed or swapped should not break an otherwise fine build. The setting does nothing until the coordinate is fixed or deleted. Nothing is resolved for the lookup when no `library(...)` block exists.

How it travels: the author-side plugin hands the global value to the compiler plugin as the `features` option, and the consumer-side plugin resolves the value for each dependency jar and hands it to the derivation of that jar. A changed `library(...)` block changes the cache key of every derived jar, not only its own. A new feature gets a new line in the table above and nothing else changes in how settings travel. The sbt plugin and the Mill module do not have the block yet.

### sbt and Mill

The sbt plugin and the Mill module have one setting:

| Setting | Environment variable | System property | What it sets | Default |
|---|---|---|---|---|
| `kettleCacheRoot` | `KETTLE_CACHE_DIR` | `kettle.cache.dir` | where derived jars are cached | `~/.kettle/consumer-cache` |

The environment variable wins over the system property.

Kettle has no setting for the language versions. The Scala version is the `scalaVersion` your Scala build already sets. The Kotlin version is the one your dependencies were compiled with, or, for the author-side plugin, the version of `kotlin("jvm")`.

## kettleDoctor

`kettleDoctor` shows what Kettle will do with your dependencies, without deriving anything. Use it when a Kotlin library does not behave as you expect on the Scala side: for every jar on the compile and runtime classpaths it prints whether Kettle substitutes a derived jar or passes the original through, and why. Run `./gradlew kettleDoctor`, `sbt kettleDoctor` or `mill <module>.kettleDoctor`.
