package kettle.skew

/** An `@JvmInline value class` over `Int`, plus top-level functions mint/read it. */
@JvmInline
value class Meters(val raw: Int)

fun meters(n: Int): Meters = Meters(n)

fun metersRaw(m: Meters): Int = m.raw
