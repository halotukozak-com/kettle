package kettle.sample

@JvmInline
value class Meters(val value: Double)

class Track {
    fun lengthPlusOne(m: Meters): Double = m.value + 1.0
    suspend fun lengthPlusOneSuspend(m: Meters): Double = m.value + 1.0
    suspend fun ok(): Int = 1
}
