package kettle.anyvalnullsuspend

@JvmInline
value class Meters(val v: Double)

suspend fun suspendPass(m: Meters?): Meters? = m

suspend fun suspendDefault(m: Meters? = null, extra: Int = 1): Meters? = m?.let { Meters(it.v + extra) }

suspend fun suspendDescribe(m: Meters? = null): String = m?.v?.toString() ?: "none"

fun withDefault(m: Meters? = null, extra: Int = 1): Meters? = m?.let { Meters(it.v + extra) }
