package kettle.sample

@JvmInline value class Meters(val v: Double)

fun asAny(m: Meters): Any = m
fun fromAny(a: Any): Double = (a as Meters).v
