package kettle.sample

@JvmInline
value class Meters(val v: Double) {
    suspend fun add(a: Int): Int = a + v.toInt()
}
