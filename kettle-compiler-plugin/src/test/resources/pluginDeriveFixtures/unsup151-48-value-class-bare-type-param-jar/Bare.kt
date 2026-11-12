package kettle.sample

@JvmInline
value class Meters(val value: Double)

@Suppress("UNCHECKED_CAST")
fun <T> bareT(m: Meters): T = m.value.toString() as T

@Suppress("UNCHECKED_CAST")
fun <T> bareTInt(m: Meters): T = m.value.toInt() as T

@Suppress("UNCHECKED_CAST")
fun <T> bareTMeters(m: Meters): T = Meters(m.value * 2.0) as T

fun <T : Meters> boundT(m: T): T = m
