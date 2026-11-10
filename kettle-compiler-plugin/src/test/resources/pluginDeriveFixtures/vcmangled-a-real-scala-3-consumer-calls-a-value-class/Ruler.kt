package kettle.sample

@JvmInline value class Meters(val value: Double)

class Ruler {
    fun lengthPlusOne(x: Meters): Double = x.value + 1.0
    fun scaled(x: Meters, k: Int): Meters = Meters(x.value * k)
    fun plain(n: Int): Int = n + 1
}
