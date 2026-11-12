package kettle.sample

@JvmInline
value class Meters(val value: Double)

suspend fun addMeter(m: Meters): Meters = Meters(m.value + 1.0)

suspend fun otherValueClassFixtureFunction(): Int = 1
