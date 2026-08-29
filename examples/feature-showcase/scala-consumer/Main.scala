//> using scala 3.3.8
//> using dep "org.jetbrains.kotlin:kotlin-stdlib:2.4.0"
//> using dep "com.example.features:feature-showcase-kotlin-lib:0.1.0"

// A real, standalone Scala 3 source file that consumes the `feature-showcase-kotlin-lib` jar Kettle built --
// exercising every ✅ Complete / 🚧 Partial row of `.planning/FEATURE-PARITY.md`'s Core Shapes and Extended
// Fidelity tables, real kotlinc -> real Kettle plugin -> real scalac -> real JVM. See README.md (or run.sh)
// next to this file for build/run instructions, and README.md's own top-level table for what's covered
// here versus what's deliberately NOT (still Deferred or Out of scope).
//
// Nothing here is Kettle-aware syntax -- every construct below is exactly what you would write against a
// hierarchy designed and compiled as native Scala 3 from the start.

import com.example.features.*

@main def run(): Unit =
  println("=== Core Shapes ===")

  // data class -> case class: construction, equals/toString, positional unapply-with-binding, copy().
  val p1 = Point(3, 4)
  p1 match
    case Point(x, y) => println(s"p1 = Point($x, $y), as case class toString: $p1")
  println(s"p1.copy(x = 10, y = p1.y) = ${p1.copy(x = 10, y = p1.y)}")

  // interface/inheritance, top-level function/property, extension function, `object` singleton, an
  // ordinary companion `object` member.
  val greeters: List[Greeter] = List(new EnglishGreeter(), new FormalGreeter("Dr."), FormalGreeter.default())
  for g <- greeters do println(s"  ${g.greet("Ada")}")
  println(s"describePoint(p1) = ${describePoint(p1)}")
  println(s"defaultOrigin = $defaultOrigin")
  println(s"p1.manhattanDistanceTo(defaultOrigin) = ${p1.manhattanDistanceTo(defaultOrigin)}")
  println(s"Registry.describe(a circle) = ${Registry.describe(Circle(1.0))}, Registry.count() = ${Registry.count()}")

  // row 26: a class-body `var` is genuinely WRITABLE from Scala, not just readable -- c.value = 5 really
  // mutates the underlying Kotlin instance.
  val counter = new Counter()
  counter.value = 10
  println(s"counter.value = 10 [written from Scala], counter.increment() = ${counter.increment()}, counter.value = ${counter.value}")

  // sealed hierarchy: real Scala 3 exhaustiveness checking, no `case _ =>` needed.
  val shapes: List[Shape] = List(Circle(2.0), Rectangle(3.0, 4.0), Triangle(5.0, 6.0))
  for shape <- shapes do
    val description = shape match
      case Circle(radius)           => s"circle, area = ${area(shape)}"
      case Rectangle(width, height) => s"rectangle, area = ${area(shape)}"
      case Triangle(base, height)   => s"triangle, area = ${area(shape)}"
    println(s"  ${describeShape(shape)} -> $description")

  // Kotlin `enum class` -> real Scala 3 `enum`.
  val allDirections = Direction.values
  println(s"Direction.values.length = ${allDirections.length}")
  for d <- allDirections do println(s"  $d -> opposite = ${opposite(d)}")

  // declaration-site variance: real widening assignments, not just typechecking the declaration.
  // `new Box[Circle](...)`, not bare `Box(Circle(1.0))`: Scala 3's own "Creator Applications" (bare
  // `Foo(args)` for ANY class, not just a case class) currently mis-infers the type argument against a
  // Kettle-emitted GENERIC plain class (`Required: Nothing & Box#T`) -- a real, newly-found gap, not
  // exercised by a non-generic Kettle class (see Widget below, constructible either way in native Scala,
  // though `new` is used here throughout for consistency). Tracked in FEATURE-PARITY.md.
  val boxedCircle: Box[Circle] = new Box[Circle](Circle(1.0))
  val boxedShape: Box[Shape] = boxedCircle // Box[+T] is covariant: Box[Circle] <: Box[Shape]
  println(s"boxedShape.value = ${boxedShape.value}")
  val sink = new Sink[Shape]()
  val circleSink: Sink[Circle] = sink // Sink[-T] is contravariant: Sink[Shape] <: Sink[Circle]
  circleSink.accept(Circle(9.0))
  println(s"sink.count() = ${sink.count()}")

  println()
  println("=== Extended Fidelity ===")

  // FIDELITY-01: named arguments (out of source order) and default-value trailing overloads.
  println(s"greet(\"Bob\", \"hi\") = ${greet("Bob", "hi")}")
  println(s"greet(\"Bob\") [defaulted greeting] = ${greet("Bob")}")
  println(s"describePoint(p = p1) [named] = ${describePoint(p = p1)}")
  val r = new Rect(3, 4)
  println(s"r.area() = ${r.area()}, r.resize(newWidth = 10).area() = ${r.resize(newWidth = 10).area()}")

  // FIDELITY-02: operator overloading -- real symbolic Scala operators, not just the plain-named method.
  val v1 = new Vec(1, 2)
  val v2 = new Vec(10, 20)
  println(s"(v1 + v2).show() = ${(v1 + v2).show()}")
  println(s"(-v1).show() = ${(-v1).show()}")
  val grid = new Grid(5)
  println(s"grid(3) = ${grid(3)}")
  val adder = new Adder(100)
  println(s"adder(7) = ${adder(7)}")

  // FIDELITY-03: nullable types -- null-to-nullable works, null-to-non-null is safely rejected at Kotlin's
  // own runtime boundary (not exercised here, see NullableTypeAcceptanceTest for that direction), and a
  // nullable primitive genuinely returns Scala-visible null.
  println(s"greetNullable(null) = ${greetNullable(null)}")
  println(s"greetNullable(\"Cleo\") = ${greetNullable("Cleo")}")
  println(s"findEven(4) = ${findEven(4)}, findEven(5) = ${findEven(5)}")

  // FIDELITY-04: delegated properties (val/read-only only -- see README for the var-property scope note).
  val lazyHolder = new LazyHolder()
  println(s"lazyHolder.value [by lazy] = ${lazyHolder.value}")
  val tracked = new Tracked(42)
  println(s"tracked.current [custom delegate] = ${tracked.current}")
  val mutableTracked = new MutableTracked(1)
  mutableTracked.current = 7
  println(s"mutableTracked.current [custom read-write delegate, written from Scala] = ${mutableTracked.current}")

  // FIDELITY-05: companion factory pattern -- a bare `Coord(x, y)` factory call, not `Coord.Companion.invoke`.
  val c = Coord(7, 8)
  println(s"Coord(7, 8).show() = ${c.show()}")

  // FIDELITY-06: `internal` visibility -- only Widget's PUBLIC method is visible/callable here;
  // `internalMethod()` is absent from Kettle-emitted TASTY entirely (this line would fail to compile if
  // uncommented: widget.internalMethod()).
  val widget = new Widget("gadget")
  println(s"widget.publicMethod() = ${widget.publicMethod()}")

  // FUTURE-11: `fun interface` / SAM conversion -- an ordinary Scala lambda literal.
  println(s"applyTransformer(5, x => x * x) = ${applyTransformer(5, x => x * x)}")

  // Ordinary Kotlin function-typed parameters.
  println(s"applyTwice(3, x => x + 1) = ${applyTwice(3, x => x + 1)}")

  // FUTURE-07 (functional half): function literal with receiver -- the receiver is an explicit leading
  // positional parameter (`b => b.append(...)`), not Kotlin's own implicit-receiver DSL sugar.
  val built = build(b => { b.append("hello "); b.append("world") })
  println(s"""build(b => { b.append("hello "); b.append("world") }) = $built""")

  // FUTURE-10 (function-type half): a Kotlin top-level function reference (`::square`), built entirely on
  // the Kotlin side, called through an ordinary function-typed value.
  println(s"applyRef(6) [built from ::square] = ${applyRef(6)}")

  println()
  println("=== JVM Interop Pain Points row 7: context parameters ===")

  // CTXREC-01: a `context(...)` function -- callable with an implicit `given` in scope.
  val logger = new Logger()
  given Logger = logger
  val greeted = greetWithLog("Grace")
  println(s"greetWithLog(\"Grace\") = $greeted, logger.seen = ${logger.seen.toString}")

  println()
  println("Done.")
