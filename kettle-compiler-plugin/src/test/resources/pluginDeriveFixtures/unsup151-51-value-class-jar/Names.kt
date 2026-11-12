package kettle.sample

@JvmInline
value class Meters(val v: Double)

fun `add meters`(m: Meters, n: Int): Double = m.v + n

fun `make meters`(d: Double): Meters = Meters(d)

fun Meters.`double it`(): Double = v * 2

class Holder {
    fun `scale it`(m: Meters): Double = m.v * 3
}
