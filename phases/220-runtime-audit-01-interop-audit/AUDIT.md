# Phase 220 Audit: what a Scala caller writes against derived Kotlin today

Requirements: RUNTIME-01, RUNTIME-02. Read-only audit plus throwaway probe code (removed afterwards). Nothing in
`kettle-runtime` changed.

## 1. Method and environment

Every row below was compiled by a real `scalac` inside a detached worktree of `origin/main` (`93cf09490`), using
throwaway test sources. Rows marked **ran** were also executed as JUnit tests. Rows marked **cited** were not re-run
here; they point at an existing repo test that states the result.

| Item | Value |
| --- | --- |
| Scala | 3.9.0 (`kettleScalaLtsVersion`); the 3.3.9 floor and `next` legs were NOT probed |
| kotlin-stdlib | 2.5.0-Beta2 (`kettleKotlinVersion`) |
| Derived real library | `kotlinx-coroutines-core-jvm` 1.11.0, derived by the repo's whole-jar `deriveCoroutinesJar` task |
| Flags | the module's own `-Werror` stays on (several rows fail only because of it; those say so) |

Two compile views exist, and the audit keeps them apart because they give different answers:

* **RAW view** (module `kettle-coroutines-runtime`, test compile). `kotlin.*` comes from the plain, undecorated
  `kotlin-stdlib` jar; `kotlinx.coroutines.*` comes from the derived jar. `testCompileClasspath` holds
  `kettle-runtime` (the plain Scala jar), coroutines and junit, no derived stdlib. This is what a real consumer
  sees: `StdlibPassThroughTest` proves the Gradle transform passes `kotlin-stdlib` through unchanged, and
  `examples/coroutines-showcase/build.sbt` keeps the derived stdlib off the compile classpath on purpose ("must NOT
  reach the Compile classpath, or scalac resolves `kotlin.Unit` et al. against its Scala-object-shaped view"). All
  tables use the RAW view unless a row says DERIVED.
* **DERIVED view** (module `kettle-runtime`, test compile). `kettle-runtime/build.gradle.kts` puts the derived
  stdlib jar in front of the compile classpath of both `main` and `test`. This is the view `kettle-runtime`'s own
  source is compiled in. No real consumer compiles in it.

Consequence for the task statement: plain scala-cli against the raw stdlib is NOT invalid for consumer-side
questions; it is exactly the RAW view, except that the derived library must be on the classpath too. It is invalid
only for questions about `kettle-runtime`'s own source.

Verdict legend: **W** works as a Scala caller would hope, **F** works with friction (the caller must write
something extra), **N** does not work (compiler error quoted). Verified: **C** compiled, **R** compiled and ran,
**Cit** cited.

## 2. Unit (RAW view unless noted)

| # | Scala snippet | V | Result and error | Ver |
| --- | --- | --- | --- | --- |
| U1 | `val x: kotlin.Unit = ()` | N | `Found: Unit  Required: kotlin.Unit` | C |
| U2 | `val x: kotlin.Unit = kotlin.Unit.INSTANCE` | F | compiles; the caller must spell the Java static | C |
| U3 | `val x: kotlin.Unit.type = ()` | N | `Java defined class Unit is not a value` | C |
| U4 | `val y: kotlin.Unit = scalaUnitValueToKotlin(())` (runtime conversion, `import halotukozak.kettle.runtime.*`) | N | `Found: kotlin.Unit.type  Required: kotlin.Unit` | C |
| U5 | `val y: Unit \| Int = kotlinUnitToScala[Int](kotlin.Unit.INSTANCE)` | N | `Found: kotlin.Unit.INSTANCE  Required: kotlin.Unit.type \| Int` | C |
| U6 | `val y: kotlin.Unit \| Int = scalaUnitToKotlin[Int](())` | N | `Found: kotlin.Unit.type \| Int  Required: kotlin.Unit \| Int` | C |
| U7 | `val f: Function1[String, kotlin.Unit] = (s: String) => ()` | N | `Found: Unit  Required: kotlin.Unit` | C |
| U8 | same with `=> kotlin.Unit.INSTANCE` | F | compiles | C |
| U9 | `val f: Function0[kotlin.Unit] = () => ()` | N | `Found: Unit  Required: kotlin.Unit` | C |
| U10 | `suspend { v => println(v) }` into `FlowKt.onEach` | N | `Found: Unit  Required: kotlin.Unit \| CoroutineSuspended` | C |
| U11 | consumer-side `given Conversion[Unit, kotlin.Unit] = _ => kotlin.Unit.INSTANCE`, then `val x: kotlin.Unit = ()` | W | two lines in the consumer file fix U1; ran: `x` is `kotlin.Unit.INSTANCE` | R |
| U12 | with the U11 given: `(s: String) => ()` as `Function1[String, kotlin.Unit]` | W | compiles | C |
| U13 | with the U11 given: `FlowKt.onEach(f, suspend { v => println(v) })` (inferred, no `kotlin.Unit`) | W | compiles; coexists with `import halotukozak.kettle.runtime.*` (no ambiguity) | C |
| U14 | with the U11 given: `suspend[Int, kotlin.Unit] { v => println(v) }` | W | compiles | C |
| U15 | `case kotlin.Unit() => ...` (the `extractors.scala` extractor) | N | `kotlin.Unit cannot be used as an extractor in a pattern because it lacks an unapply...` | C |
| U16 | DERIVED: `val x: kotlin.Unit = ()` | N | `type Unit is not a member of kotlin` | C |
| U17 | DERIVED: `val x = kotlin.Unit.INSTANCE` | N | `value INSTANCE is not a member of object kotlin.Unit` | C |
| U18 | DERIVED: `val x: kotlin.Unit.type = ()` | W | works through `scalaUnitValueToKotlin` | C |

### Why `kettle-runtime` cannot name the `kotlin.Unit` class type

Facts verified: in the derived stdlib jar `kotlin/Unit.tasty` (246 bytes) presents `kotlin.Unit` as a Scala
`object`; the derived `Unit.class` still has `INSTANCE`, but TASTy wins, so in the DERIVED view there is no type
`kotlin.Unit`, only `kotlin.Unit.type` (U16, U17). `kettle-runtime`'s `main` is compiled in that view, so its
implicit conversions can only be declared with the result type `kotlin.Unit.type` (`conversions.scala`). Adding an
`implicit Unit => kotlin.Unit` returning `INSTANCE` inside `kettle-runtime` fails for exactly the reason U16 and U17
show; the earlier attempt's error text (`type Unit is not a member of kotlin`) is U16 verbatim.

A consumer compiles in the RAW view, where `kotlin.Unit` is a Java class. The runtime conversions come back as
`kotlin.Unit.type`, which is not the class type (U4, U6), and `INSTANCE` is the only spelling (U2). The same
mismatch kills the `kotlin.Unit()` extractor (U15), whose receiver type is the object. (Inference: the TASTy
reference `kotlin.Unit.type` resolves at the consumer to the Java statics module; only the error text is verified.)
The one-line workaround U11 works because it is compiled in the RAW view. Design options for Phase 221 (none
verified): ship the conversion as a source snippet or inline/macro compiled at the consumer; compile that single
file of `kettle-runtime` against the raw stdlib; or leave it to docs. Putting the derived stdlib on the consumer
compile classpath is NOT a free alternative: `examples/coroutines-showcase/build.sbt` records it breaks libraries
derived against the plain view.

## 3. Int / Integer boxing and generics (RAW view)

| # | Scala snippet | V | Result and error | Ver |
| --- | --- | --- | --- | --- |
| B1 | `val f = FlowKt.flowOf(1, 2)`; then `val g: Flow[Int] = f` | W | inferred `Flow[Int]`, no boxing in source | C |
| B2 | same `f`, then `val g: Flow[Integer] = f` | N | `Found: Flow[Int]  Required: Flow[Integer]` | C |
| B3 | `val f: Flow[Integer] = FlowKt.flowOf(1, 2)` | W | Int literals box implicitly | C |
| B4 | `val f: Flow[Integer] = ...; val g: Flow[Int] = f` | N | `Found: Flow[Integer]  Required: Flow[Int]` | C |
| B5 | `val f: Flow[Int] = FlowKt.flowOf(1, 2)`; `FlowKt.onEach(f, suspend[Int, kotlin.Unit] { v => kotlin.Unit.INSTANCE })` | W | `Int` all the way | C |
| B6 | `val f: Flow[Integer] = ...`; `suspend[Int, kotlin.Unit] { ... }` | N | `Function2[? >: Int, ...]` found, `Function2[? >: Integer, ...]` required | C |
| B7 | same Flow[Integer], `suspend[Integer, kotlin.Unit] { v => ...; kotlin.Unit.INSTANCE }` | W | `v` is `Integer`, `v.intValue()` needed | C |
| B8 | `suspend { v => println(v + 1); kotlin.Unit.INSTANCE }` on `Flow[Int]`, type arguments inferred | W | `v` is `Int` | R |
| B9 | `FlowKt.flowOf(xs*)` with `xs: Seq[Int]` | W | vararg spread | C |
| B10 | `FlowKt.asFlow(Array(1, 2))` | N | `Found: Flow[Integer]  Required: Flow[Int]` when assigned to `Flow[Int]`; `Array[Integer](1, 2)` works | C |
| B11 | `val a: Integer = 1; a + 1` | W | | C |
| B12 | collector `emit(v: Int)` receives a real `java.lang.Integer` | W | `(v: Any).getClass == classOf[Integer]` | R |

Reading: the user's wish ("inferred types, `Int` not `Integer`") is met when the caller types the Flow as `Flow[Int]`
(B1, B5, B8). The friction `suspend[Int, kotlin.Unit]` fails with is purely an `Integer`/`Int` mismatch (B6), not a
property of `suspend`. Nothing converts between `Flow[Int]` and `Flow[Integer]` (B2, B4).

## 4. suspend and Flow (RAW view, derived kotlinx-coroutines 1.11.0)

| # | Scala snippet | V | Result and error | Ver |
| --- | --- | --- | --- | --- |
| S1 | `FlowKt.map(f, suspend { v => v * 10 })` (`Flow[Int]`) | W | | R |
| S2 | `FlowKt.filter(m, suspend[Int, java.lang.Boolean] { v => v > 10 })` | W | the inferred `suspend { v => v > 1 }` also compiles | R |
| S3 | `FlowKt.onEach(f, suspend { v => seen += v; () })` with the U11 given | W | | R |
| S4 | `FlowKt.fold(f, 0, suspend2[Int, Int, Int] { (a, v) => a + v })` | N | `not enough arguments for method fold` | C |
| S5 | `Future.fromSuspend[Int](FlowKt.fold(f, 0, suspend2[Int, Int, Int] {...}, summon[Continuation[Int]]).asInstanceOf[Int \| CoroutineSuspended])` | F | explicit `summon[Continuation[..]]` plus an `asInstanceOf` | R (result 90) |
| S6 | `FlowKt.toList(f)` | N | resolves to the 3-parameter overload: `not enough arguments for method toList` | C |
| S7 | `Future.fromSuspend[java.util.List[? <: Int]](FlowKt.toList(f, new java.util.ArrayList[Int](), summon[Continuation[java.util.List[? <: Int]]]).asInstanceOf[...])` | F | needs a destination list, an explicit continuation with the `? <: Int` wildcard, and a cast; `Continuation[java.util.List[Int]]` is rejected | R |
| S8 | `Future.fromSuspend[Unit](f.collect(v => ()))` | N | `Found: Int => Unit  Required: FlowCollector[Int]`; also `Missing parameter type` | C |
| S9 | `f.collect(new FlowCollector[Int]: def emit(v: Int)(using Continuation[Unit]): Unit \| CoroutineSuspended = ())` | F | works; a hand-written subclass per call | R |
| S10 | `FlowKt.first(f, summon[Continuation[Int]])` inside `Future.fromSuspend[Int](...asInstanceOf[Int \| CoroutineSuspended])` | F | same cast pattern as S5 | C |
| S11 | `Future.fromSuspend[Int \| Null](FlowKt.singleOrNull(f, ...).asInstanceOf[...])` on an empty flow | F | returns `null`; ran | R |

Existing tests already cover `Future.fromSuspend`, `toSuspend`, `suspend`, `suspend2`, `suspend3` against stubs
(`kettle-runtime/src/test/scala`) and `suspend` against `FlowKt.onEach` (`SuspendFlowBridgeTest.scala`); this audit
adds the Unit and boxing interactions above. `Future.toSuspend` was not re-probed.

## 5. Collections (RAW view)

Kotlin `List`/`Set`/`Map`/`Iterable`/`MutableList` appear to Scala as `java.util.*` and `java.lang.Iterable`; Kotlin
`Sequence` and `Array` stay Kotlin/JVM types.

| # | Scala snippet | V | Result and error | Ver |
| --- | --- | --- | --- | --- |
| C1 | `import scala.jdk.CollectionConverters.*; FlowKt.asFlow(List(1, 2).asJava)` | W | | C |
| C2 | `FlowKt.asFlow(List(1, 2))` | N | `None of the overloaded alternatives of method asFlow ... match` | C |
| C3 | `val l: java.util.List[Int] = ...; l.asScala.foreach(println)` | W | | C |
| C4 | `l.map(_ + 1)` on a `java.util.List[Int]` | N | `value map is not a member of java.util.List[Int]` | C |
| C5 | `l.forEach(i => println(i))` | W | Java SAM | C |
| C6 | `Map` / `Set` / `Iterable`: `.asScala.toMap` / `.toSet` / `.asScala` | W | `java.util.Map[String, Int]`, `Set[Int]`, `java.lang.Iterable[Int]` | C |
| C7 | `Map("a" -> 1).asJava` into a Kotlin `Map` parameter | W | | C |
| C8 | `val e: java.util.Map.Entry[String, Int] = ...; val t: (String, Int) = e` | N | `Found: Map.Entry[String, Int]  Required: (String, Int)`; `(e.getKey, e.getValue)` works | C |
| C9 | `val s: kotlin.sequences.Sequence[Int] = () => Iterator(1, 2).asJava` | F | SAM lambda; needs `import CollectionConverters.*` | C |
| C10 | `s.iterator().asScala.toList` on a Kotlin `Sequence` | W | | C |
| C11 | `FlowKt.asFlow(s)` with a Kotlin `Sequence[Int]` | W | | C |
| C12 | `FlowKt.asFlow(Array(1, 2))` / `Array[Integer](1, 2)` | N / W | see B10 | C |
| C13 | `kotlin.collections.CollectionsKt.listOf(1, 2, 3)` | N | `value listOf is not a member of object kotlin.collections.CollectionsKt` | C |
| C14 | `CollectionsKt.toList`, `.map`, `.first`, `.fold` | N | `value <name> is not a member of object kotlin.collections.CollectionsKt` (4 rows, each compiled) | C |
| C15 | `MapsKt.mapOf`, `SetsKt.setOf`, `SequencesKt.sequenceOf`, `ArraysKt.toList` | N | `value <name> is not a member of object ...` (4 rows, each compiled) | C |
| C16 | `kotlin.collections.CollectionsKt__CollectionsKt.listOf(1, 2, 3)` | N | `private[collections] object CollectionsKt__CollectionsKt can only be accessed from package kotlin.collections` | C |

Cause of C13 to C16, verified on `kotlin-stdlib-2.4.21.jar` with `javap`: the facade `CollectionsKt` declares only a
private constructor and inherits every method from package-private `@JvmMultifileClass` part classes, and dotc does
not expose those inherited statics. The repo already tracks this upstream as scala/scala3#27176
(`docs/guide/feature-parity.md`, fixed upstream in PR #27178 per the doc; not re-verified here). Consequence: in the RAW
view none of the stdlib collection operations (`map`, `flatMap`, `filter`, `fold`, `toList`, `forEach` as stdlib
extensions, `listOf`/`setOf`/`mapOf`/`sequenceOf`, `until`, `lazy`, `runCatching`) is reachable through its facade. A
Scala caller converts the Kotlin collection with `asScala` and uses Scala's own operators (C3, C6, C10), and builds
Kotlin collections with `asJava` or `java.util.List.of`/`Arrays.asList`.

DERIVED view (`kettle-runtime` test compile, derived stdlib first), for comparison only:

| # | Scala snippet | V | Result and error | Ver |
| --- | --- | --- | --- | --- |
| D1 | `import kotlin.collections.*; listOf(1, 2, 3)` and `kotlin.collections.listOf(1, 2, 3)` | W | top-level `def` in package `kotlin.collections` | C |
| D2 | `listOf(1, 2, 3).map(i => i + 1)`, `.filter(i => i > 1)`, `.forEach(i => println(i))`, `.first()` | W | 4 rows, each compiled | C |
| D3 | `.fold(0, (a, b) => a + b)` after `map` | W | | C |
| D4 | `listOf(1, 2, 3).toList` | N | `missing argument list for method toList ... def toList[T](self: Iterable[T])(): java.util.List[T]` | C |
| D5 | `listOf(1, 2, 3).toList()` | W | the derived extension has an empty second parameter list | C |
| D6 | `kotlin.sequences.sequenceOf(1, 2)`, `1.until(5)`, `1.to("a")`, `` kotlin.`lazy`(() => 1) ``, `kotlin.Result.success(1)` | W | 5 rows, each compiled | C |
| D7 | `listOf(...).map(...).asScala.toList` | W | | C |
| D8 | `val l: kotlin.collections.List[Int] = ...` | N | `type List is not a member of kotlin.collections` (Kotlin `List` is `java.util.List`) | C |

So the derived stdlib would give Scala callers the whole Kotlin collection API as top-level extensions; the RAW view
that consumers actually compile in gives none of it. Whether to offer the derived stdlib to consumers at compile time
is a Phase 221 design question with a known cost (see the section 2 note on `build.sbt`).

## 6. Nullable values, Pair/Triple, Result, ranges (RAW view)

| # | Scala snippet | V | Result and error | Ver |
| --- | --- | --- | --- | --- |
| N1 | `kotlinx.coroutines.JobKt.Job(null)` (nullable parameter) | W | plain `null` | C |
| N2 | `JobKt.Job(Option[Job].orNull)` | W | | C |
| N3 | `Option(x)` around a nullable return | W | plain Scala; derived signatures show `T \| Null` (see N4) | C |
| N4 | `EmptyCoroutineContext.INSTANCE.get(kotlinx.coroutines.Job.Key)` | N | `Found: Job.Key  Required: CoroutineContext.Key[Job \| Null]` (derived library signature, a variance/nullability gap between `Job.Key` and the `Key[E?]` parameter) | C |
| N5 | `kotlin.Pair(1, "a")`, `new kotlin.Pair[Int, String](1, "a")`, `new kotlin.Triple(1, "a", true)`, `.getFirst`, `.component1()` | W | 5 rows, each compiled | C |
| N6 | `kotlin.TuplesKt.to(1, "a")` | W | single-file facade, reachable | R |
| N7 | `val p: kotlin.Pair[Int, String] = (1, "a")` | N | `Found: (Int, String)  Required: kotlin.Pair[Int, String]` | C |
| N8 | `val kotlin.Pair(a, b) = p` and `case kotlin.Pair(a, b) =>` | N | `kotlin.Pair cannot be used as an extractor ... lacks an unapply` | C |
| N9 | `kotlin.ResultKt.createFailure(new RuntimeException)` | W | returns `Object` (a value-class carrier) | C |
| N10 | match on `kotlin.\`Result$Failure\`` and read `.exception`; `ResultKt.throwOnFailure(r)`; `new kotlin.\`Result$Failure\`(e)`; `kotlin.Result.Companion` | W | 4 rows, each compiled; `Result$Failure` is how `FutureContinuation` detects failure | C |
| N11 | `kotlin.ResultKt.runCatching(() => 1)` | N | `value runCatching is not a member of object kotlin.ResultKt` (multifile facade, section 5) | C |
| N12 | `new kotlin.ranges.IntRange(1, 5)`, `.getFirst`, `r.iterator()` plus a `while` loop | W | 3 rows, each compiled; iterates real `Integer`s | R |
| N13 | `r.iterator().asScala.map(_.toInt).toList` | F | needs `CollectionConverters` and a manual `Integer` to `Int` | R (List(1,2,3)) |
| N14 | `kotlin.ranges.RangesKt.until(1, 5)` | N | `value until is not a member of object kotlin.ranges.RangesKt` | C |
| N15 | `kotlin.LazyKt.\`lazy\`(() => 1)` | N | `value lazy is not a member of object kotlin.LazyKt` | C |

## 7. Lambdas and function types (RAW view)

| # | Scala snippet | V | Result and error | Ver |
| --- | --- | --- | --- | --- |
| L1 | `val f: kotlin.jvm.functions.Function1[Int, Int] = i => i + 1` (also `Function0`, `Function2`) | W | Scala lambdas SAM-convert; `f.invoke(1)` | C |
| L2 | `val f: Function1[? >: Int, ? <: Int] = i => i + 1` | W | wildcard bounds as derived signatures carry them | C |
| L3 | `FlowKt.distinctUntilChangedBy(f, i => i % 2)` | W | lambda passed to a derived API, typed and untyped | C |
| L4 | `val s: Int => Int = _ + 1; val f: Function1[Int, Int] = s` | N | `Found: (s : Int => Int)  Required: Function1[Int, Int]` | C |
| L5 | `val f: Function1[Int, Int] = ...; val s: Int => Int = f` | N | `Found: Function1[Int, Int]  Required: Int => Int` | C |
| L6 | `def inc(i: Int) = i + 1; val f: Function1[Int, Int] = inc` | F | warns `method inc is eta-expanded even though Function1 does not have the @FunctionalInterface annotation`; an error under `-Werror`, so write `i => inc(i)` | C |
| L7 | `f.andThen(identity)` on a Kotlin `Function1` | N | `value andThen is not a member of Function1[Int, Int]` | C |

## 8. The April 2026 `KotlinScalaConversion` typeclass

What it was (`git show 8342692b2^:runtime/src/main/scala/kotlin/interop/KotlinScalaConversion.scala`, introduced in
Phase 22 on 2026-04-27, commits `d2975f349`..`ed7774794`): a trait `KotlinScalaConversion[Scala, Kotlin]` with
`toScala`/`toKotlin` extensions, plus two companion givens that derive `Conversion[K, S]` and `Conversion[S, K]`.
Instances in `conversions.scala`: `Pair`/`Tuple2`, `Triple`/`Tuple3`, `Function0/1/2`, `Sequence`/`Iterator`,
`IntRange`/`Range`, `LongRange`/`NumericRange[Long]`; standalone givens for `kotlin.Unit` (`Unit => kotlin.Unit.INSTANCE`)
and `Map.Entry => (K, V)`; `Sequence.toScalaList`, `Lazy.value`. It deliberately dropped the Java/Scala collection
conversions in Phase 21 (CONV-01/02/06) and pointed callers to `scala.jdk.CollectionConverters`.

Why it went: the file's own history gives no reason. It was deleted by commit `8342692b2` ("reset all", 2026-08-01),
a 135-file, 23k-line deletion of the whole predecessor project (the `kotlininterop` source generator with
`CodeGenerator`/`WrapperGenerator`, `sbt-plugin`, `runtime`, examples). `kettle-runtime` was created later (2026-09-24,
`9f4cde969`) from scratch as the suspend bridge. The conversions served the generator's wrapper output; the TASTy
derivation design needs none for its own emission. This is inference from the diff, not a recorded decision.

What still applies, verified by pasting the old trait and givens into a consumer-side file and compiling in the RAW
view under `-Werror` (all compiled):

| # | Scala snippet (with the old givens imported) | V | Result | Ver |
| --- | --- | --- | --- | --- |
| T1 | `val p: kotlin.Pair[Int, String] = (1, "a")` | W | fixes N7 | C |
| T2 | `val t: (Int, String) = kotlin.Pair(1, "a")` | W | | C |
| T3 | `val f: Function1[Int, Int] = s` with `s: Int => Int` | W | fixes L4 | C |
| T4 | `val s: Int => Int = f` | W | fixes L5 | C |
| T5 | `val x: kotlin.Unit = ()` | W | fixes U1 | C |
| T6 | `val r: Range = new kotlin.ranges.IntRange(1, 3)`; `(1 to 3).toKotlin` | W | 2 rows | C |
| T7 | `val it: Iterator[Int] = kotlinSequence` | W | | C |
| T8 | `FlowKt.map(f, suspend { v => (v, v.toString): kotlin.Pair[Int, String] })` and `suspend[Int, kotlin.Pair[Int, String]] { v => (v, v.toString) }` | W | conversion fires inside `suspend` | C |

So the whole design still compiles on Scala 3.9.0 and closes U1, N7, L4, L5. It stays out of N8 (no `unapply` on a
Java class) and the whole section 5 facade problem. Two points the old code did not face: (1) the Unit given must be
compiled in the RAW view, which is why it cannot simply move into the current `kettle-runtime` (section 2); (2) the
old design converted by wrapping, which loses reference identity and costs an allocation per call; unmeasured.

### `research/kettle-runtime-expansion-candidates.md` (2026-10-27)

Read in full (`.planning/research/`). Its central claim holds: `kettle-runtime` is a CPS bridge, not coroutines logic,
and `kettle-coroutines-runtime` is a proof module with no `src/main`. Stale details: it names package
`dev.kettle.runtime` (now `halotukozak.kettle.runtime`) and "91 lines across 5 files" (now 129 lines in 5 files;
`suspend2`, `suspend3`, `Future.toSuspend`, `Suspend[T]` and the `kotlin.Unit` extractor were added since).
It says nothing about the Unit, boxing, collection or Pair friction measured here.

| Candidate in the document | Still applies? |
| --- | --- |
| 1 `CoroutineScope.coroutineContext` `IncompatibleClassChangeError` | Not re-checked here (derivation bug, outside the interop audit); needs its own check |
| 2 more proof coverage of `Channel`, `Mutex`, `StateFlow` ... | Not re-checked; unrelated to `kettle-runtime` surface |
| 3 cancellation bridge for `Future.fromSuspend` | Not probed; `FutureContinuation` still has no `Job` link (source read), so presumably open |
| 4 `Flow` consumption helper replacing `new FlowCollector[T] { ... }` | Applies, verified: S8 fails, S9 needs the subclass; `FlowKt.toList`/`fold` work directly but need S5/S7 (explicit continuation, cast) |
| 5 `SelectBuilder.invoke` skip, 6 `publishableModules` | Not re-checked; not interop questions |

## 9. Consumer evidence (RUNTIME-02)

All call sites are Scala snippets embedded in `kettle-testkit/src/test/kotlin/halotukozak/kettle/testkit/consumer/`
(path below is relative to that folder) or in the `examples/` sbt showcases, which compile against the real derived jar.
Rows were read, not re-run (**Cit**), except where tied to a probe above.

| Gap | Library | Call site | Evidence |
| --- | --- | --- | --- |
| `kotlin.Unit.INSTANCE` required as a lambda result | mockk | `Community2AllEightCollisionTest.kt:172`, `:182` | `(_: MockKVerificationScope) => { mock.get(); kotlin.Unit.INSTANCE }`, same shape as U8 |
| the same, in `suspend` | kotlinx-coroutines | `examples/coroutines-showcase/src/main/scala/Main.scala`, `SuspendFlowBridgeTest.scala` | `suspend[Integer, kotlin.Unit] { v => ...; kotlin.Unit.INSTANCE }`, U2/U10/B6 |
| `Integer` instead of `Int` | arrow-fx-coroutines | `ArrowFxCoroutinesRealLibraryConsumerProofTest.kt:183-187` | `suspend[CoroutineScope, Integer](_ => Integer.valueOf(1))`, `suspend3[..., Integer, ...]`; B-rows show `Int` works when the types are declared as `Int` |
| `Integer` in a collection proof | kotest | `KotestAssertionsCoreRealLibraryConsumerProofTest.kt:195` | `val xs: java.util.List[Integer] = java.util.Arrays.asList(1, 2, 3); xs.shouldHaveSize(3)` |
| lambda result is `()` where the derived signature says `scala.Unit` | ktor-server | `KtorServerCoreRealLibraryConsumerProofTest.kt:145-160`, `Community2AllEightCollisionTest.kt:160` | `root.route("/admin", (r: Route) => ())` works (the derived extension returns `scala.Unit`), unlike the mockk `kotlin.Unit` case; the mapping differs per library signature |
| empty/literal Kotlin collections need `java.util` factories | clikt, http4k, kotlinx-serialization | `CliktRealLibraryConsumerProofTest.kt:125`, `Http4kConsumerProofTest.kt:315,318,593`, `AllLibrariesCollisionTest.kt:244` | `java.util.Map.of()`, `java.util.Collections.emptyMap()`, `routes(java.util.List.of(h))` ("avoiding the vararg overload"), `encodeToString(listOfInts, java.util.List.of(1, 2, 3))` |
| Java statics for Kotlin objects | kotlinx-serialization | `AllLibrariesCollisionTest.kt:241` | `kotlin.jvm.internal.IntCompanionObject.INSTANCE` |
| raw `kotlin.jvm.functions.Function1` lambdas need an un-annotated literal | arrow-core | `ArrowConsumerProofTest.kt:478-482` | "`raise => ...` SAM-converts but an explicitly-typed one is rejected" (comment, not re-run) |
| receiver lambdas flatten to `Function1`; bare DSL not possible | kotlinx-html | `KotlinxHtmlRealLibraryConsumerProofTest.kt:60-75` | `html { h => h.body { b => ... } }`; `h.body(null) { ... }` still fails (two argument lists); see memory note "context-function DSL candidate" (unmeasured) |
| Koin, Ktor client | koin, ktor-client | `KoinCoreRealLibraryConsumerProofTest.kt`, `KtorClientCoreRealLibraryConsumerProofTest.kt` | searched: no Unit/boxing/collection friction beyond what derivation gaps already record |

Searches covered `asScala|asJava|CollectionConverters|Integer|INSTANCE|java.util.(List|Map|Set|Arrays)|kotlin.Unit|Function[0-9]`
over `kettle-testkit/.../consumer/*.kt`, `examples/*`. The `pluginDeriveFixtures` folders (685, under
`kettle-compiler-plugin/src/test/resources/`) are derivation fixtures, mostly one-call proofs; none carried an extra
friction beyond the rows above (not exhaustively read).

## 10. Gap list (input for Phase 221, unranked here)

1. **Unit in lambdas and `suspend`** (U1, U4-U10): no way to write `()`; the runtime conversions return a type
   consumers cannot use. Evidence: mockk (`Community2AllEightCollisionTest.kt:172`), coroutines showcase. A
   consumer-side given fixes it (U11-U14); `kettle-runtime` cannot ship that given as compiled today (section 2).
2. **Function/Pair/Tuple conversions** (L4, L5, N7, N8, L6, C8): absent since the reset; the old design compiles today (T1-T8).
3. **Calling stdlib collection operations** (C13-C16, N11, N14, N15): blocked by the multifile facade limit
   (scala3#27176), not by Kettle. `kettle-runtime` cannot fix it; the derived stdlib on the compile classpath would
   (D1-D8), at a known compatibility cost. **Superseded for Scala 3.10.1 by section 12: the facades are reachable there.**
4. **Collection hand-offs** (C2, C4, B10): `asJava`/`asScala` everywhere; the old design dropped these on purpose.
   Evidence: clikt, http4k, kotlinx-serialization, kotest.
5. **Suspend ergonomics** (S4-S10): explicit `summon[Continuation]` plus a cast for `FlowKt` terminal operators with
   default parameters; no lambda form of `collect`. Evidence: only the probes here (no consumer test calls them yet).
6. **`Integer` versus `Int`** (B2, B4, B6): no conversion between `Flow[Int]` and `Flow[Integer]`. Mostly solved by
   declaring `Int`; existing fixtures still show `Integer` (arrow-fx, kotest, `SuspendFlowBridgeTest`).
7. **Nullable return keys** (N4): `Job.Key` against `Key[Job | Null]` is a derivation question, not a runtime helper.

## 11. Open questions

* Are `scala.Unit`-in-lambda signatures (ktor) versus `kotlin.Unit` (mockk) a deliberate mapping rule? It decides
  whether gap 1 affects every library or only some.
* Does the Scala 3.3.9 floor behave the same on U11-U14, S5, S7 and T1-T8? Only 3.9.0 was probed.
* Is shipping the derived stdlib on the consumer compile classpath an option worth a measurement round (D1-D8
  versus the `build.sbt` warning)?
* Phase 21 of the old design dropped Java/Scala collection conversions in favour of `CollectionConverters`; does the user still want that stance (gap 4)?

## 12. Re-run on Scala next (3.10.1), 2026-11-16

Decision by the user: scala/scala3#27176 (inherited statics through `@JvmMultifileClass` facades) is fixed upstream, so
probe it on `next`. PR #27178 ("Fixes for Java inherited statics") merged 2026-09-30 into milestone 3.10.1, and issue
#27176 is closed. 3.10.1 is the newest release on Maven Central today. Method: the same RAW view as sections 5 and 6
(module `kettle-coroutines-runtime`, test compile, `-PscalaTestVersion=3.10.1`), one snippet per compile on a detached
worktree of `origin/main` (`93cf09490`). Control: the same `CollectionsKt.listOf(1, 2, 3)` on the default 3.9.0 fails
with `value listOf is not a member of object kotlin.collections.CollectionsKt` (C13).

| # | Scala snippet (RAW view, 3.10.1) | V | Result | Ver |
| --- | --- | --- | --- | --- |
| X1 | `CollectionsKt.listOf(1, 2, 3)` | W | was N (C13) | C |
| X2 | `CollectionsKt.toList(java.util.List.of(1, 2))`, `.first(l)` | W | was N (C14) | C |
| X3 | `CollectionsKt.map(l, (i: Int) => i + 1)`, `.filter`, `.fold(l, 0, (a: Int, i: Int) => a + i)`, `.flatMap` | W | the stdlib operations with lambdas compile | C |
| X4 | `SetsKt.setOf(1, 2)`, `SequencesKt.sequenceOf(1, 2)` | W | was N (C15) | C |
| X5 | `RangesKt.until(1, 5)`, `` LazyKt.`lazy`(() => 1) `` | W | was N (N14, N15) | C |
| X6 | `MapsKt.mapOf(TuplesKt.to(1, "a"))` | N | `Ambiguous overload ... mapOf(x$0: Pair*)` and `mapOf(x$0: Pair)` both match: two real Kotlin overloads, a different problem from the facade one | C |
| X7 | `ResultKt.runCatching(() => 1)` | N | `value runCatching is not a member of object kotlin.ResultKt`. Hypothesis, not verified: `runCatching` is `@InlineOnly`, so no public method exists in the class file | C |

Consequences:

* Gap 3 (stdlib collection operations unreachable) is closed on 3.10.1 for facade-based calls. It stays open on the LTS
  3.9.0 (control above) until the fix reaches the LTS line; the user expects that soon. `kettle-runtime` still has
  nothing to do for it, but consumers can now call the stdlib directly on `next` instead of going through
  `asScala`/`asJava`. Gap 4 (hand-offs) shrinks accordingly; what remains is the `Int`/`Integer` and `java.util`
  typing, not reachability.
* `docs/guide/feature-parity.md` (row on method-level f-bounded type parameters) still says the fix is "not yet in any
  released Scala 3 version"; that is stale since 3.10.1.
* The six `KNOWN-GAP-UPSTREAM` pins in `181-01` CLASSIFICATION.md all cite #27176. They were not re-run here; on
  3.10.1 they may flip, while on 3.9.0 they cannot, so they need per-leg handling in 181-02.
* Not re-run on 3.10.1: the Unit, Pair/Function, suspend and boxing rows (sections 2, 3, 4, 6, 7); the fix concerns
  statics, so no change is expected there, but that is an expectation.
