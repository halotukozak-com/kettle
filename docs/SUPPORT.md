# What Kettle supports

Kotlin → Scala 3, two ways in: a compiler plugin for your own Kotlin sources, or point it at any
already-published Kotlin jar. Either way, Scala sees real TASTY — not a Java-interop shim.

## Add it

```kotlin
// build.gradle.kts, Kotlin side
plugins { id("dev.kettle") version "..." }
```

```scala
// build.sbt / Mill, Scala side — consuming an already-published jar
addSbtPlugin("dev.kettle" % "kettle-sbt-plugin" % "...")
```

One line. No producer-side step needed to consume a plain Maven Central jar.

## Write Kotlin, call it like Scala

```kotlin
// Kotlin
data class Point(val x: Int, val y: Int)
sealed interface Shape
data class Circle(val r: Double) : Shape
```

```scala
// Scala 3 — real case class, real pattern matching, real exhaustiveness
val p = Point(3, 4)
val Point(x, y) = p
val shape: Shape = Circle(2.0)
val area = shape match
  case Circle(r) => math.Pi * r * r
```

## At a glance

| Area | Support | Example |
|---|---|---|
| Classes, interfaces, generics (`in`/`out`) | ✅ | `class Box<out T>(val value: T)` → Scala `+T` |
| `data class` | ✅ | → Scala case class: `copy`/`equals`/`unapply` all real |
| `enum class` | ✅ | → Scala 3 `enum`: `values`/`valueOf`/exhaustive `match` |
| `sealed class`/`sealed interface` | ✅ | → `sealed trait` + case hierarchy, compiler-checked exhaustiveness |
| `object` / companion `object` | ✅ | Real `MODULE$`-backed singleton, callable from Scala |
| Extension functions | ✅ | `fun String.shout()` → `"hi".shout` |
| Context parameters | ✅ | `context(db: Db)` → Scala `using` clause |
| `scala.deriving.Mirror` | ✅ | Works out of the box — no `derives` clause needed |
| Default & named parameters | ✅ | Trailing-run defaults + named args, both ways |
| `@JvmInline value class` / unsigned ints | ✅ | Primitive/`String` underlying type, erased and forwarded |
| `typealias` | ✅ | Real Scala 3 `type` alias |
| `inner class` (single level) | ✅ | Outer instance folded into the constructor |
| `suspend fun` / kotlinx-coroutines | ✅ | `Job`/`Flow`/`Deferred` run for real, bridged via `kettle-runtime` |
| Kotlin Multiplatform (JVM `actual`) | ✅ | Reads the compiled `-jvm` jar like any other Kotlin jar |
| Real third-party libraries | ✅ | Arrow, http4k, kotlinx-datetime, OkHttp, ktor-client-core — unmodified, from Maven Central |
| `kotlin-reflect` (`KClass`/`KFunction`) | ⚠️ partial | Basics work with no extra jar; `.call(...)`/`.members` need the consumer's own `kotlin-reflect` |
| Reified generics (`inline fun <reified T>`) | ❌ permanent | Compiler-internal inlining — no bytecode shape to target |
| Compiler contracts / `@DslMarker` | ❌ permanent | Source-only hints with zero runtime trace |
| Scala 2 → TASTY | ❌ not started | Kotlin paths ship first |

Full list with every construct, mechanism, and its proof: [`FEATURE_PARITY.md`](FEATURE_PARITY.md).

## Real libraries, running for real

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
import kotlinx.coroutines.flow.FlowKt
import dev.kettle.runtime.suspend

// real suspend-shaped Flow.onEach, driven from a plain Scala function via kettle-runtime's bridge
val decorated = FlowKt.onEach(flow, suspend[Int, Unit] { v => println(v) })
```

Every one of these is a real, unmodified jar from Maven Central — nothing patched, nothing vendored
unless an example says so.

## See it running

| Example | Shows |
|---|---|
| [`feature-showcase`](../examples/feature-showcase/) | The full construct map, one demo per row above |
| [`arrow-showcase`](../examples/arrow-showcase/) | Compiler-plugin path, real vendored Arrow |
| [`consumer-showcase`](../examples/consumer-showcase/) | Consumer-only path — Arrow, http4k, kotlinx-datetime, OkHttp, zero Kotlin toolchain |
| [`coroutines-showcase`](../examples/coroutines-showcase/) | `suspend fun`, `Flow`, real `kotlinx-coroutines-core` |

## Delivery

| Build tool | Status |
|---|---|
| Gradle | ✅ author-side + consumer-side |
| sbt | ✅ consumer-side, one `addSbtPlugin` line |
| Mill | ✅ consumer-side, one `KettleModule` mixin |
| scala-cli | ✅ via `scala-cli export --sbt\|--mill` + the matching plugin |

See [`USAGE.md`](USAGE.md) for setup per tool, [`ARCHITECTURE.md`](ARCHITECTURE.md) for how derivation
works under the hood, and [`FEATURE_PARITY.md`](FEATURE_PARITY.md) for the full, evidence-backed list.
