# Runtime

Most Kotlin code is called from Scala with nothing but the derived jar. A few Kotlin features need a small piece of Scala on the classpath, because the compiled Kotlin has a shape a plain Scala call site cannot produce. Kettle ships that piece as two artifacts, so you take only what you use.

| Artifact | What it gives you | Needed for |
|---|---|---|
| `kettle-runtime` | the bridge to Kotlin `suspend` functions, the `Unit` conversions, the raw `Result` type and the derived Kotlin standard library | calling a `suspend fun`, implementing or calling an abstract member with a `Result` parameter, passing a Scala function where Kotlin expects a suspend lambda, `kotlin.sequences` extensions, and any call to a name that has a `suspend` overload, such as `bind()` inside Arrow's `either` |
| `kettle-runtime-reflect` | `KTypeOf[T]` and `KClassOf[T]` | Kotlin functions that take a `KType` or a `KClass`, and the `typeOf` variants of reified functions |

## kettle-runtime

A derived `suspend fun` has the shape kotlinc compiles it to: a trailing `Continuation` parameter, and a result that is either the value or a marker that the call suspended. `kettle-runtime` turns that into ordinary Scala.

```scala
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Future

val answer: Future[Int] = Future.fromSuspend(triple(7))
```

`Future.fromSuspend` runs the call and completes the `Future` when the Kotlin coroutine resumes, in the same thread or later.

A derived signature types a `Unit` type argument as `scala.Unit`, so its continuation is `Continuation[Unit]`. A Kotlin class that Scala reads from the class file, such as `DelayKt`, asks for `Continuation[? >: kotlin.Unit]` instead. With `import halotukozak.kettle.runtime.*`, a `Continuation[Unit]` in scope is also a `Continuation[kotlin.Unit]`:

```scala
Future.fromSuspend[Unit]:
  DelayKt.delay(30L, summon[Continuation[kotlin.Unit]]).asInstanceOf[Unit | CoroutineSuspended]
```

The reverse does not hold: a derived signature does not accept a `Continuation[kotlin.Unit]`.

Where Kotlin expects a suspend lambda, `suspend` turns a Scala function into one:

```scala
import halotukozak.kettle.runtime.*
import kotlinx.coroutines.flow.{Flow, flowOf, onEach}
import scala.collection.mutable.ListBuffer

val seen = ListBuffer[Int]()
val decorated: Flow[Int] = flowOf(1, 2, 3).onEach(suspend { (v: Int) =>
  seen += v
  ()
})
```

The same artifact holds four more things. The unsigned conversions turn a non-negative `Int` or `Long` literal into `UInt` or `ULong`, an `Int` literal from 0 to 255 into `UByte` and one from 0 to 65535 into `UShort`, where Kotlin expects one, so `addU(2, 3)` compiles; a variable or an out-of-range literal is rejected, as in Kotlin. The `Unit` conversions let a Scala function that returns `()` stand in for one that returns `kotlin.Unit`. The function conversions work both ways for arities 0 to 22: a Scala function stands in for a `kotlin.jvm.functions.FunctionN`, and a Kotlin function value that comes back from Kotlin (`fun twice(): (Int) -> Int`, `val handler: (Int) -> Int`) can be called as `twice()(4)` and `handler(1)`, assigned to `Int => Int` and passed to `List.map`. A `kotlin.Unit` result becomes a Scala `Unit`. With `import halotukozak.kettle.runtime.*` no `.invoke` is needed. And the derived Kotlin standard library lets Scala see extension functions such as `map` and `toList` on `kotlin.sequences.Sequence`, after `import kotlin.sequences.{map, toList}`.

Against the plain `kotlin-stdlib`, Scala has no way to build a `kotlin.time.Duration`. `toKotlinDuration` makes one from a `FiniteDuration`:

```scala
import halotukozak.kettle.runtime.toKotlinDuration
import scala.concurrent.duration.*

millis(1500.millis.toKotlinDuration)
```

The conversion goes through nanoseconds and allocates nothing beyond the value.

## Raw `Result` values

Where Kotlin declares a `kotlin.Result<T>` parameter, it passes the bare value on success and the internal `Result$Failure` on failure, so the value cannot be cast to `kotlin.Result`. `halotukozak.kettle.runtime.Result[T]` is the type of that value. It is opaque, erases to `Object` and converts only where you ask.

- Read it with `toTry`, `toEither`, `getOrThrow`, `isSuccess`, `isFailure` or `exceptionOrNull`.
- Build one with `Result.success`, `Result.failure` or `Result.fromTry`.
- `Result.wrap` unboxes a `kotlin.Result`. A box passed on as it is would reach Kotlin as a successful value holding the box.
- `Result.box` is the inverse: it wraps a raw value in a `kotlin.Result`, for a Kotlin function whose parameter is declared as `kotlin.Result<T>` and takes a failure from Scala.

