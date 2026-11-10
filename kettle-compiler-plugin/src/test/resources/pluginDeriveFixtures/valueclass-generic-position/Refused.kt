package kettle.sample

@JvmInline value class Meters(val v: Double)

fun inList(xs: List<Meters>): Int = xs.size
fun unrelated(x: Int): Int = x + 1
