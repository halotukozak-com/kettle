//> using scala 3.3.8
//> using dep "org.jetbrains.kotlin:kotlin-stdlib:2.4.0"
//> using dep "com.example.showcase:arrow-showcase-kotlin-lib:0.1.0"

// A real, standalone Scala 3 source file that consumes the `arrow-showcase-kotlin-lib` jar Kettle built.
// Compile and run instructions: see README.md (or run.sh) next to this file. The Scala version and both
// dependencies above are `//> using` directives, not `scala-cli run` flags -- `run.sh` is now a plain
// `scala-cli run Main.scala`. The kotlin-lib coordinate resolves with no extra `--jar`/`--repository` flag
// because `kotlin-lib/build.gradle.kts` publishes it to `~/.ivy2/local` (the `ivy-publish` plugin, sbt's own
// `publishLocal` layout), which Coursier — scala-cli's resolver — already searches by default, exactly the
// zero-config story a real Scala library published with `sbt publishLocal` gets. Both dependency versions
// mirror this repo's actual pins (`../../../gradle/libs.versions.toml`: `kotlin = "2.4.0"`) and kotlin-lib's
// own published version (`kotlin-lib/build.gradle.kts`: `version = "0.1.0"`) — kept in sync by hand, the
// same way `kotlin-lib/build.gradle.kts`'s own header comment already documents its pinned Kotlin version.
//
// Nothing here is Kettle-aware syntax — every construct below (dot-syntax extension calls, `case class`
// pattern matching with binding, exhaustive `match` with no `case _ =>` fallback, calling a companion
// object / a Scala `object`) is exactly what you would write against a hierarchy that had been designed
// and compiled as native Scala 3 from the start. That's the point of the showcase: Kettle made Kotlin's
// `com.example.showcase` package and real, unmodified Arrow types indistinguishable from native Scala 3
// TASTY.
//
// Two construction-syntax notes, both matching this repo's own Kettle acceptance tests
// (kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/Arrow{Either,Option,Ior}AcceptanceTest.kt):
//  - `Box`/`Sink` are plain Kotlin classes (not `data class`), so Kettle does NOT synthesize a
//    case-class-style companion `apply` for them — construct with `new`, same as any ordinary Scala class
//    with a companion object that doesn't define its own `apply`.
//  - Either/Ior's `Left`/`Right`/`Both` are constructed and matched AS COMPANION MEMBERS (`Either.Left(..)`,
//    `Ior.Both(..)`), while Option's `Some`/`None` are top-level siblings of `Option` in `arrow.core` and
//    are imported/matched unqualified (`Some(..)`, `None`) — this mirrors the real, proven Arrow
//    acceptance-test fixtures exactly, not a guess.

import com.example.showcase.*
import arrow.core.Either
import arrow.core.Ior
import arrow.core.{Option, Some, None}
import scala.deriving.Mirror
import scala.compiletime.constValueTuple

