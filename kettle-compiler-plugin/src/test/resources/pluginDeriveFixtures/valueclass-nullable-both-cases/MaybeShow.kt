package kettle.sample

@JvmInline value class Meters(val v: Double)

fun maybe(x: Double?): Meters? = if (x == null) null else Meters(x)
fun show(m: Meters?): String = m.toString()