A derived abstract member or `fun interface` with a direct, non-null `Result` parameter or receiver declares it with this type, so a Scala class or lambda can implement it and Scala can call it. With Kotlin's `fun interface Sink { fun accept(result: Result<String>): String }`:

```scala
val sink: Sink = result => result.toTry.toString
```

Elsewhere a `kotlin.Result` stays a `kotlin.Result`: a return type, a generic argument (`Producer<Result<Int>>`, `List<Result<Int>>`, `Holder<Result<Int>>`), a function-typed parameter and a receiver are boxed by Kotlin on the way in and out, so a failure read from them is an ordinary `kotlin.Result` and needs no cast and no `Result.wrap`.

Such a member needs `kettle-runtime` on the compile and runtime classpath. Members of kotlin-stdlib and an abstract `resumeWith` keep `Object`.

Interface members returning `kotlin.Result` derive in every shape: a nullable return (`fun pending(): Result<Int>?`), an abstract or default `suspend` member (`suspend fun fetch(): Result<Int> = ...`) and the plain non-null return. A Scala class implements the abstract ones and a Kotlin caller reaches the implementation; the default `suspend` member is `final` in Scala, so a Scala class cannot override it (`cannot override final member`) and Kotlin callers always run the Kotlin body. A `kotlin.Result` parameter of the primary constructor derives, nullable or not, in a top-level, nested, inner, abstract, sealed, data or enum class, and so does an abstract property of a nullable `kotlin.Result`. A data class with a non-null `kotlin.Result` parameter keeps its constructor, `copy`, `componentN` and equality. Only a non-null parameter of a `private` or `protected` primary constructor is refused, see [unsupported constructs](unsupported-constructs.md#jvminline-value-class).

## kettle-runtime-reflect

`KTypeOf[T]` gives the `kotlin.reflect.KType` that kotlinc's `typeOf<T>()` gives, equal under `==` and `hashCode`. Summon it with `summon[KTypeOf[T]]` or take it as a `using` parameter; it is a `KType`. `KClassOf[T]` gives the `KClass` of `T::class` in the same way and is the classifier of the `KTypeOf[T]`, so no extra macro runs. `T::class.java` is `kotlin.jvm.JvmClassMappingKt.getJavaClass(summon[KClassOf[T]])`. It is a separate artifact because it brings a macro with it, which a project that only calls `suspend` functions does not need. A function that asks for `typeOf` derives as an `inline` method that passes the `KTypeOf` given, so only a call of that method, or of one with a captured superclass type, needs it on the compile classpath.

Limits of `KTypeOf`:

- Nullable types (`T?`) need `-Yexplicit-nulls` in the consumer. Without the flag `X | Null` collapses to `X` before the macro runs, so the result is the non-null `KType`.
- `java.util.List`, `Collection`, `Set` and `Map` give the read-only Kotlin view (`List<T>`, not `MutableList<T>`).
- Type arguments are invariant unless a Scala wildcard bound says otherwise; `?` is a star projection.
- A Scala class (`scala.Option`, `scala.collection.immutable.List`, a tuple) is described by its own class and type arguments, as any JVM class is. Kotlin code that decodes by `KType` (a serialization library, say) knows nothing of such a class and fails when it runs.
- An intersection type, a union that is not `X | Null`, a bounded wildcard with both bounds, and an abstract type parameter without its own `KTypeOf` given are compile errors that name the type. `Nothing` and `Null` are described by `scala.runtime.Nothing$` and `Null$`, `AnyVal` and `Matchable` by `Object`, and `Unit` by `BoxedUnit`.

### Captured superclass types

Some Kotlin libraries read a type argument back from the generic superclass of an anonymous object: Kodein's `bindSingleton` builds an `object : TypeReference<T>() {}` and asks it for `T`. A `ClassTag` is only the erasure, so `List[String]` would arrive as `List`. Kettle derives such a function as two methods. The flat one takes the object as its last argument. An `inline` one under the Kotlin name creates the object where the call is written, where `T` is known, and passes it to the flat one, so scalac writes the full type into the generic signature of the anonymous class. The call site needs no `given` and no import beyond the library's:

```scala
package kettle.consumer.kodein

import org.kodein.di.*

import scala.jdk.CollectionConverters.*

object BindProbe:
  def run: String =
    val di = DI(
      false,
      b =>
        bindSingleton(b)[Map[String, List[String]]](null, null, false, _ => Map.empty)
        bindSingleton(b)[List[String]](null, null, false, _ => Nil)
        bindSingleton(b)[String](null, null, false, _ => "hello")
        bindSingleton(b)[List[Int]](null, null, false, _ => Nil)
        bindSingleton(b)[List[Long]](null, null, false, _ => Nil)
    )
    di.container.tree.bindings.keySet.asScala.map(_.`type`.toString).toList.sorted[String].mkString("\n")
```

The bindings are keyed `kotlin.String`, `scala.collection.immutable.List<kotlin.String>`, `scala.collection.immutable.List<kotlin.Int>`, `scala.collection.immutable.List<kotlin.Long>` and `scala.collection.immutable.Map<kotlin.String, scala.collection.immutable.List<kotlin.String>>`. `List[Int]` and `List[Long]` stay apart. scalac writes a primitive type argument as `Object` in a generic signature, so a macro of `kettle-runtime-reflect` (`Boxed`) first replaces each primitive with its Java box, as kotlinc does.

Because the type is fixed where the call is written, a method that passes on its own type parameter has to be `inline` too. A plain generic method is a compile error that names the type (`cannot capture the abstract type T`), and an `inline` one passes its concrete type on (fixture `kodein-di-bind-singleton-inline-generic-caller`).

A function with several reified type parameters works the same when each one is captured by its own object expression, as in Kodein's `bindFactory[A, T]`: the flat method takes one object for each parameter, in the order of the type parameters, and the `inline` one nests a `Boxed` match for each (fixture `kodein-di-bind-factory-two-captured-types`). Every reified parameter has to be captured this way.

`kettle-runtime-reflect` has to be on the compile classpath of the code that calls such a function, because the `inline` method expands a macro from it. The expansion does not use it at run time.

Limits of the captured type:

- A type that no generic signature can name is a compile error: an abstract type or type constructor (`T`, `F[Int]`, `Higher[F]`), also as a type argument, a wildcard bound or an array element; a union other than `X | Null` and an intersection, also when only one member is abstract; an opaque type; a match type that does not reduce; a type lambda that is not a class. An opaque type is refused rather than written as `Object`, because every opaque type would then key the same, where a Kotlin value class is a type of its own. Use a class or a Scala value class (`extends AnyVal`), which keeps its own class.
- Nullability has no generic signature and is dropped, so `T | Null` and `T` capture the same type.
- Compared with kotlinc: a primitive type, an array (`IntArray` is `Array[Int]`, `Array<Int>` is `Array[Integer]`) and a wildcard of a Java type are written as kotlinc writes them. A Kotlin interface carries its declaration-site variance into the signature (`List<Int>` is `List<? extends Integer>`, `(Int) -> Int` is `Function1<? super Integer, ? extends Integer>`), which scalac does not write: `Function1[Int, Int]` is `Function1<Integer, Integer>`, and a final upper bound loses its `? extends`. A library that keys on the exact `Type` sees a different key from the one Kotlin code makes for the same type.
- The class must be plain: no initializer block and no members of its own (so `object : Super<T>() {}` derives and one that overrides a method does not, also when the override never reads `T`), no state, no interfaces, one constructor without arguments. A function with several reified type parameters is derived this way only when each is captured by its own object expression, and one object expression whose superclass is generic in two of them is not. A context parameter is kept by both methods and comes first, `f[T](using c)(x)`; the flat method's last `using` arguments are the objects.
- A member of a top-level class, an extension member included, derives like a top-level function: the flat method is added to the class and the `inline` method calls it on `this` (fixture `http4k-format-jackson-as-a-captured-member`, Jackson's `asA`). A member of a nested class or of an interface is not derived.

Limits of `KClassOf`:

- It takes the limits of `KTypeOf`: the same types are accepted and the same ones refused.
- Type arguments and nullability are dropped, as in Kotlin: `List<User>` and `List<User>?` both give `java.util.List`.
- `Int` gives the primitive `int` through `getJavaClass`, as `Int::class.java` does; `java.lang.Integer` gives an equal `KClass`.
- The `KClass` comes from kotlin-stdlib only, so members that need kotlin-reflect (`members`, `primaryConstructor`) are unavailable unless kotlin-reflect is on the classpath.

## Getting it onto the classpath

The sbt, Mill and Gradle plugins substitute the derived jars of your Kotlin dependencies. They do not add the runtime artifacts, so a project that uses one of the features above declares the artifact itself. Code that does not use them compiles without it.

The artifacts use the group `com.halotukozak`. On sbt, `kettle-runtime` goes on the compile and runtime classpath, and its `derived-stdlib` variant on the runtime classpath only:

```scala
libraryDependencies ++= Seq(
  "com.halotukozak" % "kettle-runtime" % "1.0.0",
  ("com.halotukozak" % "kettle-runtime" % "1.0.0" % Runtime).classifier("derived-stdlib"),
)
```

The `derived-stdlib` variant holds the derived Kotlin standard library that `kettle-runtime` was compiled against. Without it a run fails with `NoClassDefFoundError: kotlin/coroutines/EmptyCoroutineContext$`, not at compile time. Keep it off the compile classpath, or Scala resolves `kotlin.Unit` against the derived view instead of the plain one.

`kettle-runtime-reflect` is a plain dependency, `"com.halotukozak" % "kettle-runtime-reflect" % "1.0.0"`. In Gradle and Mill, declare the same coordinates as ordinary dependencies; the sbt form above is the tested one.
