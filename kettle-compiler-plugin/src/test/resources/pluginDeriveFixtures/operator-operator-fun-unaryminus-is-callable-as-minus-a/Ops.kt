package kettle.sample

// x/y are deliberately private (not Scala-callable Kotlin properties,
// orthogonal to this test) -- `show()` is the one Scala-callable surface,
// keeping this fixture focused on operator overloading alone.
class Vec(private val x: Int, private val y: Int) {
    fun show(): String = x.toString() + "," + y.toString()
    operator fun plus(other: Vec): Vec = Vec(x + other.x, y + other.y)
    operator fun minus(other: Vec): Vec = Vec(x - other.x, y - other.y)
    operator fun times(k: Int): Vec = Vec(x * k, y * k)
    operator fun unaryPlus(): Vec = Vec(x, y)
    operator fun unaryMinus(): Vec = Vec(-x, -y)
}

class Flag(private val on: Boolean) {
    operator fun not(): Boolean = !on
}

class Slots {
    private val backing = HashMap<Int, Int>()
    operator fun get(i: Int): Int = backing[i] ?: -1
    operator fun set(i: Int, v: Int) { backing[i] = v }
}

class Grid(private val base: Int) {
    operator fun get(i: Int): Int = base + i * 10
}

class Adder(private val base: Int) {
    operator fun invoke(x: Int): Int = base + x
}

// A plain, non-operator method coincidentally named `get` -- the negative/regression control:
// no `apply` alias should be synthesized for it.
class PlainGetter(private val base: Int) {
    fun get(i: Int): Int = base + i * 10
}
