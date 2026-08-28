package com.example.showcase

/**
 * A `sealed interface` hierarchy with three case-class children. Kettle emits the whole hierarchy as a
 * real Scala 3 `sealed trait` with `case class` implementations, so `match` on a [Shape] from Scala is
 * exhaustiveness-checked by the Scala 3 compiler itself — no `case _ =>` catch-all needed, exactly as if
 * this had been designed as a native Scala ADT.
 */
sealed interface Shape

data class Circle(val radius: Double) : Shape

data class Rectangle(val width: Double, val height: Double) : Shape

data class Triangle(val base: Double, val height: Double) : Shape

/** A top-level function that pattern-matches the hierarchy from the Kotlin side. */
fun area(shape: Shape): Double =
    when (shape) {
        is Circle -> Math.PI * shape.radius * shape.radius
        is Rectangle -> shape.width * shape.height
        is Triangle -> 0.5 * shape.base * shape.height
    }

fun describeShape(shape: Shape): String =
    when (shape) {
        is Circle -> "circle(r=${shape.radius})"
        is Rectangle -> "rectangle(${shape.width}x${shape.height})"
        is Triangle -> "triangle(base=${shape.base}, height=${shape.height})"
    }
