# Runtime

Most Kotlin code is called from Scala with nothing but the derived jar. A few Kotlin features need a small piece of Scala on the classpath, because the compiled Kotlin has a shape a plain Scala call site cannot produce. Kettle ships that piece as two artifacts, so you take only what you use.

| Artifact | What it gives you | Needed for |
|---|---|---|
| `kettle-runtime` | the bridge to Kotlin `suspend` functions, the `Unit` conversions, the derived Kotlin standard library and `Capture[T]` | calling a `suspend fun`, passing a Scala function where Kotlin expects a suspend lambda, `kotlin.sequences` extensions, any call to a name that has a `suspend` overload, such as `bind()` inside Arrow's `either`, and reified functions that read their type from an object's generic superclass, such as Kodein's `bindSingleton` |
| `kettle-runtime-reflect` | `KTypeOf[T]` and `KClassOf[T]` | Kotlin functions that take a `KType` or a `KClass`, and the `typeOf` variants of reified functions |

## kettle-runtime

A derived `suspend fun` has the shape kotlinc compiles it to: a trailing `Continuation` parameter, and a result that is either the value or a marker that the call suspended. `kettle-runtime` turns that into ordinary Scala.

```scala
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Future

val answer: Future[Int] = Future.fromSuspend(triple(7))
```

`Future.fromSuspend` runs the call and completes the `Future` when the Kotlin coroutine resumes, in the same thread or later.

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

The same artifact holds two more things. The `Unit` conversions let a Scala function that returns `()` stand in for one that returns `kotlin.Unit`. And the derived Kotlin standard library lets Scala see extension functions such as `map` and `toList` on `kotlin.sequences.Sequence`, after `import kotlin.sequences.{map, toList}`.

### Capture

Some Kotlin libraries read a type argument back from the generic superclass of an anonymous object: Kodein's `bindSingleton` builds an `object : TypeReference<T>() {}` and asks it for `T`. A `ClassTag` is only the erasure, so `List[String]` would arrive as `List`. A derived function of this kind takes `using Capture[T]` instead. scalac writes the `Capture` at the call site with the full type in its generic superclass, and `kettle-runtime` copies the library's anonymous class with that type as its superclass argument. A call site with a concrete type needs nothing else:

```scala
package kettle.consumer.kodein

import org.kodein.di.*

import scala.jdk.CollectionConverters.*

object BindProbe:
  def run: String =
    val di = DI(
      false,
      b =>
        bindSingleton[Map[String, List[String]]](b)(null, null, false, _ => Map.empty)
        bindSingleton[List[String]](b)(null, null, false, _ => Nil)
        bindSingleton[String](b)(null, null, false, _ => "hello")
    )
    di.container.tree.bindings.keySet.asScala.map(_.`type`.toString).toList.sorted[String].mkString("\n")
```

The bindings are keyed `kotlin.String`, `scala.collection.immutable.List<kotlin.String>` and `scala.collection.immutable.Map<kotlin.String, scala.collection.immutable.List<kotlin.String>>`.

Limits of `Capture`:

- A primitive type argument is written as `Object` by scalac, so `List[Int]` and `List[Long]` give the same captured type. Kotlin keeps them apart.
- An abstract type parameter has no `Capture`: a call from `def f[T](...)` is a compile error, because no `ClassTag[T]` exists for the given to use. With `def f[T: ClassTag](...)` the call compiles and fails at run time with `cannot capture the abstract type T`; it never binds under `kotlin.Any`.
- A wildcard, array or parameterized type is captured; a type variable is not.
- The anonymous class is copied once for each captured type and cached, which costs about 150 microseconds the first time.
- The class must be plain: no state, no interfaces, one constructor without arguments. A function with more than one reified type parameter is not derived.

## kettle-runtime-reflect

`KTypeOf[T]` gives the `kotlin.reflect.KType` that kotlinc's `typeOf<T>()` gives, equal under `==` and `hashCode`. Summon it with `summon[KTypeOf[T]]` or take it as a `using` parameter; it is a `KType`. `KClassOf[T]` gives the `KClass` of `T::class` in the same way and is the classifier of the `KTypeOf[T]`, so no extra macro runs. `T::class.java` is `kotlin.jvm.JvmClassMappingKt.getJavaClass(summon[KClassOf[T]])`. It is a separate artifact because it brings a macro with it, which a project that only calls `suspend` functions does not need.

Limits of `KTypeOf`:

- Nullable types (`T?`) need `-Yexplicit-nulls` in the consumer. Without the flag `X | Null` collapses to `X` before the macro runs, so the result is the non-null `KType`.
- `java.util.List`, `Collection`, `Set` and `Map` give the read-only Kotlin view (`List<T>`, not `MutableList<T>`).
- Type arguments are invariant unless a Scala wildcard bound says otherwise; `?` is a star projection.
- A Scala class (`scala.Option`, `scala.collection.immutable.List`, a tuple) is described by its own class and type arguments, as any JVM class is. Kotlin code that decodes by `KType` (a serialization library, say) knows nothing of such a class and fails when it runs.
- An intersection type, a union that is not `X | Null`, a bounded wildcard with both bounds, and an abstract type parameter without its own `KTypeOf` given are compile errors that name the type. `Nothing` and `Null` are described by `scala.runtime.Nothing$` and `Null$`, `AnyVal` and `Matchable` by `Object`, and `Unit` by `BoxedUnit`.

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
