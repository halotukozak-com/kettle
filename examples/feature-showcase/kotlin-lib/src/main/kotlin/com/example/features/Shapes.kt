package com.example.features

// Data class, sealed hierarchy, enum class, and when-over-sealed dispatch, all in one file since they
// compose naturally in real Kotlin code.

/** A Kotlin `data class` -> a Scala 3 case class (copy/equals/hashCode/unapply). */
data class Point(val x: Int, val y: Int)

/** A Kotlin `sealed class` -> a Scala 3 `sealed trait` + case-class hierarchy, with real JVM
 *  `PermittedSubclasses` (needed for exhaustiveness checking without a `case _ =>` fallback). */
sealed class Shape

data class Circle(val radius: Double) : Shape()

data class Rectangle(val width: Double, val height: Double) : Shape()

data class Triangle(val base: Double, val height: Double) : Shape()

/** A real Kotlin `when`-over-sealed-hierarchy dispatch, exhaustively matched -- Scala 3 gets a genuine
 *  `match` with working exhaustiveness against this same hierarchy (see Main.scala). */
fun area(shape: Shape): Double = when (shape) {
    is Circle -> Math.PI * shape.radius * shape.radius
    is Rectangle -> shape.width * shape.height
    is Triangle -> 0.5 * shape.base * shape.height
}

fun describeShape(shape: Shape): String = when (shape) {
    is Circle -> "circle"
    is Rectangle -> "rectangle"
    is Triangle -> "triangle"
}

/** A Kotlin `enum class` -> a real Scala 3 `enum` (`values`/`valueOf`/`fromOrdinal`/`.ordinal`). */
enum class Direction { NORTH, SOUTH, EAST, WEST }

fun opposite(d: Direction): Direction = when (d) {
    Direction.NORTH -> Direction.SOUTH
    Direction.SOUTH -> Direction.NORTH
    Direction.EAST -> Direction.WEST
    Direction.WEST -> Direction.EAST
}
