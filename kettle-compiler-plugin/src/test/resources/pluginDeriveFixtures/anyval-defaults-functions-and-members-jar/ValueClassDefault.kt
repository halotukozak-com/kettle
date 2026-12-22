package kettle.sample

@JvmInline
value class Meters(val value: Double)

fun scaled(m: Meters, by: Double = 2.0): Meters = Meters(m.value * by)

fun mix(a: Int = 1, m: Meters, b: Int = 3): String = "$a/${m.value}/$b"

fun fromDefault(m: Meters = Meters(1.5), k: Int): Double = m.value * k

class Scaler(val k: Double) {
    fun scale(m: Meters, by: Double = 2.0): Meters = Meters(m.value * by * k)
}
