package kettle.anyvalctx

@JvmInline
value class Meters(val v: Double) {
    context(factor: Meters)
    fun times(): Meters = Meters(this.v * factor.v)

    fun addAll(vararg xs: Int): Double = this.v + xs.sum()

    context(factor: Meters)
    fun timesPlus(other: Meters): Double = this.v * factor.v + other.v
}

context(scale: Meters)
fun scaled(x: Double): Double = x * scale.v

context(scale: Meters)
fun widen(m: Meters): Meters = Meters(m.v * scale.v)

class Painter(val name: String) {
    context(unit: Meters)
    fun paint(x: Double): String = name + (x * unit.v)
}
