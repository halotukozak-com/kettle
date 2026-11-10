package kettle.sample

@JvmInline value class Meters(val v: Double)

fun boxNullable(m: Meters?): Meters? = m
fun sanityN(x: Int): Int = x
