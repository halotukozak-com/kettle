package kettle.sample

@JvmInline
value class Meters(val value: Double)

suspend fun Meters.timesBy(by: Int = 2): String = (value * by).toString()

suspend fun Meters.mixed(label: String, by: Int = 3): String = label + ":" + (value * by).toString()
