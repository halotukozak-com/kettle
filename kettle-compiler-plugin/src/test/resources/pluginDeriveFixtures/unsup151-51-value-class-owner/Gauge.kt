package kettle.sample

@JvmInline
value class Gauge(val v: Double) {
    fun `scale it`(k: Int): Double = v * k
}
