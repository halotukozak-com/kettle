package kettle.sample

@JvmInline
value class Meters(val v: Double) {
    fun Int.scaleBy(x: Int): Double = v * this * x
}
