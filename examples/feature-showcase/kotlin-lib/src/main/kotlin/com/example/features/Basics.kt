package com.example.features

// Core Shapes table: class/interface + inheritance, top-level functions/properties, `object` singleton,
// companion `object`, extension functions -- the everyday shapes underneath everything else in this module.

/** A Kotlin `interface` -> a Scala 3 `trait`; a Kotlin `class ... : Interface` -> real inheritance. */
interface Greeter {
    fun greet(name: String): String
}

class EnglishGreeter : Greeter {
    override fun greet(name: String): String = "Hello, $name!"
}

class FormalGreeter(private val title: String) : Greeter {
    override fun greet(name: String): String = "Good day, $title $name."

    // An ordinary `object`/companion, distinct from the companion-FACTORY idiom (see Factory.kt) -- just a
    // real, ordinary companion member.
    companion object {
        fun default(): FormalGreeter = FormalGreeter("Mx.")
    }
}

/** A Kotlin top-level function/property -- no wrapper class exposed to the Scala caller. */
fun describePoint(p: Point): String = "Point(${p.x}, ${p.y})"

val defaultOrigin: Point = Point(0, 0)

/** A Kotlin extension function -> a real Scala 3 extension method, called with dot-syntax. */
fun Point.manhattanDistanceTo(other: Point): Int = Math.abs(x - other.x) + Math.abs(y - other.y)

/** A Kotlin extension property -> a Scala property on its receiver, read like a field. */
val Point.isOrigin: Boolean get() = x == 0 && y == 0

/** A plain Kotlin `object` singleton -> a Scala 3 `object`. */
object Registry {
    private val seen = mutableListOf<String>()

    fun describe(shape: Shape): String {
        val label = "registry: ${describeShape(shape)}"
        seen.add(label)
        return label
    }

    fun count(): Int = seen.size
}

/** A class-body `var` -- not just readable but genuinely WRITABLE from Scala (`c.value = 5` really mutates
 *  the underlying Kotlin instance). */
class Counter {
    var value: Int = 0

    fun increment(): Int {
        value += 1
        return value
    }
}
