# Kettle

**Write it in Kotlin, call it from Scala.** Kettle generates Scala 3 TASTy from Kotlin JVM libraries, so `scalac` typechecks Kotlin code as if it had been written in Scala 3, not through a Java-interop view.

## What Scala sees

- **Data classes** become case classes with `copy`, `unapply` and a `Mirror.Product`, so `derives` works.
- **Sealed hierarchies** are matched exhaustively, and **enum classes** become Scala 3 enums.
- **Context parameters** become `using` clauses.
- **`suspend` functions** take a trailing `using Continuation` clause.
- **Reified type parameters** take a `ClassTag` or a `KTypeOf` given.
- **Value classes** keep their own type as parameters, returns and receivers.
- **Default and named arguments**, **extension functions**, **operators**, **companion factories**, **delegated properties** and **declaration-site variance** read like ordinary Scala.

The full list is in [Features](docs/guide/features.md). What Kettle leaves out, and why, is in [Unsupported features](docs/guide/unsupported-constructs.md).

## Two ways in

- **[Author-side](docs/guide/usage.md#gradle-author-side):** apply the Gradle plugin to your own Kotlin library. The TASTy ships in the jar you publish, and consumers need nothing from Kettle.
- **Consumer-side:** depend on a plain, already-published Kotlin jar, and your build substitutes a Kettle-derived jar for it. Plugins exist for [Gradle](docs/guide/usage.md#gradle-consumer-side), [sbt](docs/guide/usage.md#sbt-consumer-side) and [Mill](docs/guide/usage.md#mill-consumer-side), and a [scala-cli project can be exported](docs/guide/usage.md#scala-cli) to either of the latter two.

Derived `suspend` functions and `KType`-taking reified functions need the small [Kettle runtime](docs/guide/runtime.md) on the classpath.

## Real libraries

Published libraries such as Arrow, http4k, kotlinx-coroutines, kotlinx-datetime, kotlinx collections and OkHttp derive and run from Scala 3. They are covered by tests against the real jars; see [Real libraries](docs/guide/features.md#real-libraries) and [Real-world validation](docs/COMPATIBILITY.md#real-world-validation).

## How it works

Kettle reads Kotlin declarations from your sources through a compiler plugin, or from a published jar through its Kotlin metadata. It translates them into Scala 3 trees and writes one `.tasty` file per class. Method bodies still run the bytecode kotlinc produced. The details are in [How it works](docs/guide/overview.md).

## Versions

Kettle reads Kotlin 1.9 through 2.5 and writes TASTy for Scala 3.3 and later. The tested combinations of Kotlin line and Scala 3 version are in [Compatibility](docs/COMPATIBILITY.md).

## More

- [Usage](docs/guide/usage.md): setup for every build tool, [configuration](docs/guide/usage.md#configuration) and [troubleshooting](docs/guide/usage.md#troubleshooting)
- [Examples](examples/README.md): runnable projects that use Kettle from Scala 3
- [Contributing](CONTRIBUTING.md)

Licensed under Apache License 2.0; see [LICENSE](LICENSE) and [NOTICE](NOTICE).
