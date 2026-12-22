package kettle.anyvalnulltop

@JvmInline
value class Meters(val v: Double)

fun maybe(x: Double?): Meters? = if (x == null) null else Meters(x)

fun show(m: Meters?): String = m.toString()

fun keep(m: Meters?): Meters? = m

fun Meters?.bump(p: Int): Meters? = this?.let { Meters(it.v + p) }

fun Meters?.orDefault(p: Double): Meters = this ?: Meters(p)
