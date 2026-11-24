package kettle.sample

@JvmInline value class Meters(val v: Double)

fun stretch(m: Meters): Meters = Meters(m.v * 2.0)
fun raw(m: Meters): Double = m.v
fun unrelated(x: Int): Int = x + 1
