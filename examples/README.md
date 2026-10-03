# Kettle examples

Real, independently-buildable example projects that consume a Kettle-built Kotlin library from Scala 3 —
not string-embedded test fixtures. Each one is genuinely built and run end-to-end (real `kotlinc`, the real
Kettle compiler plugin, a real `scalac`, real JVM execution) as part of maintaining it; none of it is
typecheck-only or illustrative pseudocode.

## feature-showcase

[`feature-showcase/`](feature-showcase/README.md) is Kettle's complete feature map, one Kotlin construct per
row of [`.planning/FEATURE-PARITY.md`](../.planning/FEATURE-PARITY.md) — its own README opens with a
top-level table of every tracked Kotlin feature, its Scala 3 mapping, and whether Kettle handles it (and
where it doesn't). Same two-module (`kotlin-lib` + `scala-consumer`) shape as `arrow-showcase` below.

## coroutines-showcase

[`coroutines-showcase/`](coroutines-showcase/README.md) is `consumer-showcase`'s shape (single sbt project,
one `addSbtPlugin` line) applied to a real, already-published library built almost entirely on `suspend
fun` — `kotlinx-coroutines-core`. Demonstrates `Job`/`Dispatchers`/`Deferred` (plain derived types) and
`Flow.onEach` bridged from plain Scala via `kettle-runtime`'s `suspend[T,R]`/`Future.fromSuspend`. Ktor was
tried first and does not work (Kotlin Multiplatform `expect`/`actual`, a separate boundary) — see the
example's own README.

## consumer-showcase

[`consumer-showcase/`](consumer-showcase/README.md) is the "consumer-side, one plugin line, real libraries"
pitch with no producer-side step at all: a single sbt project, one `addSbtPlugin` line, and a real,
already-published Kotlin library straight from Maven Central (Arrow) — no `kotlin-lib` module, no vendored
source, nothing built with `kotlinc`. The original plan was four real libraries (Arrow, kotlinx-datetime,
http4k, OkHttp) wired into one small real service (an in-memory event-scheduling REST API); trying that
surfaced **five separate, real Kettle engine gaps**, all disclosed in the example's own README rather than
hidden — arguably the more valuable half of this example. Arrow's `Either`/`Option`/`Ior` drive real
validation/reporting logic in a REST API built on plain JDK server/client APIs. Ktor was never wired in here:
`kotlinx-coroutines`/`suspend fun` themselves are fully supported since v1.7/v2.0 (see
[`coroutines-showcase/`](coroutines-showcase/README.md) below), but a real Ktor jar still fails to derive
cleanly — it is built on Kotlin Multiplatform `expect`/`actual`, which is a separate, still out-of-scope
boundary (a real top-level-name collision between its `expect`/`actual` facades; see
[`../.planning/research/post-v2.0-candidates.md`](../.planning/research/post-v2.0-candidates.md)).

## arrow-showcase

`arrow-showcase/` is a two-module example:

- **`kotlin-lib/`** — a standalone Gradle project (its own Gradle wrapper, its own `settings.gradle.kts`)
  that applies the real `dev.kettle` plugin and builds a jar containing both this module's own showcase
  types (a data class, an extension function, a sealed hierarchy, generics with declaration-site variance,
  an object singleton) AND a vendored, unmodified subset of real Arrow 2.2.3 source
  (`ATTRIBUTION.md`/`../../kettle-compiler-plugin/src/test/resources/arrow/ARROW-PIN.md` for provenance) —
  so the showcase's own code can use real `Either`/`Option`/`Ior` in its own function signatures, not just
  Arrow-in-isolation.
- **`scala-consumer/Main.scala`** — a plain Scala 3 source file (no `sbt`/build config of its own, only its
  own `//> using` directives) that depends on the jar `kotlin-lib` produces and calls into it with ordinary
  Scala 3 syntax: case-class pattern matching with binding, exhaustive `match` with no `case _ =>` fallback,
  dot-syntax extension calls, and a real generic-variance assignment.

### Run it

```bash
cd examples/arrow-showcase
./run.sh
```

`run.sh` does exactly three things, each a real build/compile/execute step:

1. `./gradlew ... publishAllPublicationsToKettleTestRepoRepository` at the repo root — publishes Kettle's
   own modules to a build-local Maven repo (`build/kettle-test-repo`), the same mechanism
   `kettle-gradle-plugin`'s own tests use.
2. `kotlin-lib/gradlew publishIvyPublicationToIvyLocalRepository` — builds the jar with the real Kettle
   plugin AND publishes it to `~/.ivy2/local` (the `ivy-publish` Gradle plugin, in the same directory layout
   `sbt publishLocal` uses). `kotlin-lib` carries its own copy of the Gradle wrapper, so this step needs
   nothing beyond a JDK (21 recommended).
