# What Kettle supports

Kotlin → Scala 3, two ways in: a compiler plugin for your own Kotlin sources, or point it at any
already-published Kotlin jar. Either way, Scala sees real TASTy — not a Java-interop shim.

**Legend:** ✅ supported · ⚠️ partial · 🔭 deferred, could change · ❌ permanent boundary

## Add it

```kotlin
// build.gradle.kts, Kotlin side
plugins { id("com.halotukozak.kettle") version "<kettle-version>" }
```

```scala
// build.sbt / Mill, Scala side — consuming an already-published jar
addSbtPlugin("com.halotukozak" % "kettle-sbt-plugin" % "<kettle-version>")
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

## Core language

| Construct | | Notes |
|---|---|---|
| `class`/`interface` + inheritance | ✅ | real inheritance edges |
| Generics, `in`/`out` variance | ✅ | → Scala `-`/`+` |
| `Array<T>` of a type parameter | ✅ | → `Array[T & AnyRef]` when `T` has no class bound, the way Scala reads a Java `T[]`; it links against kotlinc's `Object[]` in parameter, return, receiver and constructor positions, takes any `Array[String]` and returns a usable array |
| Top-level functions/properties | ✅ | no synthetic wrapper class |
| `object` / companion `object` | ✅ | real `MODULE$` singleton |
| `data class` | ✅ | → case class: `copy`/`equals`/`hashCode`/`unapply`; an inner data class is rejected by kotlinc (measured on 2.0.21) |
| `enum class` | ✅ | → Scala 3 `enum` |
| `sealed class`/`sealed interface` | ✅ | → `sealed trait`, compiler-checked exhaustiveness |
| Extension functions | ✅ | dot-syntax |
| `when` over a sealed hierarchy | ✅ | → real `match` |
| Method bodies | ✅ | dispatches to kotlinc's own bytecode |

## Fidelity extras

| Construct | | Notes |
|---|---|---|
| Default & named parameters | ✅ | both directions; any omittable subset of non-trailing defaults, optionally with a trailing suffix |
| Operator overloading | ✅ | `+`, `-`, `*`, `apply`, `update`, ... |
| Operator on a member extension (`operator fun Recv.get(i)` inside a class or interface, also `suspend`) | ✅ | `recv(i)`, `a + b` after importing the owner; a member extension operator on a `suspend` function-typed receiver gets no operator alias, only the dot-syntax method |
| Nullable types (`T?`) | ✅ | plain `T`, or boxed `java.lang` wrapper for a primitive |
| Delegated properties | ✅ | |
| Mutable `var` properties | ✅ | real write-side backing |
| Companion factory (`operator fun invoke`) | ✅ | → Scala `apply` |
| `internal` visibility | ✅ | filtered out of the emitted TASTy entirely |
| `@JvmInline value class` | ✅ | direct, generic, nullable and `Any` positions; any representable underlying type; Scala-side construction via the companion `apply`, nested chains included; class properties, primary-constructor parameters and class member parameters |
| Reified type parameters (`inline fun <reified T>`) | ⚠️ | an unused parameter derives as an ordinary generic function; a body that only needs the class (`is`, `as`, `as?`, `T::class.java`) derives a variant taking `using ClassTag[T]`, default parameters included; `typeOf`, member functions and `vararg` parameters stay refused, see [`unsupported-constructs.md`](unsupported-constructs.md#reified-type-parameter) |
| Unsigned primitives (`UInt`, ...) | ✅ | keep their own Scala type at direct non-null positions; not constructible from Scala |
| Function literal with receiver | ✅ | functional use; DSL *feel* doesn't carry over |
| Callable/property references as values | ✅ | → `FunctionN` lambda |
| Functional interfaces (SAM) | ✅ | Scala 3's own SAM conversion |
| `typealias` | ✅ | real Scala 3 `type` alias |
| Interface delegation (`by`) | ✅ | |
| Multiple upper bounds — emission | ✅ | runtime round trip for all-interface case still open, see below |
| Generic-constructor type inference | ✅ | |
| `inner class` (single level) | ✅ | |
| F-bounds, class level (`Sorter<T : Comparable<T>>`) | ✅ | method-level case still open, see below |

## Context parameters & Mirror

| Construct | | Notes |
|---|---|---|
| `context(name: Type)` | ✅ | → Scala `using` clause |
| Context parameter + extension receiver together | ✅ | |
| `data class` `Mirror.Product` | ✅ | zero extra code — Scala 3's own typer synthesizes it from the case class |
| Sealed-hierarchy `Mirror.Sum` | ✅ | flat and nested hierarchies |
| `enum class` Mirror scaffolding | ⚠️ | `values`/`valueOf`/`fromOrdinal` ship; full `Mirror.Sum` not claimed |
| Arrow's `Raise` DSL (`either`/`ensure`/`raise`/`recover`) | ✅ | built on the context-parameter/extension mechanisms above; real published Arrow |

## Consumer-only path (no compiler plugin, any published jar)

| Capability | | Notes |
|---|---|---|
| Derivation from a plain published jar | ✅ | zero kotlinc dependency |
| Metadata version-skew tolerance | ✅ | jars built by kotlinc 1.9.x, 2.0.x, 2.1.x, 2.4.x and the current 2.5 line are consumed |
| Automatic jar substitution at build time | ✅ | Gradle artifact transform / sbt classpath override |

## Kotlin Multiplatform — JVM `actual` target only

Kettle reads the compiled `-jvm` jar. `expect`, JS and Native output never reach it — there's nothing there
to derive from.

| Construct | | Notes |
|---|---|---|
| `kotlin("multiplatform") { jvm() }` | ✅ | a second `js()`/`linuxX64()` target alongside is ignored |
| `actual class`/`fun`/`val`/`object`/`interface` | ✅ | derived exactly like the non-`actual` case |
| `actual annotation class` | ✅ | no `.tasty`, matching a plain-JVM control |
| Monomorphic `actual typealias` | ✅ | |
| `actual typealias` to a generic platform class | ✅ | consumer path only |
| Default parameter value on the `expect` side only | ✅ | kotlinc copies it before Kettle ever runs |
| `expect class` + `actual companion object` | ✅ | |
| Dotted common source-file names (`X.common.kt`) | ✅ | |
| Real published multiplatform jars | ✅ | `kotlinx-atomicfu`, `kotlinx-serialization-core`, `ktor-client-core` |
| Two files/facades declaring the same top-level FUNCTION name | ⚠️ | co-located into one package object; real Scala calls through the merged facade are proven for `kotlinx-datetime`'s `UtcOffset` (`kotlinx-datetime-utcoffset-factory-arities`) and `ktor-client-core`'s `HttpClient(engineFactory) { ... }`, while its two `HttpClientConfig<*>`-block overloads hit the invariant star-projection limit, not the merge; a top-level property and a same-named function across files are merged too, except a zero-argument function overload of the property's name, which is skipped and reported |
| Extension property with a receiver type (top-level, or a member extension of a class or interface) | ✅ | Scala spelling: an `extension` getter `def value` and, for a `var`, a setter `def value_=`, so `atomic.value` and `atomic.value = 7` work; proven on the published `arrow-atomic` (`AtomicReference<T>.value`, receiver spelled as the expanded `AtomicReference[T]`, not the `Atomic` alias) and `arrow-fx-stm` (the member extension `STM.value`) jars, plus generic, nullable, bounded and primitive receivers on fixtures; a JVM-renamed accessor (`@JvmName`) is derived from a jar but skipped in compiler-plugin (IR) mode |
| Extension property that declares context parameters | ❌ | skipped with the diagnostic `contextual property (has context parameters) is not representable here`; the Scala caller sees `value tagged is not a member of Int` |
| Secondary `actual constructor` behind an `internal` primary | ❌ | only the primary constructor is exposed |

## Real-world engine fixes

Things that used to crash against real third-party jars — fixed, proven against the unmodified library.

| Fix | | Notes |
|---|---|---|
| Corrupted derived classfile | ✅ | root-caused and fixed |
| `data object` | ✅ | derived as its own construct |
| `ByteArray` poisoning a whole overload cluster | ✅ | |
| Wrongly-abstract `open` methods with real bodies | ✅ | |
| JVM multi-file classes (`@JvmMultifileClass`) | ✅ | merged facade carries every part |
| Applied-type pickling, ctor/method positions | ✅ | |
| One bad unit no longer kills the whole derived jar | ✅ | isolated as a located skip |
| Typed `Lens` APIs with a generic owner | ✅ | e.g. http4k's `Query`/`Path` |
| Module-facade ctor with no accessible super-ctor getter | ✅ | reflective private-field read |
| Method type-param bound referencing an enclosing type param | ✅ | |
| Bounded method type params in facade forwarders | ✅ | |
| `@JvmField`-hoisted companion constants/factories | ✅ | |
| Generic-array `vararg` | ✅ | real `T*` syntax |
| `vararg` whose element is an array (`Array<T>`, `Array<String>`, `IntArray`) | ✅ | real `T*` syntax on top-level and object members; class members keep the host `Array` parameter |
| `object X : SomeGenericSuperclass(...)` | ✅ | |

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
val decorated = flowOf(1, 2, 3).onEach(suspend { (v: Int) => println(v) })
```

