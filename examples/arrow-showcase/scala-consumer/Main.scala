// A real, standalone Scala 3 source file that consumes the `arrow-showcase-kotlin-lib` jar Kettle built.
// Compile and run instructions: see README.md (or run.sh) next to this file.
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

@main def run(): Unit =
  println("=== Kettle's own features ===")

  // data class -> Scala 3 case class: construction, equals/toString, positional unapply-with-binding.
  val p1 = Point(3, 4)
  // NOTE: two related things Point's Kotlin source also declares are NOT called here, because both
  // typecheck from Scala 3 but crash at runtime with NoSuchMethodError -- tracked in
  // .planning/REQUIREMENTS.md, both discovered building this very example:
  //  - Point.origin(), a data-class companion's own custom method (FIDELITY-09)
  //  - defaultOrigin, a top-level Kotlin `val` property (FIDELITY-10 -- no Kotlin property has a runtime
  //    forwarder yet, full stop)
  // p2 below uses the one construction path that IS proven to work: the synthesized case-class `apply`.
  val p2 = Point(0, 0)
  p1 match
    case Point(x, y) => println(s"p1 = Point($x, $y), as case class toString: $p1")

  // extension function, called with ordinary dot-syntax.
  println(s"p1.manhattanDistanceTo(p2) = ${p1.manhattanDistanceTo(p2)}")

  // top-level function, surfaced through Kettle's module-forwarder facade.
  println(s"describePoint(p1) = ${describePoint(p1)}")

  // sealed hierarchy: real Scala 3 exhaustiveness checking, no `case _ =>` needed.
  val shapes: List[Shape] = List(Circle(2.0), Rectangle(3.0, 4.0), Triangle(5.0, 6.0))
  for shape <- shapes do
    val description = shape match
      case Circle(radius)           => s"circle, area = ${area(shape)}"
      case Rectangle(width, height) => s"rectangle, area = ${area(shape)}"
      case Triangle(base, height)   => s"triangle, area = ${area(shape)}"
    println(s"  ${describeShape(shape)} -> $description")

  // generic classes with declaration-site variance. Plain classes (not case classes) construct with `new`.
  // NOTE: boxedShape.value is deliberately not read here -- a PLAIN (non-data, non-enum) class's own
  // constructor property accessor is a known, pre-existing gap (FIDELITY-11 in .planning/REQUIREMENTS.md):
  // kotlinc compiles `val value: T` to a `getValue()` JVM method, and unlike a case class's own accessors,
  // a plain class gets no runtime-backing forwarder named `value()` to match what TASTY declares. The
  // variance assignment below is still real, load-bearing proof: it only compiles because Box[+T] genuinely
  // reached Scala 3 as covariant, not because nothing was checked.
  val boxedCircle: Box[Circle] = new Box[Circle](Circle(1.0))
  val boxedShape: Box[Shape] = boxedCircle // Box[+T] is covariant: Box[Circle] <: Box[Shape]
  println(s"boxedCircle: Box[Circle] widens to boxedShape: Box[Shape] -- Box[+T] variance accepted by scalac")

  val sink: Sink[Shape] = new Sink[Shape]()
  val circleSink: Sink[Circle] = sink // Sink[-T] is contravariant: Sink[Shape] <: Sink[Circle]
  circleSink.accept(Circle(9.0))
  println(s"sink.count() = ${sink.count()}")

  // object singleton.
  println(s"Registry.describe(p1's shape) = ${Registry.describe(Circle(1.0))}")

  println()
  println("=== Real vendored Arrow, with native Scala 3 fidelity ===")

  // Either<String, Int> -- both branches, exhaustive match, no catch-all.
  for input <- List("42", "-7") do
    val result: Either[String, Int] = parsePositive(input)
    val described = result match
      case Either.Left(reason) => s"Left($reason)"
      case Either.Right(value) => s"Right($value)"
    println(s"  parsePositive($input) = $described")

  // Option<String>. Some/None are unqualified siblings of Option in arrow.core.
  // NOTE: only the "kettle" input is exercised here, not "nope" -- lookupGreeting("nope") returns Arrow's
  // OWN None instance (real Kotlin code: `Option.fromNullable(a) = if (a != null) Some(a) else None`), and
  // a Kotlin `object` value produced by real Kotlin code is not the same runtime identity as Kettle's
  // Scala-facing None$ facade, so `case None =>` genuinely fails to match it (tracked as FIDELITY-13 in
  // .planning/REQUIREMENTS.md -- discovered building this very example). `None` constructed directly as a
  // Scala-source literal (`val n: Option[Int] = None`) is unaffected -- proven by
  // ArrowOptionAcceptanceTest's own existing test, which constructs it exactly that way.
  for name <- List("kettle") do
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
