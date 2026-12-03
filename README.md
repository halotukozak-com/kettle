# Kettle

Kettle generates Scala 3 TASTy from Kotlin JVM libraries, so a Scala 3 project can depend on Kotlin code and have `scalac` typecheck it directly. Scala sees real case classes with `copy` and `unapply`, exhaustive `match` over sealed hierarchies, extension-method dot syntax, and named and default arguments, not a Java-interop view.

There are two ways in:

- **Author-side**: you build the Kotlin library and apply Kettle's compiler plugin in its Gradle build. The TASTy is baked into the jar; consumers need nothing from Kettle.
- **Consumer-side**: you depend on an already-published, plain Kotlin jar. Your Gradle, sbt or Mill build substitutes a Kettle-derived jar for it, with no cooperation from the library author.

```kotlin
// Kotlin
data class Point(val x: Int, val y: Int)
```

```scala
// Scala 3
val p = Point(3, 4)
p.copy(x = 10, y = p.y)          // Point(x=10, y=4)
p match case Point(x, y) => x + y
```

## Install

Gradle, author-side:

```kotlin
plugins { id("com.halotukozak.kettle") version "1.0.0" }
```

sbt, consumer-side, in `project/plugins.sbt`:

```scala
addSbtPlugin("com.halotukozak" % "kettle-sbt-plugin" % "1.0.0")
```

Mill, the Gradle consumer plugin and scala-cli are covered in the [usage guide](docs/guide/usage.md).

## Compatibility

Kettle reads Kotlin 1.9 through 2.5 and writes TASTy for Scala 3.3 and later; the tested combinations are in [Compatibility](docs/COMPATIBILITY.md). It does not translate every Kotlin construct: unsupported ones are refused with a diagnostic, listed in [Unsupported features](docs/guide/unsupported-constructs.md).

## Documentation

- [Features](docs/guide/features.md), [Unsupported features](docs/guide/unsupported-constructs.md), [How it works](docs/guide/overview.md), [Usage](docs/guide/usage.md), [Runtime](docs/guide/runtime.md), [Compatibility](docs/COMPATIBILITY.md)
- [Examples](examples/README.md): runnable projects that use Kettle from Scala 3
- [Contributing](CONTRIBUTING.md)

Licensed under Apache License 2.0; see [LICENSE](LICENSE) and [NOTICE](NOTICE).
