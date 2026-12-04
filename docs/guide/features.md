# Features

Which Kotlin constructs Kettle derives, and how they look from Scala 3. A row means the construct works. Where a corner of it is refused, the row links to the matching section of [Unsupported features](unsupported-constructs.md). Scala sees real TASTy, not a Java-interop shim. To install, see [Usage](usage.md).

## Core language

| Kotlin | In Scala |
|---|---|
| `class` / `interface` with inheritance | the same class or trait, with the same inheritance edges |
| Generics with `in` / `out` | type parameters with `-` / `+` variance |
| `Array<T>` of a type parameter | `Array[T & AnyRef]` when `T` has no class bound, the way Scala reads a Java `T[]`; it links against kotlinc's `Object[]` |
| Top-level functions and properties | plain members of the package, no wrapper class |
| `object` and `companion object` | a Scala `object`; Kettle adds the `Foo$` class with a real `MODULE$` field that forwards to the Kotlin one |
| `data class` | a `case class` with `copy`, `equals`, `hashCode`, `unapply` and a `Mirror.Product` |
| `enum class` | a Scala 3 `enum` with `values`, `valueOf` and `ordinal` |
| `sealed class` / `sealed interface` | a `sealed trait`, so `match` is checked for exhaustiveness and `when` over it becomes an exhaustive `match` |
| Extension functions | extension methods, called with dot syntax |
| Method bodies | not translated: the Scala method calls kotlinc's own bytecode |

## Language extras

