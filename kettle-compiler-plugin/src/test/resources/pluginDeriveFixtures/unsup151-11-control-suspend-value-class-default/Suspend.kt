package kettle.sample

@JvmInline
value class Meters(val value: Double)

suspend fun scaled(m: Meters, by: Int = 2): String = (m.value * by).toString()

suspend fun otherDefaultFixtureFunction(): Int = 1
