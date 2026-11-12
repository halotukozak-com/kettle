package kettle.sample

@JvmInline
value class Meters(val value: Double)

fun Meters.plusOne(): Double = value + 1.0

suspend fun Meters.plusOneSuspend(): Double = value + 1.0

suspend fun Meters.plusSuspend(extra: Int): Double = value + extra

fun sanity(x: Int): Int = x
