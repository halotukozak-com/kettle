# Features

Kotlin → Scala 3, two ways in: a compiler plugin for your own Kotlin sources, or point it at any
already-published Kotlin jar. Either way, Scala sees real TASTy — not a Java-interop shim.

**Legend:** ✅ supported · ⚠️ partly supported, the rest is listed under [Unsupported features](unsupported-constructs.md) · ❌ not supported. A construct appears here once; what is refused about it is described there, not repeated.

## Add it

```kotlin
// build.gradle.kts, Kotlin side
plugins { id("com.halotukozak.kettle") version "1.0.0" }
```

```scala
// build.sbt / Mill, Scala side — consuming an already-published jar
addSbtPlugin("com.halotukozak" % "kettle-sbt-plugin" % "1.0.0")
```

One line. No producer-side step needed to consume a plain Maven Central jar.

## Core language

| Kotlin | In Scala | Status |
|---|---|---|
| `class` / `interface` with inheritance | the same class or trait, with the same inheritance edges | ✅ |
| Generics with `in` / `out` | type parameters with `-` / `+` variance | ✅ |
| `Array<T>` of a type parameter | `Array[T & AnyRef]` when `T` has no class bound, the way Scala reads a Java `T[]`; links against kotlinc's `Object[]` in parameter, return, receiver and constructor positions | ✅ |
| Top-level functions and properties | plain members of the package, no wrapper class | ✅ |
| `object` and `companion object` | a Scala `object`; Kettle adds the `Foo$` class with a real `MODULE$` field that forwards to the Kotlin one | ✅ |
| `data class` | a `case class` with `copy`, `equals`, `hashCode`, `unapply` and a `Mirror.Product` | ✅ |
| `enum class` | a Scala 3 `enum` with `values`, `valueOf` and `ordinal` | ✅ |
| `sealed class` / `sealed interface` | a `sealed trait`, so `match` is checked for exhaustiveness and `when` over it becomes an exhaustive `match` | ✅ |
| Extension functions | extension methods, called with dot syntax | ✅ |
| Method bodies | not translated: the Scala method calls kotlinc's own bytecode | ✅ |

## Language extras