## Runtime helpers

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

## Not supported — permanent boundary

"Not supported" here means the construct exists and Kettle does not handle it. Cases that do not exist on a given
Kotlin line or Scala version are "not applicable" instead; see [`COMPATIBILITY.md`](../COMPATIBILITY.md).

| Construct | Why |
|---|---|
| Compiler contracts (`contract { ... }`) | source-only hint, zero runtime trace |
| `@DslMarker` scope isolation | no implicit-receiver-scoped lambda in Scala |
| `expect` declarations, JS/Native-aware facades | only the compiled JVM `actual` is ever read |
| `@JvmStatic`/`@JvmName`-aware javac interop semantics | the real-bytecode *effect* (renamed JVM name, static dispatch) already derives via ordinary mechanisms; only the javac-facing *reason* for the annotation (JavaBean naming, Java overload rules) is out of scope |
| Byte-for-bit `lazy val` reconstruction | a forwarding getter is functionally equivalent |
| Unnamed context receivers | removed upstream, replaced by named context parameters (not applicable on the pinned line) |
| Unsigned-arithmetic semantics (overflow/compare/div) | raw round-trip value only |
| A consumer-side `dotc` plugin reading `@Metadata` | architecturally impossible — classpath is already fixed |
| scala-cli-native in-process integration | no extension point; use `scala-cli export` instead |
| Scala 2 → TASTy generation | not started — Kotlin paths ship first |

