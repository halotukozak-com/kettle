package kettle.sample

@JvmInline
value class Meters(val v: Double) {
    fun withDef(a: Int = 1, b: Int = 2): Int = v.toInt() * 100 + a * 10 + b
}
