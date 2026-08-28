package com.example.showcase

/**
 * A plain Kotlin data class. Kettle emits this as a real Scala 3 case class in TASTY — `equals`,
 * `hashCode`, `toString`, `copy`, and positional `unapply` (so `case Point(x, y) =>` works with real
 * binding on the Scala side) all come along "for free", exactly as if this had been written in Scala.
 *
 * The companion object below is a normal Kotlin companion — Kettle emits it as a real Scala 3 companion
 * object, so `Point.origin()` reads from Scala exactly like calling a companion method on a native case
 * class. This exact call ONCE crashed at runtime with `NoSuchMethodError` (a case class's companion only
 * got runtime-backed `apply`/`unapply` forwarders, never one for the Kotlin companion's own extra methods)
 * — building this very example is what found that gap, tracked and FIXED as FIDELITY-09 in
 * `.planning/REQUIREMENTS.md`. [defaultOrigin] below had its own sibling gap (FIDELITY-10, also fixed): no
 * Kotlin `val` property had a runtime forwarder at all.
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
