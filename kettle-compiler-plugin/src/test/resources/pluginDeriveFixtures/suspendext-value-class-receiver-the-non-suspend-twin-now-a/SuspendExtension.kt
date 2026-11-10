package kettle.sample

@JvmInline
value class Meters(val value: Double)

fun Meters.plusOne(): Double = value + 1.0

suspend fun Meters.plusOneSuspend(): Double = value + 1.0

fun sanity(x: Int): Int = x
