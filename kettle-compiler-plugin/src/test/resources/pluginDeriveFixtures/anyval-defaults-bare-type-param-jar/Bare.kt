package kettle.sample

@JvmInline
value class Meters(val value: Double)

fun <T> asT(m: Meters, by: Int = 1): T = (m.value * by) as T

fun otherBareFixtureFunction(): Int = 1
