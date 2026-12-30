# Features

Which Kotlin constructs Kettle derives, and how they look from Scala 3. A row means the construct works. Where a corner of it is refused, the row links to the matching section of [Unsupported features](unsupported-constructs.md). Scala sees real TASTy, not a Java-interop shim. To install, see [Usage](usage.md).

## Core language

| Kotlin | In Scala |
|---|---|
| `class` / `interface` with inheritance | the same class or trait, with the same inheritance edges |
| Generics with `in` / `out` | type parameters with `-` / `+` variance |
| Use-site `in` projection (`Column<in S>`, Java `? super S`) | a lower-bounded wildcard, `Column[? >: S]`, so a `Column[Int]` meets a bound such as `S : T`, `T : Comparable<T>`, which scalac's `Int` fails when the argument is invariant |
| Use-site `out` projection (`MutableList<out Number>`) | an upper-bounded wildcard, `java.util.List[? <: Number]`, so an `ArrayList[Integer]` is accepted. An `Array<out T>` keeps its element type |
| `Array<T>` of a type parameter | `Array[T & AnyRef]` when `T` has no class bound, the way Scala reads a Java `T[]`; it links against kotlinc's `Object[]` |
| `Array<Int>` (any primitive-backed element) | `Array[Integer]`, since kotlinc compiles it to `Integer[]`; `IntArray` is the one that maps to `Array[Int]` |
| `Any` as a non-null, non-`vararg` function parameter | `scala.Any`, so a value class, a `String` or an `Int` can be passed; its JVM descriptor stays `Object`. A return, a type argument, a bound, a property and `Any?` stay `Object`. A Scala class overriding such a member writes `a: Any` |
| `Nothing?` parameter of a member, also of a nested class (`fun pick(other: A, marker: Nothing?)`) | takes `null`: `plain.pick("x", null)` |
| Top-level functions and properties | plain members of the package, no wrapper class |
| `object` and `companion object` | the Kotlin class plus one stable value that is Kotlin's own instance, so identity, `when` over sealed objects and passing the object into Kotlin work; the companion of a nested class or interface is reachable as `Outer.In.make()` and as `Outer.In.Companion.make()`; a jar derived by an earlier version has the old `Foo$` shape and must be re-derived; [limits](unsupported-constructs.md#object-and-companion-shapes) |
| `data class` | a `case class` with `copy` (every field can be omitted or set by name, through `copy$default$N` getters), `equals`, `hashCode`, `unapply` and a `Mirror.Product` |
| `enum class` | a Scala 3 `enum` with `values`, `valueOf` and `ordinal` |
| `sealed class` / `sealed interface` | a `sealed trait`, so `match` is checked for exhaustiveness and `when` over it becomes an exhaustive `match`; this also holds when a child is declared inside another class, whether that is the sealed type itself, a sibling in the same class or an unrelated class. A hierarchy with a child Kettle does not emit stays an ordinary open type and Kettle reports why |
| Extension functions | extension methods, called with dot syntax |
| Method bodies | not translated: the Scala method calls kotlinc's own bytecode |

## Language extras

