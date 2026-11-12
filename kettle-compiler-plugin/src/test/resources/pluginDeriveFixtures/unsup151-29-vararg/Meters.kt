package kettle.sample

@JvmInline
value class Meters(val v: Double) {
    fun withVar(vararg xs: Int): Int = v.toInt() + xs.sum()
}