## Not supported yet — could change

| Construct | Why not (yet) |
|---|---|
| F-bounds: all-interface round trip, method level | real JVM erasure divergence between Kotlin and Scala |
| Value class as a top-level/object property, nested-class member, or interface member | an interface's own abstract property getter is confirmed broken (real accessor is name-mangled, no forwarder reaches it); nested-class members, top-level/object properties, and interface default/abstract member functions are unmeasured — see `feature-parity.md`'s Deferred table |
| Default args on abstract/interface members | only concrete-member defaults ship |
| Default-argument omission limits | `copy()` supports only trailing + one non-final drop; non-suffix subsets of the trailing run (except a defaulted function-typed last parameter, kept after each positional prefix) and over-budget signatures fall back to trailing + single-drop; erasure-colliding subsets are skipped with a diagnostic |
| `PermittedSubclasses` attribute | captured but not consumed |
| Nested plain-class `val` accessor naming | emits a frozen but non-matching accessor name |
| Inner class of a generic outer, consumer path | falls back to Java interop |
| `class X : Interface<Concrete>` as a mixin parent | latent pickler gap |
| Function-literal-with-receiver DSL *ergonomics* | functional use ships; no matching Scala syntax |
| `kotlin-reflect` rich surface (`.call`, `.members`) | ⚠️ needs the consumer's own `kotlin-reflect` jar |
| Metals/BSP-visible symbols (sbt/Mill) | unverified risk, needs its own spike |
| A true scala-cli-native wrapper | the shadow-repo approach measured as a no-go |
| sbt 2.x | incompatible plugin cross-suffix |
| `kettle-sbt-plugin` on Maven Central | published to a local test repo only today |
| `.klib` as an input | needs a new front-end |
| KMP Android (`.aar`) target | different packaging/desugaring model |

## Known rough edges

- **Arrow's `Result`-returning `Raise`-DSL members now work, with one named residual.** `result`/`toResult`
  (both overloads) and `bind` (context-parameter and class-member forms) all execute on a real JVM through
  the direct box bridge. `flatMap` is runtime-backed and co-located into one package object
  (`EitherKt$package$`) now that Arrow's `Either.kt` and `Result.kt` toplevel `flatMap` extensions in
  Kotlin package `arrow.core` no longer collide — no fixture yet exercises a real Scala call through the
  merged facade for `ResultKt.flatMap` specifically. `MemoizedDeepRecursiveFunction`, `Comparison.sort`
  (including its bounded-vararg overload), `Either`/`Option`/`Ior`, everyday usage, and the `Raise`-DSL's
  own `Nothing`-typed package-facade members (`getValue`, the context-parameter `raise`) all work. A
  `Nothing`-typed CLASS or INTERFACE member (including Arrow's `Raise.raise` interface member itself) still
  has no forwarder.
- **A Scala-constructed `Option`/`Either` value passed INTO real Kotlin code that does `is None`/`is Left`
  (a hard JVM `instanceof`, not `equals`) does not match.** The real class is both `final` and
  privately-constructed, so there is no forwarder-based fix available on this direction; only the reverse
  direction (a real Kotlin function returning a singleton case, matched from Scala) is proven to work.
- **For-comprehension over a Kettle-emitted `Either`/`Option` via a bare unqualified extension-name import**
  (`import arrow.core.flatMap`) hits a cross-file same-name-extension ambiguity (real Arrow declares
  `flatMap`/`map` as top-level extensions across multiple files) on the `3.3.9` floor leg — not because the
  underlying `.map`/`.flatMap` members are unrepresentable (calling them as genuine instance members, e.g.
  `Either.mapLeft`, works fine), only the bare-extension-import form is affected.
- **`http4k-format-jackson`'s non-inline JSON path.** Fixed — a Kotlin companion referenced by its own name
  (`Body.Companion`, `WsMessage.Companion`) now resolves in both type and value position.
- **A stale local derived-jar cache can hide an already-landed fix.** Clear `~/.kettle/consumer-cache` if a
  fix doesn't seem to show up.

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
works under the hood, and [`feature-parity.md`](feature-parity.md) for the same list with a test-file
citation behind every row.