| Kotlin | In Scala |
|---|---|
| Default and named parameters | default and named arguments, including any omittable subset of non-trailing defaults; [limits](unsupported-constructs.md#default-argument) |
| Operator overloading | `+`, `-`, `*`, `apply`, `update` and the other operators |
| Operator on a member extension (`operator fun Recv.get(i)`) | `recv(i)` and `a + b` after importing the owner |
| Nullable types (`T?`) | plain `T`, or the boxed `java.lang` wrapper for a primitive |
| Delegated properties | ordinary properties |
| Companion factory (`operator fun invoke`) | `apply`, so `Coord(7, 8)` reads like a constructor |
| `internal` visibility | left out of the emitted TASTy, so Scala cannot call it; an `internal` value class constructor ships as `private[<package>]` |
| `@JvmInline value class` | its own Scala type at direct, generic, nullable and `Any` positions, constructed with the companion `apply`; [limits](unsupported-constructs.md#jvminline-value-class) |
| Reified type parameters (`inline fun <reified T>`) | an unused parameter becomes an ordinary generic function; a body that needs the class takes `using ClassTag[T]`, and one that needs `typeOf` takes `using KTypeOf[T]`; [limits](unsupported-constructs.md#reified-type-parameter) |
| Unsigned primitives (`UInt`, ...) | their own Scala type at direct non-null positions; not constructible from Scala |
| Function literal with receiver | a function value; the DSL feel does not carry over |
| Callable and property references as values | `FunctionN` lambdas |
| Functional interfaces (SAM) | Scala 3's own SAM conversion |
| `typealias` | a Scala 3 `type` alias |
| Interface delegation (`by`) | forwarding members |
| Generic-constructor type inference | the same inference as for a Scala class |
| `inner class` (one level or nested chains) | an inner class; [limits](unsupported-constructs.md#inner-class) |
| F-bounds (`Sorter<T : Comparable<T>>`) | class level with a single self-referencing bound; [limits](unsupported-constructs.md#f-bounded-method-type-parameter) |
| `suspend fun` and `Flow` | a `Future` through `kettle-runtime`; see [Runtime](runtime.md) |
| `typeOf<T>()` and `T::class` | `KTypeOf[T]` and `KClassOf[T]` from `kettle-runtime-reflect`; see [Runtime](runtime.md) |

## Context parameters and Mirror

| Kotlin | In Scala |
|---|---|
| `context(name: Type)` | a `using` clause |
| Context parameter and extension receiver together | the same, in one signature |
| `data class` `Mirror.Product` | Scala 3's own typer synthesizes it from the case class |
| Sealed-hierarchy `Mirror.Sum` | flat and nested hierarchies |
| `enum class` | `values`, `valueOf` and `fromOrdinal`; a full `Mirror.Sum` is not claimed |
| Arrow's `Raise` DSL (`either`, `ensure`, `raise`, `recover`) | built on the context-parameter and extension mechanisms above, on real published Arrow |

## Consumer-only path

No compiler plugin and no Kotlin toolchain: any published jar works.

| Capability | In Scala |
|---|---|
| Derivation from a plain published jar | no kotlinc dependency |
| Metadata version skew | jars built by kotlinc 1.9, 2.0, 2.1, 2.4 and the current 2.5 line are consumed |
| Automatic jar substitution at build time | a Gradle artifact transform, an sbt or Mill classpath override |

## Kotlin Multiplatform, JVM `actual` target only

Kettle reads the compiled `-jvm` jar. `expect`, JS and Native output never reach it, so there is nothing there to derive from. A second `js()` or `linuxX64()` target is ignored.

| Kotlin | In Scala |
|---|---|
| `actual class`, `fun`, `val`, `object`, `interface` | derived exactly like the non-`actual` case |
| `actual annotation class` | no `.tasty`, as for a plain JVM annotation |
| `actual typealias`, monomorphic or to a generic platform class | the aliased type |
| `expect class` with an `actual companion object` | as in the plain case |
| Extension property with a receiver type | an `extension` getter `def value` and, for a `var`, a setter `def value_=`; proven on the published `arrow-atomic` and `arrow-fx-stm` jars |
| Two files declaring the same top-level function name | co-located into one package object; [limits](unsupported-constructs.md#member-name-collision-with-a-synthesized-member) |

An extension property that declares context parameters is skipped with a diagnostic; the Scala caller sees `value tagged is not a member of Int`.

## Real libraries

Each of these is consumed from Maven Central with a consumer fixture that compiles and runs real Scala against the derived jar.

| Library | Coordinate | Proven via |
|---|---|---|
| [Arrow](https://arrow-kt.io/) | `io.arrow-kt:arrow-core-jvm` | `Either`, `Option`, `Ior`, extensions, generics with variance |
| [http4k](https://http4k.org/) | `org.http4k:http4k-core` | routing DSL, `Status` and `Response` factories, typed `Lens` |
| [kotlinx-datetime](https://github.com/Kotlin/kotlinx-datetime) | `org.jetbrains.kotlinx:kotlinx-datetime-jvm` | multi-file-class merging, default-parameter bridge |
| [OkHttp](https://square.github.io/okhttp/) | `com.squareup.okhttp3:okhttp-jvm` | `RequestBody` construction |
| [kotlinx-coroutines](https://github.com/Kotlin/kotlinx.coroutines) | `org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm` | `Flow` and `suspend` through `kettle-runtime` |

Fixtures also cover kotlinx-serialization, kotlinx-atomicfu, ktor-client-core, Koin, Moshi, Jackson and Exposed.

```scala
import arrow.core.*

val r: Either[String, Int] = Either.Right(42)
r.swap()                 // Left(42), real arrow-core-jvm, pattern-matchable
```

```scala
import org.http4k.lens.Path

val idLens = Path.of("id", "", java.util.Collections.emptyMap())
idLens.extract(req)      // real http4k Lens, real extraction
```

## Delivery

| Build tool | Status |
|---|---|
| Gradle | author-side and consumer-side |
| sbt | consumer-side, one `addSbtPlugin` line |
| Mill | consumer-side, one `KettleModule` mixin |
| scala-cli | through `scala-cli export --sbt` or `--mill` and the matching plugin |

See [Usage](usage.md) for setup per tool and [How it works](overview.md) for how derivation works.