| Kotlin | In Scala | Status |
|---|---|---|
| Default and named parameters | default and named arguments; any omittable subset of non-trailing defaults, optionally with a trailing suffix | ✅ |
| Operator overloading | `+`, `-`, `*`, `apply`, `update` and the other operators | ✅ |
| Operator on a member extension (`operator fun Recv.get(i)`, also `suspend`) | `recv(i)` and `a + b` after importing the owner; a `suspend` function-typed receiver gets only the dot-syntax method | ✅ |
| Nullable types (`T?`) | plain `T`, or the boxed `java.lang` wrapper for a primitive | ✅ |
| Delegated properties | ordinary properties | ✅ |
| Companion factory (`operator fun invoke`) | `apply`, so `Coord(7, 8)` reads like a constructor | ✅ |
| `internal` visibility | left out of the emitted TASTy | ✅ |
| `@JvmInline value class` | its own Scala type at direct, generic, nullable and `Any` positions; constructed with the companion `apply`; the positions that stay refused are listed under [Unsupported features](unsupported-constructs.md#jvminline-value-class) | ⚠️ |
| Reified type parameters (`inline fun <reified T>`) | an unused parameter becomes an ordinary generic function; a body that only needs the class (`is`, `as`, `as?`, `T::class.java`) takes `using ClassTag[T]`, default parameters included; `typeOf`, member functions and `vararg` stay refused, see [Unsupported features](unsupported-constructs.md#reified-type-parameter) | ⚠️ |
| Unsigned primitives (`UInt`, ...) | their own Scala type at direct non-null positions; not constructible from Scala | ✅ |
| Function literal with receiver | a function value; the DSL feel does not carry over | ✅ |
| Callable and property references as values | `FunctionN` lambdas | ✅ |
| Functional interfaces (SAM) | Scala 3's own SAM conversion | ✅ |
| `typealias` | a Scala 3 `type` alias | ✅ |
| Interface delegation (`by`) | forwarding members | ✅ |
| Multiple upper bounds | emitted; the all-interface round trip is not covered | ⚠️ |
| Generic-constructor type inference | the same inference as for a Scala class | ✅ |
| `inner class` (one level) | an inner class | ✅ |
| F-bounds (`Sorter<T : Comparable<T>>`) | class level works; the method-level cases that stay refused are under [Unsupported features](unsupported-constructs.md#method-level-f-bounded-parameter) | ⚠️ |

## Context parameters & Mirror

| Kotlin | In Scala | Status |
|---|---|---|
| `context(name: Type)` | → Scala `using` clause | ✅ |
| Context parameter + extension receiver together | as in the plain case | ✅ |
| `data class` `Mirror.Product` | zero extra code — Scala 3's own typer synthesizes it from the case class | ✅ |
| Sealed-hierarchy `Mirror.Sum` | flat and nested hierarchies | ✅ |
| `enum class` Mirror scaffolding | `values`/`valueOf`/`fromOrdinal` ship; full `Mirror.Sum` not claimed | ⚠️ |
| Arrow's `Raise` DSL (`either`/`ensure`/`raise`/`recover`) | built on the context-parameter/extension mechanisms above; real published Arrow | ✅ |

## Consumer-only path (no compiler plugin, any published jar)

| Capability | In Scala | Status |
|---|---|---|
| Derivation from a plain published jar | zero kotlinc dependency | ✅ |
| Metadata version-skew tolerance | jars built by kotlinc 1.9.x, 2.0.x, 2.1.x, 2.4.x and the current 2.5 line are consumed | ✅ |
| Automatic jar substitution at build time | Gradle artifact transform / sbt classpath override | ✅ |

## Kotlin Multiplatform — JVM `actual` target only

Kettle reads the compiled `-jvm` jar. `expect`, JS and Native output never reach it — there's nothing there
to derive from.

| Kotlin | In Scala | Status |
|---|---|---|
| `kotlin("multiplatform") { jvm() }` | a second `js()`/`linuxX64()` target alongside is ignored | ✅ |
| `actual class`/`fun`/`val`/`object`/`interface` | derived exactly like the non-`actual` case | ✅ |
| `actual annotation class` | no `.tasty`, matching a plain-JVM control | ✅ |
| Monomorphic `actual typealias` | as in the plain case | ✅ |
| `actual typealias` to a generic platform class | consumer path only | ✅ |
| Default parameter value on the `expect` side only | kotlinc copies it before Kettle ever runs | ✅ |
| `expect class` + `actual companion object` | as in the plain case | ✅ |
| Dotted common source-file names (`X.common.kt`) | as in the plain case | ✅ |
| Real published multiplatform jars | `kotlinx-atomicfu`, `kotlinx-serialization-core`, `ktor-client-core` | ✅ |
| Two files/facades declaring the same top-level FUNCTION name | co-located into one package object; real Scala calls through the merged facade are proven for `kotlinx-datetime`'s `UtcOffset` (`kotlinx-datetime-utcoffset-factory-arities`) and `ktor-client-core`'s `HttpClient(engineFactory) { ... }`, while its two `HttpClientConfig<*>`-block overloads hit the invariant star-projection limit, not the merge; a top-level property and a same-named function across files are merged too, except a zero-argument function overload of the property's name, which is skipped and reported | ⚠️ |
| Extension property with a receiver type (top-level, or a member extension of a class or interface) | Scala spelling: an `extension` getter `def value` and, for a `var`, a setter `def value_=`, so `atomic.value` and `atomic.value = 7` work; proven on the published `arrow-atomic` (`AtomicReference<T>.value`, receiver spelled as the expanded `AtomicReference[T]`, not the `Atomic` alias) and `arrow-fx-stm` (the member extension `STM.value`) jars, plus generic, nullable, bounded and primitive receivers on fixtures; a JVM-renamed accessor (`@JvmName`) is derived from a jar but skipped in compiler-plugin (IR) mode | ✅ |
| Extension property that declares context parameters | skipped with the diagnostic `contextual property (has context parameters) is not representable here`; the Scala caller sees `value tagged is not a member of Int` | ❌ |
| Secondary `actual constructor` behind an `internal` primary | only the primary constructor is exposed | ❌ |

## Real libraries, running for real

| Library | Coordinate | Proven via |
|---|---|---|
| [Arrow](https://arrow-kt.io/) | `io.arrow-kt:arrow-core-jvm` | `Either`/`Option`/`Ior`, extensions, generics with variance |
| [http4k](https://http4k.org/) | `org.http4k:http4k-core` | routing DSL, `Status`/`Response` factories, typed `Lens` |
| [kotlinx-datetime](https://github.com/Kotlin/kotlinx-datetime) | `org.jetbrains.kotlinx:kotlinx-datetime-jvm` | multi-file-class merging, default-parameter bridge |
| [OkHttp](https://square.github.io/okhttp/) | `com.squareup.okhttp3:okhttp-jvm` | `RequestBody` construction |
| [kotlinx-coroutines](https://github.com/Kotlin/kotlinx.coroutines) | `org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm` | `Job`/`Flow`/`Deferred`, bridged via `kettle-runtime` |
| kotlinx-atomicfu | `org.jetbrains.kotlinx:atomicfu-jvm` | KMP `actual` typealias to a generic platform class |
| kotlinx-serialization-core | `org.jetbrains.kotlinx:kotlinx-serialization-core-jvm` | real multiplatform `-jvm` jar, end to end |
| ktor-client-core | `io.ktor:ktor-client-core-jvm` | real multiplatform `-jvm` jar, end to end |

```scala
import arrow.core.*

val r: Either[String, Int] = Either.Right(42)
r.swap()                 // Left(42) — real arrow-core-jvm, pattern-matchable
```

```scala
import org.http4k.lens.Path

val idLens = Path.of("id", "", java.util.Collections.emptyMap())
idLens.extract(req)      // real http4k Lens, real extraction
```

```scala
import kotlinx.coroutines.flow.{flowOf, onEach}
import halotukozak.kettle.runtime.suspend

// Flow.onEach takes a suspend action; suspend turns a plain Scala function into one
flowOf(1, 2, 3).onEach(suspend: (v: Int) =>
  println(v)
)
```

## Runtime helpers

The artifacts that Scala code needs for `suspend` functions, kotlinx-coroutines and the helpers below are described on the [Runtime](runtime.md) page.

| Helper | Artifact | What it does |
|---|---|---|
| `KTypeOf[T]` | `kettle-runtime-reflect` | Derives a `kotlin.reflect.KType` for a Scala type, equal (`==` and `hashCode`) to what kotlinc's `typeOf<T>()` returns. It is a `KType`: summon it with `summon[KTypeOf[T]]` or take it as a `using` parameter. |
| `KClassOf[T]` | `kettle-runtime-reflect` | Gives the `kotlin.reflect.KClass` of a Scala type, equal (`==` and `hashCode`) to what kotlinc's `T::class` returns. It is the classifier of the `KTypeOf[T]`, so no extra macro runs. It is a `KClass`: `summon[KClassOf[T]]` or a `using` parameter. `T::class.java` is `kotlin.jvm.JvmClassMappingKt.getJavaClass(summon[KClassOf[T]])`. |

Limits of `KTypeOf`:

- Nullable types (`T?`) need `-Yexplicit-nulls` in the consumer. Without the flag `X | Null` collapses to `X` before the macro runs, so the result is the non-null `KType`.
- `java.util.List`, `Collection`, `Set` and `Map` give the read-only Kotlin view (`List<T>`, not `MutableList<T>`). Mutable views are not derived yet.
- Type arguments are invariant unless a Scala wildcard bound says otherwise; `?` is a star projection.
- A Scala-only type (`scala.Option`, `scala.collection.immutable.List`, tuples, `Unit`), an intersection type, a union that is not `X | Null`, a bounded wildcard with both bounds, and an abstract type parameter without its own `KTypeOf` given are compile errors that name the type.
- Each call site costs roughly 1 s of compile time per 100 expansions.

Limits of `KClassOf`:

- It takes the limits of `KTypeOf`: the same types are accepted and the same ones are refused, and a type parameter needs a `KTypeOf` given of its own.
- Type arguments and nullability are dropped, as in Kotlin: `List<User>` and `List<User>?` both give `java.util.List`.
- `Int` gives the primitive `int` through `getJavaClass`, as `Int::class.java` does; `java.lang.Integer` gives an equal `KClass`.
- The `KClass` comes from kotlin-stdlib only, so members that need kotlin-reflect (`members`, `primaryConstructor`) are not available unless kotlin-reflect is on the classpath.

## See it running

| Example | Shows |
|---|---|
| [`feature-showcase`](../../examples/feature-showcase/) | The full construct map, one demo per row above |
| [`consumer-showcase`](../../examples/consumer-showcase/) | Consumer-only path — Arrow, http4k, kotlinx-datetime, OkHttp, zero Kotlin toolchain |
| [`coroutines-showcase`](../../examples/coroutines-showcase/) | `suspend fun`, `Flow`, real `kotlinx-coroutines-core` |

## Delivery

| Build tool | Status |
|---|---|
| Gradle | ✅ author-side + consumer-side |
| sbt | ✅ consumer-side, one `addSbtPlugin` line |
| Mill | ✅ consumer-side, one `KettleModule` mixin |
| scala-cli | ✅ via `scala-cli export --sbt\|--mill` + the matching plugin |

See [`usage.md`](usage.md) for setup per tool, [`overview.md`](overview.md) for how derivation
works under the hood.
