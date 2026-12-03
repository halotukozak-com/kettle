//> using scala 3.3.8
//> using options -feature -deprecation -unchecked -Werror
//> using dep "org.jetbrains.kotlin:kotlin-stdlib:2.4.0"
//> using dep "com.example.features:feature-showcase-kotlin-lib:0.1.0"

// A real, standalone Scala 3 source file that consumes the `feature-showcase-kotlin-lib` jar Kettle built --
// exercising every ✅ Complete / 🚧 Partial row of `docs/guide/feature-parity.md`'s Core Shapes and Extended
// Fidelity tables, real kotlinc -> real Kettle plugin -> real scalac -> real JVM. See README.md (or run.sh)
// next to this file for build/run instructions, and README.md's own top-level table for what's covered
// here versus what's deliberately NOT (still Deferred or Out of scope).
//
// Nothing here is Kettle-aware syntax -- every construct below is exactly what you would write against a
// hierarchy designed and compiled as native Scala 3 from the start.

import com.example.features.*

@main def run(): Unit = {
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
  println(s"p1.isOrigin = ${p1.isOrigin}, defaultOrigin.isOrigin = ${defaultOrigin.isOrigin}")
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
      case Circle(radius) => s"circle, area = ${area(shape)}"
      case Rectangle(width, height) => s"rectangle, area = ${area(shape)}"
      case Triangle(base, height) => s"triangle, area = ${area(shape)}"
    println(s"  ${describeShape(shape)} -> $description")

  // Kotlin `enum class` -> real Scala 3 `enum`.
  val allDirections = Direction.values
  println(s"Direction.values.length = ${allDirections.length}")
  for d <- allDirections do println(s"  $d -> opposite = ${opposite(d)}")

  // declaration-site variance: real widening assignments, not just typechecking the declaration.
  val boxedCircleExplicit: Box[Circle] = new Box[Circle](Circle(1.0))
  val boxedShape: Box[Shape] = boxedCircleExplicit // Box[+T] is covariant: Box[Circle] <: Box[Shape]
  println(s"boxedShape.value = ${boxedShape.value}")
  val sink = new Sink[Shape]()
  val circleSink: Sink[Circle] = sink // Sink[-T] is contravariant: Sink[Shape] <: Sink[Circle]
  circleSink.accept(Circle(9.0))
  println(s"sink.count() = ${sink.count()}")

  // Scala 3 now infers T against a Kettle-emitted GENERIC class's primary
  // constructor -- both via `new` and via Creator Applications (bare `Foo(args)`, no `new`). The stale
  // "mis-infers" workaround this file used to carry is fixed; the
  // explicit-type-argument form above still works unchanged, kept as a control.
  val boxedCircleInferred: Box[Circle] = new Box(Circle(1.0))
  val boxedCircleBare: Box[Circle] = Box(Circle(1.0))
  assert(
    boxedCircleExplicit.value.radius == 1.0 && boxedCircleInferred.value.radius == 1.0 &&
      boxedCircleBare.value.radius == 1.0,
    s"Box inference: got ${boxedCircleExplicit.value.radius}, ${boxedCircleInferred.value.radius}, ${boxedCircleBare.value.radius}",
  )
  println(
    s"new Box(Circle(1.0)) [inferred] = $boxedCircleInferred, Box(Circle(1.0)) [bare, inferred] = $boxedCircleBare",
  )
  val pair = Pair(Tag("k"), Circle(2.0))
  val pairShown = pair.a.name + ":" + pair.b.radius
  assert(pairShown == "k:2.0", s"two-type-param inference: got $pairShown")
  println(s"""Pair(Tag("k"), Circle(2.0)) [both type args inferred] -> $pairShown""")

  println()
  println("=== Extended Fidelity ===")

  // Named arguments (out of source order) and default-value trailing overloads.
  println(s"greet(\"Bob\", \"hi\") = ${greet("Bob", "hi")}")
  println(s"greet(\"Bob\") [defaulted greeting] = ${greet("Bob")}")
  println(s"describePoint(p = p1) [named] = ${describePoint(p = p1)}")
  val r = new Rect(3, 4)
  println(s"r.area() = ${r.area()}, r.resize(newWidth = 10).area() = ${r.resize(newWidth = 10).area()}")

  // Operator overloading -- real symbolic Scala operators, not just the plain-named method.
  val v1 = new Vec(1, 2)
  val v2 = new Vec(10, 20)
  println(s"(v1 + v2).show() = ${(v1 + v2).show()}")
  println(s"(-v1).show() = ${(-v1).show()}")
  val grid = new Grid(5)
  println(s"grid(3) = ${grid(3)}")
  val adder = new Adder(100)
  println(s"adder(7) = ${adder(7)}")

  // Nullable types -- null-to-nullable works, null-to-non-null is safely rejected at Kotlin's
  // own runtime boundary (not exercised here, see NullableTypeAcceptanceTest for that direction), and a
  // nullable primitive genuinely returns Scala-visible null.
  println(s"greetNullable(null) = ${greetNullable(null)}")
  println(s"greetNullable(\"Cleo\") = ${greetNullable("Cleo")}")
  println(s"findEven(4) = ${findEven(4)}, findEven(5) = ${findEven(5)}")

  // Delegated properties (val/read-only only -- see README for the var-property scope note).
  val lazyHolder = new LazyHolder()
  println(s"lazyHolder.value [by lazy] = ${lazyHolder.value}")
  val tracked = new Tracked(42)
  println(s"tracked.current [custom delegate] = ${tracked.current}")
  val mutableTracked = new MutableTracked(1)
  mutableTracked.current = 7
  println(s"mutableTracked.current [custom read-write delegate, written from Scala] = ${mutableTracked.current}")

  // Companion factory pattern -- a bare `Coord(x, y)` factory call, not `Coord.Companion.invoke`.
  val c = Coord(7, 8)
  println(s"Coord(7, 8).show() = ${c.show()}")

  // `internal` visibility -- only Widget's PUBLIC method is visible/callable here;
  // `internalMethod()` is absent from Kettle-emitted TASTY entirely (this line would fail to compile if
  // uncommented: widget.internalMethod()).
  val widget = new Widget("gadget")
  println(s"widget.publicMethod() = ${widget.publicMethod()}")

  // `fun interface` / SAM conversion -- an ordinary Scala lambda literal.
  println(s"applyTransformer(5, x => x * x) = ${applyTransformer(5, x => x * x)}")

  // Ordinary Kotlin function-typed parameters.
  println(s"applyTwice(3, x => x + 1) = ${applyTwice(3, x => x + 1)}")

  // Function literal with receiver -- the receiver is an explicit leading
  // positional parameter (`b => b.append(...)`), not Kotlin's own implicit-receiver DSL sugar.
  val built = build { b => b.append("hello "); b.append("world") }
  println(s"""build(b => { b.append("hello "); b.append("world") }) = $built""")

  // A Kotlin top-level function reference (`::square`), built entirely on
  // the Kotlin side, called through an ordinary function-typed value.
  println(s"applyRef(6) [built from ::square] = ${applyRef(6)}")

  println()
  println("=== JVM Interop Pain Points row 7: context parameters ===")

  // A `context(...)` function -- callable with an implicit `given` in scope.
  given Logger = new Logger()
  val greeted = greetWithLog("Grace")
  println(s"greetWithLog(\"Grace\") = $greeted, logger.seen = ${summon[Logger].seen.toString}")

  println()
  println("=== Extended Kotlin Fidelity ===")

  // copy() partial application. Person's two fields have distinct JVM types (String,
  // Int), so BOTH a leading-field drop and a trailing-field drop survive the mapper's erased-signature
  // collision guard (Point above has two same-JVM-type Int fields, so only the trailing drop would survive
  // there -- a documented limitation, see CopyPartialApplicationAcceptanceTest, not exercised here).
  val person = Person("ann", 30)
  val personTrailing = person.copy(name = "bob")
  assert(personTrailing.name == "bob" && personTrailing.age == 30, s"trailing drop: got $personTrailing")
  val personLeading = person.copy(age = 31)
  assert(personLeading.name == "ann" && personLeading.age == 31, s"leading drop: got $personLeading")
  println(s"""person.copy(name = "bob") = $personTrailing, person.copy(age = 31) = $personLeading""")

  // A NON-trailing default (b is defaulted but followed by required c) is omittable
  // positionally or by name; the dropped dummy is interleaved at b's ORIGINAL position.
  val middlePositional = middleDefault(1, 3)
  assert(middlePositional == 5, s"positional: got $middlePositional")
  val middleNamed = middleDefault(a = 1, c = 3)
  assert(middleNamed == 5, s"named: got $middleNamed")
  println(s"middleDefault(1, 3) = $middlePositional, middleDefault(a = 1, c = 3) = $middleNamed")

  // A defaulted PRIMARY constructor parameter -- new Sized(3) uses kotlinc's real
  // default h = 5, not a dummy 0. (A defaulted SECONDARY constructor is refused with a located diagnostic
  // instead -- Sized has no secondary constructor, so that refusal is not exercised here; see
  // ConstructorDefaultAcceptanceTest.)
  val sized = new Sized(3)
  assert(sized.area() == 15, s"default argument: got ${sized.area()}")
  println(s"new Sized(3).area() = ${sized.area()}")

  // Interface delegation (`class Store : Repo by backing`) -- a delegated method, a
  // delegated val, and a delegated read/write var ALL forward to the backing instance; Store is usable
  // wherever a Repo is expected.
  val store = new Store(new Backing())
  assert(store.find(7) == "row7", s"method: got ${store.find(7)}")
  assert(store.count == 3, s"val: got ${store.count}")
  val cursorBefore = store.cursor
  store.cursor = 9
  assert(cursorBefore == 0 && store.cursor == 9, s"var read+write: got $cursorBefore -> ${store.cursor}")
  def useAsRepo(r: Repo): String = r.find(1) + ":" + r.count.toString
  val repoTyped = useAsRepo(new Store(new Backing()))
  assert(repoTyped == "row1:3", s"supertype-typed use: got $repoTyped")
  println(s"store.find(7) = ${store.find(7)}, store.count = ${store.count}, cursor 0->9 (written from Scala), Store as Repo = $repoTyped")

  // A monomorphic typealias resolves transparently in a signature, via Mirror
  // derivation, and via pattern matching.
  def takeAliased(a: BoxAlias): Int = unboxAliased(a)
  val aliasSignature = takeAliased(AliasedBox(11))
  assert(aliasSignature == 11, s"signature: got $aliasSignature")
  val aliasMirror = summon[scala.deriving.Mirror.ProductOf[BoxAlias]].fromProduct(Tuple1(5)).asInstanceOf[AliasedBox].x
  assert(aliasMirror == 5, s"Mirror: got $aliasMirror")
  val aliasedValue: BoxAlias = AliasedBox(8)
  val aliasMatch = aliasedValue match { case AliasedBox(v) => v }
  assert(aliasMatch == 8, s"pattern match: got $aliasMatch")
  println(s"typealias BoxAlias = AliasedBox -- signature=$aliasSignature, Mirror=$aliasMirror, match=$aliasMatch")

  // A function-type typealias is usable as an ordinary Scala function value.
  val aliasFunction = applyHandler((n: Int) => "n=" + n.toString, 3)
  assert(aliasFunction == "n=3", s"type alias function: got $aliasFunction")
  println(s"""typealias Handler = (Int) -> String -- applyHandler(n => "n="+n, 3) = $aliasFunction""")

  // A single-level `inner class`, Option B -- the outer instance is a leading
  // constructor parameter (`new Outer.Inner(outer, n)`), not Scala's own native path-dependent `outer.Inner`.
  val outer = new Outer("L")
  val inner = new Outer.Inner(outer, 5)
  assert(inner.describe() == "L:5", s"inner class: got ${inner.describe()}")
  println(s"new Outer.Inner(outer, 5).describe() = ${inner.describe()}")

  // A `@JvmInline value class` over a primitive AND over String keeps its own Scala type at direct
  // non-null positions; a consumer builds one through its derived companion `apply`.
  val stretched = raw(stretch(Meters(3.0)))
  assert(stretched == 6.0, s"primitive-underlying: got $stretched")
  val greeted2 = nameOf(greetName(Name("bob")))
  assert(greeted2 == "hi bob", s"String-underlying: got $greeted2")
  println(s"""raw(stretch(Meters(3.0))) = $stretched, nameOf(greetName(Name("bob"))) = $greeted2""")

  // UInt/ULong/UByte/UShort keep their Kotlin type too; Scala cannot construct them, so each comes
  // from a Kotlin-side `...Of(text)` helper and is read back through `toString`.
  val addResult = addU(uintOf("2"), uintOf("3")).toString
  assert(addResult == "5", s"UInt: got $addResult")
  val wideResult = wideU(ulongOf("2"), ulongOf("3")).toString
  assert(wideResult == "5", s"ULong: got $wideResult")
  val byteResult = byteU(ubyteOf("7")).toString
  assert(byteResult == "7", s"UByte: got $byteResult")
  val shortResult = shortU(ushortOf("9")).toString
  assert(shortResult == "9", s"UShort: got $shortResult")
  println(s"addU(2,3) = $addResult, wideU(2,3) = $wideResult, byteU(7) = $byteResult, shortU(9) = $shortResult")

  // Intersection-bound runtime round-trip and class-level + method-level f-bounds are both deferred to
  // v2. Not demonstrated in this showcase.

  println()
  println("Done.")
}