3. `scala-cli run scala-consumer/Main.scala` — compiles and runs the consumer with a real `scalac`. No
   `--jar`/`--dep`/`--scala` flags: the Scala version, the `kotlin-stdlib` dependency, and the `kotlin-lib`
   dependency itself are all `//> using` directives at the top of `Main.scala`. Coursier — scala-cli's
   resolver — already searches `~/.ivy2/local` by default, so the `kotlin-lib` directive resolves with no
   extra repository configuration, the same zero-config story a real Scala consumer of an sbt-published
   local library gets. Needs [scala-cli](https://scala-cli.virtuslab.org/install) on `PATH`.

Expected output:

```
=== Kettle's own features ===
p1 = Point(3, 4), as case class toString: Point(x=3, y=4)
p1.copy(x = 10, y = p1.y) = Point(x=10, y=4)
p1.manhattanDistanceTo(p2) = 7
describePoint(p1) = Point(3, 4)
defaultOrigin = Point(x=0, y=0)
  circle(r=2.0) -> circle, area = 12.566370614359172
  rectangle(3.0x4.0) -> rectangle, area = 12.0
  triangle(base=5.0, height=6.0) -> triangle, area = 15.0
boxedShape.value = Circle(radius=1.0)
sink.count() = 1
Registry.describe(p1's shape) = registry: circle(r=1.0)
applyTwice(3, x => x + 1) = 5
mapAll([1,2,3], x => x * 2) = [2, 4, 6]

=== Kotlin enum -> Scala 3 enum ===
Direction.values.length = 4
Direction.valueOf("NORTH") = NORTH, ordinal = 0
  NORTH (N) -> opposite(d) = SOUTH
  SOUTH (S) -> opposite(d) = NORTH
  EAST (E) -> opposite(d) = WEST
  WEST (W) -> opposite(d) = EAST

=== scala.deriving.Mirror -- typeclass derivation over Kettle-emitted types ===
Point is a Mirror.Product, element labels = (x,y)
Shape is a Mirror.Sum, case labels = (Triangle,Rectangle,Circle)
p1's elements via Mirror.fromProduct: (3,4)

=== Real vendored Arrow, with native Scala 3 fidelity ===
  parsePositive(42) = Right(42)
  parsePositive(-7) = Left(negative: -7)
  Either.Right(99).swap() = Either.Left(99)
  lookupGreeting(kettle) = Some(Hello from Kettle!)
  lookupGreeting(nope) = None
  Left(no scores provided)
  Right(5)
  Both(both scores provided, summing, 7)

Done.
```

### What this proves, and what it found

Getting this example to genuinely run — not just typecheck — surfaced **five real runtime gaps** that no
existing test in this repository had caught, because each one needs a shape none of the existing acceptance
tests happened to exercise (a custom companion method on a data class; a top-level property actually read,
not just typechecked; a plain class's own property; a real Gradle build targeting JVM 17+; a value a Kotlin
function returns rather than one a Scala literal constructs). All five are tracked in
[`.planning/REQUIREMENTS.md`](../.planning/REQUIREMENTS.md) as **FIDELITY-09 through FIDELITY-13** — 09/10/11
and 12 were fixed the same day, real-pipeline-proven right here; 13 is fixed for the direction this example
exercises (a real Kotlin function returning a singleton case, matched from Scala), with one narrower direction
still open. In short, today:

- ✅ Case-class construction, pattern-matching-with-binding, `equals`/`toString`/`copy`, sealed-hierarchy
  exhaustiveness (including nested case classes), extension-method dot-syntax, top-level functions AND
  properties, a data class's own companion methods beyond `apply`/`unapply`, a plain (non-data) class's own
  constructor property accessor, declaration-site variance (as a real widening assignment), object
  singletons called from Scala, a real Gradle-built jar resolved by `scalac` with no Java-interop fallback,
  a real sealed hierarchy compiled at a real JVM 21 bytecode target (`kotlin-lib` targets 21, not a
  workaround-friendly 11 — see its `build.gradle.kts`), and a singleton case (`Option.None`) returned by a
  real Kotlin function (`lookupGreeting("nope")`, not a Scala-source literal) pattern-matching correctly —
  all genuinely work, proven by this example actually running (`p2 = Point.origin()`, `defaultOrigin`,
  `boxedShape.value`, and `lookupGreeting(nope) = None` in the output above are exactly the gaps that once
  crashed).
- ⚠️ One narrower direction of FIDELITY-13 remains open: a Scala-constructed `Option` value passed INTO real
  Kotlin code that does `is None` (a hard JVM `instanceof`, not `equals`) — worked around here by
  `noScores()`/`oneScore()`/`bothScores()` in `ArrowGlue.kt` taking no `Option`-shaped parameters at all
  instead of a single `combineScores(a, b)`. See FIDELITY-13's own entry in `REQUIREMENTS.md` for exactly why
  this direction is architecturally harder (the real class is both `final` and privately-constructed).

None of this is hidden: `kotlin-lib`'s own source comments point at the exact gap wherever the showcase once
worked around one (and now says so, past tense, where it's fixed), and `scala-consumer/Main.scala`/
`ArrowGlue.kt` do the same at the one call site still avoided.

**Beyond the five FIDELITY gaps** — three more things this example checked, at explicit user request:

- ✅ **`scala.deriving.Mirror`** already works for Kettle-emitted types TODAY, with ZERO dedicated Kettle
  support: `summon[Mirror.ProductOf[Point]]` and `summon[Mirror.SumOf[Shape]]` both resolve, with correct
  element/case labels, and `Tuple.fromProductTyped` genuinely reads a real instance's real field values at
  runtime — exactly the mechanism a derived `circe`/`upickle`-style typeclass instance would use internally.
  This works because Scala 3's own typer synthesizes `Mirror` instances purely from a type's symbol shape
  (the `isCase` flag, a companion `apply`/`unapply` matching product arity), which Kettle's case-class and
  sealed-hierarchy encoding (DATA-01/SEALED-01..03) already produces — no `derives` clause needed on the
  Kotlin-sourced type itself. Significant for the still-open Phase 10 (`MIRROR-01`): its core case may
  already be satisfied before that phase even starts.
- ✅ **Lambdas/function-typed parameters, and Kotlin `enum class`.** `kotlin-lib/Functions.kt`'s
  `applyTwice`/`mapAll` ONCE failed to even compile from Scala (confirmed independent of Arrow with this
  minimal fixture) — **FIDELITY-07, fixed the same session**: Kettle now maps a Kotlin function type
  (`kotlin.FunctionN`) to the REAL `kotlin.jvm.functions.FunctionN` class, and a plain Scala 3 lambda literal
  SAM-converts to it directly, no bridging code anywhere in Kettle. `mapAll`'s own `List<Int>` parameter
  needed a second, closely related fix the same session too: `kotlin.collections.List` (and `Set`/`Map`/etc.)
  are Kotlin-compiler-only views that erase to the REAL `java.util.*` classes, the exact same shape of bug.
  Both are now called for real (`applyTwice(3, x => x + 1) = 5`, `mapAll([1,2,3], x => x*2) = [2,4,6]` above).
  This session also freshly confirmed the SAME fix reaches real vendored Arrow: `arrow.core.Either`/`Option`'s
  own `.map`/`.flatMap`/`.mapLeft` (and even their `isLeft(predicate)`/`isRight(predicate)` overloads) are now
  representable and callable too — 239 of the 241 real-Arrow refusals this project had ever measured trace to
  this ONE fix (`ARROW-COVERAGE-BASELINE.md`: `unsupportedCount` 241 → 2). A Kotlin `enum class`
  (`Direction`), not previously exercised anywhere in this example, is added alongside it — `values`,
  `valueOf`, `.ordinal`, and exhaustive matching all work exactly like a native Scala 3 `enum`.
- ⚠️ **For-comprehension over a Kettle-emitted `Either`/`Option` is not exercised here** — not because the
  underlying `.map`/`.flatMap` members are unrepresentable anymore (they're not, see above), but because
  calling them via a BARE unqualified extension-name import (`import arrow.core.flatMap`) hits a separate,
  already-documented limitation (`EXT-02`'s SIP-54 cross-file same-name-extension ambiguity, real Arrow
  declares `flatMap`/`map` as top-level extensions across multiple files) on the `3.3.8` LTS floor this
  example targets — confirmed while writing this example's own compiler-plugin test, which uses `Either`'s
  `mapLeft` (a genuine INSTANCE member, not a bare extension) to sidestep it instead. `Either.swap()` (also a
  member, no function-typed parameter at all) stays in `Main.scala` as the simple non-lambda proof the
  boundary works for ordinary methods.

### Rebuilding after a Kettle change

If you're iterating on Kettle itself, re-run `run.sh` from a clean state to make sure the whole chain still
holds:

```bash
rm -rf kotlin-lib/build kotlin-lib/.gradle kotlin-lib/.kotlin
./run.sh
```
