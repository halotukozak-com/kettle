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
| Extension properties | an `extension` getter `def value` and, for a `var`, a setter `def value_=`; [limits](unsupported-constructs.md#not-supported-yet-could-change) |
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

### Calling builder lambdas from Scala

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
| Metadata version skew | jars built by kotlinc 1.9 through 2.5 are consumed |
| Automatic jar substitution at build time | a Gradle artifact transform, an sbt or Mill classpath override |

## Kotlin Multiplatform, JVM `actual` target only

Kettle reads the compiled `-jvm` jar. `expect`, JS and Native output never reach it, so there is nothing there to derive from. A second `js()` or `linuxX64()` target is ignored.

| Kotlin | In Scala |
|---|---|
| `actual class`, `fun`, `val`, `object`, `interface` | derived exactly like the non-`actual` case |
| `actual annotation class` | no `.tasty`, as for a plain JVM annotation |
| `actual typealias`, monomorphic or to a generic platform class | the aliased type |
| `expect class` with an `actual companion object` | as in the plain case |
| Two files declaring the same top-level function name | co-located into one package object; [limits](unsupported-constructs.md#member-name-collision-with-a-synthesized-member) |

## Delivery

| Build tool | Status |
|---|---|
| Gradle | author-side and consumer-side |
| sbt | consumer-side, one `addSbtPlugin` line |
| Mill | consumer-side, one `KettleModule` mixin |
| scala-cli | through `scala-cli export --sbt` or `--mill` and the matching plugin |

See [Usage](usage.md) for setup per tool and [How it works](overview.md) for how derivation works.