@main def run(): Unit =
  println("=== Kettle's own features ===")

  // data class -> Scala 3 case class: construction, equals/toString, positional unapply-with-binding.
  val p1 = Point(3, 4)
  // Point.origin() -- a data-class companion's own custom method -- and defaultOrigin -- a top-level
  // Kotlin `val` property -- both ONCE crashed at runtime with NoSuchMethodError despite typechecking
  // fine; building this very example is what found those gaps (FIDELITY-09/FIDELITY-10 in
  // .planning/REQUIREMENTS.md), both since fixed and proven real here.
  val p2 = Point.origin()
  p1 match
    case Point(x, y) => println(s"p1 = Point($x, $y), as case class toString: $p1")

  // case class copy() -- a real synthesized member, not hand-written by Kettle's own emitted TASTY protocol.
  // Every parameter must be given explicitly: Kotlin's own synthesized copy() has a default value per
  // parameter (defaulting to `this.field`), but default arguments are a separate, already-tracked v1 gap
  // (UnsupportedConstruct.DEFAULT_ARGUMENT) -- Kettle's emitted copy() takes no defaults yet.
  println(s"p1.copy(x = 10, y = p1.y) = ${p1.copy(x = 10, y = p1.y)}")

  // extension function, called with ordinary dot-syntax.
  println(s"p1.manhattanDistanceTo(p2) = ${p1.manhattanDistanceTo(p2)}")

  // top-level function + top-level property, both surfaced through Kettle's module-forwarder facade.
  println(s"describePoint(p1) = ${describePoint(p1)}")
  println(s"defaultOrigin = $defaultOrigin")

  // sealed hierarchy: real Scala 3 exhaustiveness checking, no `case _ =>` needed.
  val shapes: List[Shape] = List(Circle(2.0), Rectangle(3.0, 4.0), Triangle(5.0, 6.0))
  for shape <- shapes do
    val description = shape match
      case Circle(radius)           => s"circle, area = ${area(shape)}"
      case Rectangle(width, height) => s"rectangle, area = ${area(shape)}"
      case Triangle(base, height)   => s"triangle, area = ${area(shape)}"
    println(s"  ${describeShape(shape)} -> $description")

  // generic classes with declaration-site variance. Plain classes (not case classes) construct with `new`.
  // boxedShape.value -- a PLAIN (non-data, non-enum) class's own constructor property accessor -- ONCE
  // crashed at runtime too (FIDELITY-11 in .planning/REQUIREMENTS.md, since fixed): kotlinc compiles
  // `val value: T` to a `getValue()` JVM method, and unlike a case class's own accessors, a plain class
  // used to get no runtime-backing forwarder at all to match what TASTY declares.
  val boxedCircle: Box[Circle] = new Box[Circle](Circle(1.0))
  val boxedShape: Box[Shape] = boxedCircle // Box[+T] is covariant: Box[Circle] <: Box[Shape]
  println(s"boxedShape.value = ${boxedShape.value}")

  val sink: Sink[Shape] = new Sink[Shape]()
  val circleSink: Sink[Circle] = sink // Sink[-T] is contravariant: Sink[Shape] <: Sink[Circle]
  circleSink.accept(Circle(9.0))
  println(s"sink.count() = ${sink.count()}")

  // object singleton.
  println(s"Registry.describe(p1's shape) = ${Registry.describe(Circle(1.0))}")

  // Kotlin functions taking/returning a Kotlin function type. Both ONCE crashed with a real, located
  // registry refusal (Functions.kt's own note) -- Kettle now maps kotlin.FunctionN to the REAL
  // kotlin.jvm.functions.FunctionN class, and a plain Scala 3 lambda literal SAM-converts to it directly,
  // no bridging code anywhere in Kettle. mapAll's own List[Int] parameter needed a second, closely related
  // fix too (kotlin.collections.List -> the real java.util.List).
  println(s"applyTwice(3, x => x + 1) = ${applyTwice(3, x => x + 1)}")
  println(s"mapAll([1,2,3], x => x * 2) = ${mapAll(java.util.List.of(1, 2, 3), x => x * 2)}")

  println()
  println("=== Kotlin enum -> Scala 3 enum ===")

  // Kettle emits a Kotlin `enum class` as a real Scala 3 `enum` -- `values`/`valueOf`/`fromOrdinal`/
  // `.ordinal` and exhaustive matching all work exactly as they would against a native Scala 3 enum
  // (proven by `EnumRuntimeRoundTripTest` in kettle-compiler-plugin; this section exercises the same shape
  // against a real Gradle-built jar rather than an in-process kctfork compile).
  val allDirections = Direction.values
  println(s"Direction.values.length = ${allDirections.length}")
  val north = Direction.valueOf("NORTH")
  println(s"Direction.valueOf(\"NORTH\") = $north, ordinal = ${north.ordinal}")
  for d <- allDirections do
    val described = d match
      case Direction.NORTH => "N"
      case Direction.SOUTH => "S"
      case Direction.EAST  => "E"
      case Direction.WEST  => "W"
    println(s"  $d ($described) -> opposite(d) = ${opposite(d)}")

  println()
  println("=== scala.deriving.Mirror -- typeclass derivation over Kettle-emitted types ===")

  // Mirror support is Phase 10 scope (MIRROR-01, .planning/FEATURE-PARITY.md) -- but this section proves
  // scala.deriving.Mirror ALREADY works for Kettle-emitted types TODAY, with zero Kettle-side support: Scala
  // 3's own typer synthesizes a Mirror.Of[T] given instance purely from T's symbol shape (isCase flag, a
  // companion apply/unapply matching product arity/element types) -- exactly what Kettle's CASE_CLASS and
  // sealed-hierarchy encoding already produces (DATA-01/SEALED-01..03), with no dedicated Mirror machinery
  // needed. This is real derivation-library usage: `summon[Mirror.ProductOf[Point]]` is precisely how
  // libraries like circe/upickle derive an instance FOR an existing type (no `derives` clause required on
  // the type itself).
  val pointMirror = summon[Mirror.ProductOf[Point]]
  println(s"Point is a Mirror.Product, element labels = ${constValueTuple[pointMirror.MirroredElemLabels]}")

  // Note: MirroredElemLabels order here is whatever order Kettle's sealedChildren list assigns internally --
  // not necessarily Shape.kt's own declaration order (Circle, Rectangle, Triangle). Mirror.Sum's own contract
  // only requires internal self-consistency between MirroredElemTypes/MirroredElemLabels and each case's
  // `ordinal`, which the round-trip below proves; it never promises declaration order.
  val shapeMirror = summon[Mirror.SumOf[Shape]]
  println(s"Shape is a Mirror.Sum, case labels = ${constValueTuple[shapeMirror.MirroredElemLabels]}")

  // Not just compile-time labels -- Mirror.fromProduct genuinely reads a REAL Point instance's real field
  // values at runtime, the same mechanism a derived Show/Eq/Encoder instance would use internally.
  val p1Elements = Tuple.fromProductTyped(p1)(using pointMirror)
  println(s"p1's elements via Mirror.fromProduct: $p1Elements")

  println()
  println("=== Real vendored Arrow, with native Scala 3 fidelity ===")

  // Either<String, Int> -- both branches, exhaustive match, no catch-all.
  for input <- List("42", "-7") do
    val result: Either[String, Int] = parsePositive(input)
    val described = result match
      case Either.Left(reason) => s"Left($reason)"
      case Either.Right(value) => s"Right($value)"
    println(s"  parsePositive($input) = $described")

  // Either.swap() -- callable, unlike .map/.flatMap/.isLeft/.isRight (all refused: Functions.kt's own note
  // explains why even simple-looking boolean accessors like isLeft/isRight are refused here, since Arrow's
  // own Kotlin source implements them via inline contract-checked lambdas -- a Kotlin function type either
  // way). swap() takes no function-typed parameter at all, so it survives Kettle's registry untouched.
  val toSwap: Either[String, Int] = Either.Right(99)
  println(s"  $toSwap.swap() = ${toSwap.swap()}")

  // Option<String>. Some/None are unqualified siblings of Option in arrow.core.
  // Both inputs are exercised here, including "nope" -- lookupGreeting("nope") returns Arrow's OWN None
  // instance (real Kotlin code: `Option.fromNullable(a) = if (a != null) Some(a) else None`). This ONCE
  // failed: a Kotlin `object` value produced by real Kotlin code was not the same runtime identity as
  // Kettle's Scala-facing None$ facade, so `case None =>` genuinely failed to match it with a real
  // `MatchError` -- building this very example is what found that gap, tracked and FIXED (this direction
  // only -- see ArrowGlue.kt's own note on the SAME requirement's still-open reverse direction) as
  // FIDELITY-13 in .planning/REQUIREMENTS.md.
  for name <- List("kettle", "nope") do
    val result: Option[String] = lookupGreeting(name)
    val described = result match
      case Some(value) => s"Some($value)"
      case None        => "None"
    println(s"  lookupGreeting($name) = $described")

  // Ior<String, Int> -- all three branches, exhaustive match. Three fixed-value functions rather than one
  // taking optional/nullable parameters -- see the FIDELITY-03/FIDELITY-13 note on their Kotlin declaration
  // (ArrowGlue.kt): both parameter shapes tried hit a real, tracked runtime gap building this example.
  val iorResults: List[Ior[String, Int]] = List(noScores(), oneScore(5), bothScores(3, 4))
  for result <- iorResults do
    val described = result match
      case Ior.Left(note)        => s"Left($note)"
      case Ior.Right(total)      => s"Right($total)"
      case Ior.Both(note, total) => s"Both($note, $total)"
    println(s"  $described")

  println()
  println("Done.")
