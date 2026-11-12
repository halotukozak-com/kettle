package kettle.sample

@JvmInline
value class Meters(val value: Double)

suspend fun maybe(id: Int): Meters? = if (id > 0) Meters(id.toDouble()) else null
