package com.example.showcase

/**
 * A plain Kotlin data class. Kettle emits this as a real Scala 3 case class in TASTY — `equals`,
 * `hashCode`, `toString`, `copy`, and positional `unapply` (so `case Point(x, y) =>` works with real
 * binding on the Scala side) all come along "for free", exactly as if this had been written in Scala.
 *
 * The companion object below is a normal Kotlin companion, and Kettle's TASTY model DOES include
 * `origin()` as a real member of the Scala 3 companion (typechecks fine from Scala). Calling it from
 * Scala currently crashes at runtime with `NoSuchMethodError`, though: a case class's companion only gets
 * runtime-backed `apply`/`unapply` forwarders today, not forwarders for the Kotlin companion's own extra
 * methods — tracked as FIDELITY-09 in `.planning/REQUIREMENTS.md`, discovered building this very example.
 * `origin()` is still used below (from Kotlin) to define [defaultOrigin] -- which, in turn, has its OWN
 * runtime gap: no Kotlin `val` property (top-level or otherwise) has a runtime forwarder at all today,
 * tracked as FIDELITY-10. The Scala consumer calls neither.
 */
data class Point(val x: Int, val y: Int) {
    companion object {
        fun origin(): Point = Point(0, 0)
    }
}

/** An extension function on [Point] — Kettle marks this with the TASTY EXTENSION flag, so Scala 3 can
 * call it with ordinary dot-syntax (`p.manhattanDistanceTo(other)`) as if it were a native extension
 * method, not a static-looking helper.
 */
fun Point.manhattanDistanceTo(other: Point): Int =
    kotlin.math.abs(x - other.x) + kotlin.math.abs(y - other.y)

/** A top-level property. Kettle exposes this to Scala through its module-forwarder facade. */
val defaultOrigin: Point = Point.origin()

/** A top-level function, exposed the same way as [defaultOrigin]. */
fun describePoint(p: Point): String = "Point(${p.x}, ${p.y})"
