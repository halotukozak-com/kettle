package kettle.sample

@JvmInline value class Meters(val v: Double)

fun stretch(m: Meters): Meters = Meters(m.v * 2.0)
fun raw(m: Meters): Double = m.v
fun boxNullable(m: Meters?): Meters? = m
fun inList(xs: List<Meters>): Int = xs.size
fun asAny(m: Meters): Any = m
