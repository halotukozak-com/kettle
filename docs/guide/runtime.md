# Runtime

Most Kotlin code is called from Scala with nothing but the derived jar. A few Kotlin features need a small piece of Scala on the
classpath, because the compiled Kotlin has a shape a plain Scala call site cannot produce. Kettle ships that piece as three
artifacts, so you take only what you use.

| Artifact | What it gives you | Needed for |
|---|---|---|
| `kettle-runtime` | the bridge to Kotlin `suspend` functions, the `Unit` conversions and the derived Kotlin standard library | calling a `suspend fun`, passing a Scala function where Kotlin expects a suspend lambda, `kotlin.sequences` extensions, Arrow `either { ... bind() }` |
| `kettle-coroutines-runtime` | `Job`, `CoroutineScope`, `Deferred`, `Dispatchers`, `launch`, `async` and `Flow` from Scala | working with kotlinx-coroutines directly |
| `kettle-runtime-reflect` | `KTypeOf[T]` and `KClassOf[T]` | Kotlin functions that take a `KType` or a `KClass`, and the `ClassTag`-free variants of reified functions |

## kettle-runtime

A derived `suspend fun` has the shape kotlinc compiles it to: a trailing `Continuation` parameter, and a result that is either the
value or a marker that the call suspended. `kettle-runtime` turns that into ordinary Scala.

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

The same artifact holds two more things. The `Unit` conversions let a Scala function that returns `()` stand in for one that
returns `kotlin.Unit`. And the derived Kotlin standard library lets Scala see extension functions such as `map` and `toList` on
`kotlin.sequences.Sequence`, after `import kotlin.sequences.{map, toList}`.

## kettle-coroutines-runtime

Builds on `kettle-runtime` and adds what a Scala caller needs from kotlinx-coroutines: real `Job` and `CoroutineScope` values,
`Deferred`, `Dispatchers`, `launch` and `async`, and construction and collection of a `Flow`, with a cancelled parent cancelling
its children as it does in Kotlin.

## kettle-runtime-reflect

`KTypeOf[T]` gives the `kotlin.reflect.KType` kotlinc's `typeOf<T>()` would give, and `KClassOf[T]` the `KClass` of `T::class`.
It is a separate artifact because it brings a macro with it, and a project that only calls `suspend` functions does not need
that. What each one accepts and refuses is listed under [Runtime helpers](features.md#runtime-helpers).

## Getting it onto the classpath

The sbt, Mill and Gradle plugins substitute the derived jars of your Kotlin dependencies. They do not add the runtime artifacts
for you, so a project that uses one of the features above declares the artifact itself. Code that does not use them compiles
without it.

The artifacts use the group `com.halotukozak`. On sbt, `kettle-runtime` goes on the compile and runtime classpath, and its
`derived-stdlib` variant on the runtime classpath only:

```scala
libraryDependencies ++= Seq(
  "com.halotukozak" % "kettle-runtime" % "1.0.0",
  ("com.halotukozak" % "kettle-runtime" % "1.0.0" % Runtime).classifier("derived-stdlib"),
)
```

The `derived-stdlib` variant holds the derived Kotlin standard library that `kettle-runtime` was compiled against. Gradle picks it
up on its own through variant-aware resolution; sbt has to ask for it by name. Without it a run fails with
`NoClassDefFoundError: kotlin/coroutines/EmptyCoroutineContext$`, not at compile time. Keep it off the compile classpath, or Scala
resolves `kotlin.Unit` against the derived view instead of the plain one.

`kettle-runtime-reflect` is a plain dependency, `"com.halotukozak" % "kettle-runtime-reflect" % "1.0.0"`.
`kettle-coroutines-runtime` is not published yet; whether it will be is still open.

Nothing is on Maven Central yet. These are the coordinates a release will carry; see
[`publishing.md`](../contributing/publishing.md) for how the artifacts are built and resolved today.
