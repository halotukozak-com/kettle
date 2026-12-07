# Kotlin can be TASTy

Call Kotlin from Scala 3 without wrappers or rewrites. Kettle writes the TASTy (Typed Abstract Syntax Trees, the Scala 3 compiler's tree format) and `.class` patches for your Kotlin library, and `scalac` reads them as if the code were Scala.

```mermaid
flowchart LR
    K["<b>Kotlin</b><br/>your library"] -->|"Kettle"| T["<b>TASTy + .class patches</b><br/>one .tasty per class"]
    T -->|"scalac"| S["<b>Scala 3</b><br/>typechecks it as Scala"]
    style K fill:transparent,stroke:#7f52ff,stroke-width:3px
    style T fill:transparent,stroke:#e44857,stroke-width:3px
    style S fill:transparent,stroke:#dc322f,stroke-width:3px
```

[Get started](docs/guide/usage.md) · [What is not supported](docs/guide/unsupported-constructs.md)

## Write it in Kotlin, call it from Scala

Real Kotlin first, plain Scala 3 calling it second. The first two samples come from the tested [feature-showcase](examples/feature-showcase) project and its recorded run; the rest from the compiler-plugin test fixtures, with the output each fixture asserts.

### Sealed hierarchies, matched exhaustively

Kotlin, `Shapes.kt`:

```kotlin
sealed class Shape

data class Circle(val radius: Double) : Shape()

data class Rectangle(val width: Double, val height: Double) : Shape()

data class Triangle(val base: Double, val height: Double) : Shape()
```

Scala 3, `Main.scala`:

```scala
val shapes: List[Shape] = List(Circle(2.0), Rectangle(3.0, 4.0), Triangle(5.0, 6.0))
for shape <- shapes do
  val description = shape match
    case Circle(radius) => s"circle, area = ${area(shape)}"
    case Rectangle(width, height) => s"rectangle, area = ${area(shape)}"
    case Triangle(base, height) => s"triangle, area = ${area(shape)}"
  println(s"  ${describeShape(shape)} -> $description")
```

```text
$ scala-cli run Main.scala
  circle -> circle, area = 12.566370614359172
  rectangle -> rectangle, area = 12.0
  triangle -> triangle, area = 15.0
```

### Context parameters

Kotlin, `ContextParams.kt`:

```kotlin
context(logger: Logger)
fun greetWithLog(name: String): String {
    logger.log("greeting $name")
    return "hello $name"
}
```

Scala 3, `Main.scala`:

```scala
given Logger = new Logger()
val greeted = greetWithLog("Grace")
println(s"greetWithLog(\"Grace\") = $greeted, logger.seen = ${summon[Logger].seen.toString}")
```

```text
$ scala-cli run Main.scala
greetWithLog("Grace") = hello Grace, logger.seen = greeting Grace
```

### Coroutines

A suspend function derives as a method with a trailing using Continuation clause.

Kotlin, `Suspend.kt`:

```kotlin
suspend fun triple(x: Int): Int = x * 3
```

Scala 3, `NonZeroArity.scala`:

```scala
println(Await.result(Future.fromSuspend(triple(7)), Duration.Inf))

flowOf(1, 2, 3).onEach(suspend: (v: Int) =>
  seen += v
  ()
).collect(collector)
```

```text
$ scala-cli run NonZeroArity.scala
21
```

### Reified type parameters and KType

An inline function with a reified type parameter derives as a method that takes the type as a ClassTag, and a Kotlin function that takes a KType accepts the KTypeOf given of a Scala type.

Kotlin, `Probe.kt`:

```kotlin
inline fun <reified T> isA(value: Any?): Boolean = value is T

fun describe(type: KType): String = "${type.arguments.size} type argument, nullable=${type.isMarkedNullable}"
```

Scala 3, `Consumer.scala`:

```scala
println(isA[String]("x"))
println(describe(summon[KTypeOf[java.util.List[String]]]))
```

```text
$ scala-cli run Consumer.scala
true
1 type argument, nullable=false
```

### Value classes

A Kotlin value class keeps its own Scala type as a parameter, a return value and a receiver, defaulted parameters included.

Kotlin, `Box.kt`:

```kotlin
@JvmInline
value class Box<T>(val v: T)

fun greet(b: Box<String>, n: Int = 1): String = b.v + n

fun wrap(s: String, n: Int = 1): Box<String> = Box(s + n)

fun Box<String>.shout(n: Int = 1): String = v.uppercase() + n
```

Scala 3, `Consumer.scala`:

```scala
println(greet(Box("a"), 2))
println(greet(Box("b")))
println(wrap("c", 2).v)
println(wrap("d").v)
println(Box("e").shout(3))
```

```text
$ scala-cli run Consumer.scala
a2
b1
c2
d1
E3
```

### Mirrors and derives

A Kotlin data class gets a Mirror.Product with no Kettle-side code, and a sealed hierarchy gets a Mirror.Sum.

Kotlin, `Fixture.kt`:

```kotlin
data class Point(val x: Int, val y: Int)

sealed interface Shape
data class Circle(val radius: Double) : Shape
data class Square(val side: Double) : Shape
```

Scala 3, `Consumer.scala`:

```scala
given Show[Point] = Show.derived
given Show[Shape] = Show.derived

val shapes: List[Shape] = List(Circle(1.5), Square(2.0))
println(Point(3, 4).show)
shapes.foreach(shape => println(shape.show))
```

```text
$ scala-cli run Consumer.scala
Point(x=3,y=4)
Circle(radius=1.5)
Square(side=2.0)
```

## More features

### Default and named parameters

Omit a defaulted argument, or name the ones you pass. Scala reads the parameter names from the TASTy.

Kotlin, `Defaults.kt`:

```kotlin
fun greet(name: String, greeting: String = "hello"): String = "$greeting, $name"

class Rect(val width: Int, val height: Int) {
    fun area(): Int = width * height

    fun resize(newWidth: Int, newHeight: Int = 5): Rect = Rect(newWidth, newHeight)
}
```

Scala 3, `Main.scala`:

```scala
println(s"greet(\"Bob\", \"hi\") = ${greet("Bob", "hi")}")
println(s"greet(\"Bob\") [defaulted greeting] = ${greet("Bob")}")
println(s"describePoint(p = p1) [named] = ${describePoint(p = p1)}")
val r = new Rect(3, 4)
println(s"r.area() = ${r.area()}, r.resize(newWidth = 10).area() = ${r.resize(newWidth = 10).area()}")
```

```text
$ scala-cli run Main.scala
greet("Bob", "hi") = hi, Bob
greet("Bob") [defaulted greeting] = hello, Bob
describePoint(p = p1) [named] = Point(3, 4)
r.area() = 12, r.resize(newWidth = 10).area() = 50
```

### Top-level and extension functions

A Kotlin top-level function becomes a Scala function, an extension function becomes a method on its receiver, and an extension property reads like a field.

Kotlin, `Basics.kt`:

```kotlin
fun describePoint(p: Point): String = "Point(${p.x}, ${p.y})"

val defaultOrigin: Point = Point(0, 0)

fun Point.manhattanDistanceTo(other: Point): Int = Math.abs(x - other.x) + Math.abs(y - other.y)

val Point.isOrigin: Boolean get() = x == 0 && y == 0
```

Scala 3, `Main.scala`:

```scala
println(s"describePoint(p1) = ${describePoint(p1)}")
println(s"defaultOrigin = $defaultOrigin")
println(s"p1.manhattanDistanceTo(defaultOrigin) = ${p1.manhattanDistanceTo(defaultOrigin)}")
println(s"p1.isOrigin = ${p1.isOrigin}, defaultOrigin.isOrigin = ${defaultOrigin.isOrigin}")
```

```text
$ scala-cli run Main.scala
describePoint(p1) = Point(3, 4)
defaultOrigin = Point(x=0, y=0)
p1.manhattanDistanceTo(defaultOrigin) = 7
p1.isOrigin = false, defaultOrigin.isOrigin = true
```

### Delegated properties

A property backed by lazy or a custom delegate reads like any other property. Scala can assign to a read-write delegated property.

Kotlin, `Delegated.kt`:

```kotlin
class LazyHolder {
    val value: String by lazy { "computed-once" }
}
```

Scala 3, `Main.scala`:

```scala
val lazyHolder = new LazyHolder()
println(s"lazyHolder.value [by lazy] = ${lazyHolder.value}")
```

```text
$ scala-cli run Main.scala
lazyHolder.value [by lazy] = computed-once
```

### Operator overloading

Kotlin operator functions get real Scala operator names, next to the plain-named methods.

Kotlin, `Operators.kt`:

```kotlin
class Vec(val x: Int, val y: Int) {
    fun show(): String = "$x,$y"

    operator fun plus(other: Vec): Vec = Vec(x + other.x, y + other.y)

    operator fun unaryMinus(): Vec = Vec(-x, -y)
}
```

Scala 3, `Main.scala`:

```scala
val v1 = new Vec(1, 2)
val v2 = new Vec(10, 20)
println(s"(v1 + v2).show() = ${(v1 + v2).show()}")
println(s"(-v1).show() = ${(-v1).show()}")
```

```text
$ scala-cli run Main.scala
(v1 + v2).show() = 11,22
(-v1).show() = -1,-2
```

### Companion factories

A companion operator fun invoke becomes a Scala apply, so Coord(7, 8) reads like a constructor call.

Kotlin, `Factory.kt`:

```kotlin
class Coord(val x: Int, val y: Int) {
    companion object {
        operator fun invoke(x: Int, y: Int): Coord = Coord(x, y)
    }

    fun show(): String = "($x, $y)"
}
```

Scala 3, `Main.scala`:

```scala
val c = Coord(7, 8)
println(s"Coord(7, 8).show() = ${c.show()}")
```

```text
$ scala-cli run Main.scala
Coord(7, 8).show() = (7, 8)
```

### Enum classes

A Kotlin enum class becomes a Scala 3 enum with values, valueOf and ordinal.

Kotlin, `Shapes.kt`:

```kotlin
enum class Direction { NORTH, SOUTH, EAST, WEST }

fun opposite(d: Direction): Direction = when (d) {
    Direction.NORTH -> Direction.SOUTH
    Direction.SOUTH -> Direction.NORTH
    Direction.EAST -> Direction.WEST
    Direction.WEST -> Direction.EAST
}
```

Scala 3, `Main.scala`:

```scala
val allDirections = Direction.values
println(s"Direction.values.length = ${allDirections.length}")
for d <- allDirections do println(s"  $d -> opposite = ${opposite(d)}")
```

```text
$ scala-cli run Main.scala
Direction.values.length = 4
  NORTH -> opposite = SOUTH
  SOUTH -> opposite = NORTH
  EAST -> opposite = WEST
  WEST -> opposite = EAST
```

### Generics with variance

Kotlin declaration-site variance (out and in) carries over to the Scala type parameters.

Kotlin, `Variance.kt`:

```kotlin
class Box<out T>(val value: T)

class Sink<in T> {
    private var count = 0

    fun accept(value: T) {
        count += 1
    }

    fun count(): Int = count
}
```

Scala 3, `Main.scala`:

```scala
val boxedCircleExplicit: Box[Circle] = new Box[Circle](Circle(1.0))
val boxedShape: Box[Shape] = boxedCircleExplicit // Box[+T] is covariant: Box[Circle] <: Box[Shape]
println(s"boxedShape.value = ${boxedShape.value}")
val sink = new Sink[Shape]()
val circleSink: Sink[Circle] = sink // Sink[-T] is contravariant: Sink[Shape] <: Sink[Circle]
circleSink.accept(Circle(9.0))
```

```text
$ scala-cli run Main.scala
boxedShape.value = Circle(radius=1.0)
```

[The full list of what is supported](docs/guide/features.md)

## Two ways in

- **Gradle plugin.** Add the plugin to your own Kotlin library and every build also writes the TASTy and the class patches. [Gradle usage](docs/guide/usage.md#gradle-author-side).
- **sbt or Mill consumer.** Add one plugin line to a Scala 3 build and depend on a plain Kotlin jar. The Kotlin side needs no change. This covers sbt 1.x and 2.x and Mill 1.0. Neither the sbt plugin nor the Mill plugin is on a public registry yet. [sbt usage](docs/guide/usage.md#sbt-consumer-side), [Mill usage](docs/guide/usage.md#mill-consumer-side).

## From build file to output

1. Apply the plugin to the Kotlin library.
2. Write ordinary Kotlin.
3. The build writes `Point.tasty` and a companion class `Point$` next to `Point.class`.
4. Call it from Scala 3 and run it.

```kotlin
// build.gradle.kts
plugins {
    kotlin("jvm") version "2.4.0"
    id("com.halotukozak.kettle") version "1.0.0"
}
```

```kotlin
data class Point(val x: Int, val y: Int)
```

```scala
val p1 = Point(3, 4)
p1 match
  case Point(x, y) => println(s"p1 = Point($x, $y), as case class toString: $p1")
println(s"p1.copy(x = 10, y = p1.y) = ${p1.copy(x = 10, y = p1.y)}")
```

```text
$ scala-cli run Main.scala
p1 = Point(3, 4), as case class toString: Point(x=3, y=4)
p1.copy(x = 10, y = p1.y) = Point(x=10, y=4)
```

### Or from a Scala build

1. Add the plugin to the sbt or Mill build.
2. Depend on a plain Kotlin jar; the Kotlin side does not change.
3. Call it from Scala 3 and run it.

```scala
// project/plugins.sbt
addSbtPlugin("com.halotukozak" % "kettle-sbt-plugin" % "1.0.0")
```

```scala
// build.sbt
ThisBuild / scalaVersion := "3.9.0"
name := "my-consumer"

libraryDependencies ++= Seq(
  "io.arrow-kt" % "arrow-core-jvm" % "2.2.3",
  "org.http4k" % "http4k-core" % "6.58.0.0",
  "org.jetbrains.kotlin" % "kotlin-stdlib" % "2.4.0"
)
```

Or with Mill:

```scala
// build.mill
//| mvnDeps: ["com.halotukozak:kettle-mill-plugin_mill1_3:1.0.0"]
package build

import mill.*
import mill.scalalib.*
import halotukozak.kettle.mill.KettleModule

object myConsumer extends ScalaModule, KettleModule {
  def scalaVersion = "3.9.0"
  def mvnDeps = Seq(mvn"io.arrow-kt:arrow-core-jvm:2.2.3")
}
```

Published libraries, called from Scala 3 with the value each fixture of the `kettle-testkit` module asserts:

#### Arrow

```scala
val swapped: Either[Int, String] = Either.Right[Int](99).swap()
val result = swapped match
  case Either.Left(v) => v
  case Either.Right(_) => -1
println(result)
```

```text
$ scala-cli run EitherSwapConsumer.scala
99
```

#### kotlinx collections

```scala
import kotlinx.collections.immutable.persistentListOf
val base = persistentListOf(1, 2, 3)
val grown = base.add(4)
println(grown)
```

```text
$ scala-cli run GrownListProbe.scala
[1, 2, 3, 4]
```

#### http4k

```scala
val h1 = "/r1".bind(Method.GET).to(req => Response(Status.OK, "HTTP/1.1"))
val h2 = "/r2".bind(Method.GET).to(req => Response(Status.CREATED, "HTTP/1.1"))
println(routes(h1, h2).routes.size())
```

```text
$ scala-cli run Sc1RoutesVarargProbe.scala
2
```

## The pipeline in detail

Kettle reads Kotlin declarations, translates them and writes a TASTy file for each class, in the format `scalac` itself produces, and patches the class files Scala needs. A Kotlin declaration then typechecks as if someone had written it in Scala 3.

1. **Read.** Declarations come from your sources through a compiler plugin, or from a published jar through its Kotlin metadata. The jar path needs no kotlinc.
2. **Model.** Both readers fill the same language-neutral model, so a fix made once helps both paths.
3. **Translate.** A mapper turns that model into Scala 3 trees: case classes, enums, sealed traits, using clauses.
4. **Emit.** A hand-built pickler writes one .tasty file per class and patches the .class files Scala needs. Method bodies still run the bytecode kotlinc produced.

[Read the full overview](docs/guide/overview.md)

## Supported versions

Which part of Kettle is tested on each Kotlin line and Scala 3 version:

| Kotlin line | 3.3.9 (TASTy floor) | 3.9.0 (LTS) | 3.10.1 (newest release) |
|---|---|---|---|
| 1.9 (`1.9.25`) | ✓ (see note) | ✓ (see note) | ✓ |
| 2.0 (`2.0.21`) | ✓ (see note) | ✓ (see note) | ✓ |
| 2.1 (`2.1.21`) | ✓ (see note) | ✓ (see note) | ✓ |
| 2.2 (`2.2.21`) | ✓ (see note) | ✓ (see note) | ✓ |
| 2.3 (`2.3.21`) | ✓ (see note) | ✓ (see note) | ✓ |
| 2.4 (`2.4.21`) | ✓ (see note) | ✓ (see note) | ✓ |
| 2.5 (`2.5.0-Beta2`) | ✓ (see note) | ✓ (see note) | ✓ |

✓ means the compiler plugin and jar derivation are both tested. Note: Scala 3.3.9 and 3.9.0 cannot reach Java statics inherited from a superclass, which multi-file facades rely on. Only Scala 3.10.1 has the fix ([scala/scala3#27176](https://github.com/scala/scala3/issues/27176)). The backport to the 3.9 LTS was declined, and none is open for 3.3. Details in [Compatibility](docs/COMPATIBILITY.md).

## Get started

[Get started](docs/guide/usage.md) · [Gradle usage](docs/guide/usage.md#gradle-author-side) · [sbt usage](docs/guide/usage.md#sbt-consumer-side) · [What is not supported](docs/guide/unsupported-constructs.md) · [Examples](examples/README.md) · [Contributing](CONTRIBUTING.md)

Licensed under Apache License 2.0; see [LICENSE](LICENSE) and [NOTICE](NOTICE).
