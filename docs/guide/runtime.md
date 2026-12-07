# Runtime

Most Kotlin code is called from Scala with nothing but the derived jar. A few Kotlin features need a small piece of Scala on the classpath, because the compiled Kotlin has a shape a plain Scala call site cannot produce. Kettle ships that piece as two artifacts, so you take only what you use.

| Artifact | What it gives you | Needed for |
|---|---|---|
| `kettle-runtime` | the bridge to Kotlin `suspend` functions, the `Unit` conversions and the derived Kotlin standard library | calling a `suspend fun`, passing a Scala function where Kotlin expects a suspend lambda, `kotlin.sequences` extensions, and for Arrow's `either { ... bind() }` to compile |
| `kettle-runtime-reflect` | `KTypeOf[T]` and `KClassOf[T]` | Kotlin functions that take a `KType` or a `KClass`, and the `typeOf` variants of reified functions |

## kettle-runtime

A derived `suspend fun` has the shape kotlinc compiles it to: a trailing `Continuation` parameter, and a result that is either the value or a marker that the call suspended. `kettle-runtime` turns that into ordinary Scala.

```scala
import halotukozak.kettle.runtime.*
import scala.concurrent.Future

val answer: Future[Int] = Future.fromSuspend(triple(7))
```

`Future.fromSuspend` runs the call and completes the `Future` when the Kotlin coroutine resumes, in the same thread or later.

Where Kotlin expects a suspend lambda, `suspend` turns a Scala function into one:

```scala
import kotlinx.coroutines.flow.{flowOf, onEach}
import halotukozak.kettle.runtime.suspend

flowOf(1, 2, 3).onEach(suspend: (v: Int) =>
  println(v)
)
```

The same artifact holds two more things. The `Unit` conversions let a Scala function that returns `()` stand in for one that returns `kotlin.Unit`. And the derived Kotlin standard library lets Scala see extension functions such as `map` and `toList` on `kotlin.sequences.Sequence`, after `import kotlin.sequences.{map, toList}`.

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

## Kotlin reflection from Scala

Kettle patches class files in place and never touches `@kotlin.Metadata`, so Kotlin's reflection API works from Scala as it does from Java. Kettle adds no reflection layer of its own.

- **Works with the `kotlin-stdlib` already on the classpath:** `KClass` (`simpleName`, `qualifiedName`, `.java`, `isInstance`), property references (`.get`, `.name`) and function references (a direct `.invoke`).
- **Needs `kotlin-reflect` on the runtime classpath:** `KClass.members`, `KCallable.parameters`, `KCallable.returnType`, `.call` and `.callBy`. These compile without the jar but throw `KotlinReflectionNotSupportedError` at run time. Add `org.jetbrains.kotlin:kotlin-reflect` as an ordinary runtime dependency at the same version as your `kotlin-stdlib`; the plugins pass it through unchanged.

From Scala, Kotlin properties appear as Java-style getters (`getSimpleName`, `getMembers`). `KFunction0`, `KFunction1` and so on exist only inside the Kotlin compiler, so a member declared `KFunction1<Int, Int>` appears as the arity-less `kotlin.reflect.KFunction[Int]`. Cast it to the matching function interface to call it:

```scala
val f1: kotlin.reflect.KFunction[Int] = FunctionHandles.squareRef
val r1 = f1.asInstanceOf[kotlin.jvm.functions.Function1[Int, Int]].invoke(7)
```
