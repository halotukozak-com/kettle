package kettle.sample

@JvmInline
value class Meters(val value: Double)

suspend fun scaleMeters(m: Meters, by: Int = 2): Meters = Meters(m.value * by)
