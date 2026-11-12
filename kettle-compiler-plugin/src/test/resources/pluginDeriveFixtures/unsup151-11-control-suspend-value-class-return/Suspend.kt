package kettle.sample

@JvmInline
value class Meters(val value: Double)

suspend fun fresh(): Meters = Meters(1.0)

suspend fun otherReturnFixtureFunction(): Int = 1
