package kettle.sample

@JvmInline
value class Meters(val v: Double) {
    context(p: String)
    fun tag(a: Int): String = p + v + a
}