| Kotlin | In Scala |
|---|---|
| Default and named parameters | default and named arguments, including any omittable subset of non-trailing defaults; [limits](unsupported-constructs.md#default-argument) |
| Operator overloading | `+`, `-`, `*`, `apply`, `update` and the other operators |
| Extension properties | an `extension` getter `def value` and, for a `var`, a setter `def value_=`; [limits](unsupported-constructs.md#extension-property) |
| Operator on a member extension (`operator fun Recv.get(i)`) | `recv(i)` and `a + b` after importing the owner |
| Nullable types (`T?`) | plain `T`, or the boxed `java.lang` wrapper for a primitive |
| Nullable return type (`fun f(): String?`) | `String \| Null`, which erases to `String`, so the JVM signature is unchanged. Without `-Yexplicit-nulls` it behaves like `String`; with `-Yexplicit-nulls` scalac forces the caller to handle `null`. Parameters and properties stay plain `T`; a primitive or value-class return keeps its boxed type |
| Delegated properties | ordinary properties |
| Companion factory (`operator fun invoke`) | `apply`, so `Coord(7, 8)` reads like a constructor |
| `protected` members of a class | `protected`, so a Scala subclass can call and override them; [limits](unsupported-constructs.md#limits-that-follow-from-a-jvm-or-scala-rule) |
| `internal` visibility | left out of the emitted TASTy, so Scala cannot call it; an `internal` value class constructor ships as `private[<package>]` |
| `@JvmInline value class` | its own Scala type at direct, generic, nullable and `Any` positions, constructed with the companion `apply`; with `valueClassAnyVal` a primitive-backed one is a Scala `AnyVal` class, see [limits](unsupported-constructs.md#value-classes-as-scala-anyval) and [general limits](unsupported-constructs.md#jvminline-value-class) |
| Reified type parameters (`inline fun <reified T>`) | an unused parameter becomes an ordinary generic function; a body that needs the class takes `using ClassTag[T]`, and one that needs `typeOf` takes `using KTypeOf[T]`; one that reads the type from an anonymous object's generic superclass (Kodein's `bindSingleton`) becomes an `inline` method that needs `kettle-runtime-reflect` on the compile classpath; [limits](unsupported-constructs.md#reified-type-parameter) |
| Unsigned primitives (`UInt`, ...) | their own Scala type at direct non-null positions; built from Scala with the `kettle-runtime` literal conversions (literals only) or `value.toUInt()` after `import kotlin.*`; [limits](unsupported-constructs.md#jvminline-value-class) |
| Function literal with receiver | a function value; the DSL feel does not carry over |
| Callable and property references as values | `FunctionN` lambdas |
| A function value returned from Kotlin (`(Int) -> Int`) | `kotlin.jvm.functions.Function1`; with `import halotukozak.kettle.runtime.*` it is called as `f(x)` and used as `Int => Int` |
| Functional interfaces (SAM) | Scala 3's own SAM conversion |
| `typealias` | a Scala 3 `type` alias |
| Interface delegation (`by`) | forwarding members |
| Generic-constructor type inference | the same inference as for a Scala class |
| `inner class` (one level or nested chains) | an inner class that takes the outer instance as its first constructor parameter, not Scala's `outer.Inner` |
| F-bounds (`Sorter<T : Comparable<T>>`) | class level with a single self-referencing bound; [limits](unsupported-constructs.md#f-bounded-method-type-parameter) |
| `suspend fun` and `Flow` | a `Future` through `kettle-runtime`; see [Runtime](runtime.md) |
| `typeOf<T>()` and `T::class` | `KTypeOf[T]` and `KClassOf[T]` from `kettle-runtime-reflect`; see [Runtime](runtime.md) |

### Calling builder lambdas from Scala

Arrow's `Raise` builders (`either`, `recover`, `eagerEffect`) take a lambda with a receiver, which Scala gets as an ordinary parameter. Import its members to call them:

```scala
import arrow.core.raise.either

val sum = either[String, Int] { raise =>
  import raise.*
  parse("20").bind() + parse("22").bind()
}
```

`bind()` needs `kettle-runtime`; see [Runtime](runtime.md). Two more things to watch:

- **Give explicit type arguments to an overloaded builder.** `recover` has sync, suspend and curried variants; without `recover[String, Int](...)` overload resolution can pick the wrong one.
- **Call the derived package member, never an `XxxKt` class.** The jar keeps the original `RaiseKt` class next to the derived one, and importing it bypasses Kettle.

### Kotlin reflection

Kotlin's reflection API works from Scala as it does from Java. `KClass`, property references and function references need only `kotlin-stdlib`. `members`, `parameters`, `returnType`, `call` and `callBy` also need `org.jetbrains.kotlin:kotlin-reflect` at run time: without it they compile, then throw `KotlinReflectionNotSupportedError`.

A function reference appears in Scala as `kotlin.reflect.KFunction[R]`. Cast it to call it:

```kotlin
val squareRef: KFunction1<Int, Int> = ::square
```

```scala
val square = squareRef.asInstanceOf[kotlin.jvm.functions.Function1[Int, Int]]
square.invoke(7) // 49
```

## Context parameters and Mirror

| Kotlin | In Scala |
|---|---|
| `context(name: Type)` | a `using` clause, the last one when the function has [defaults](unsupported-constructs.md#default-argument) |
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
