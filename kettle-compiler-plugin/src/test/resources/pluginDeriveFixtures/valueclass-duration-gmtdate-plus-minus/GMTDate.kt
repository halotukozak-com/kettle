package kettle.sample

import kotlin.time.Duration

class GMTDate(val timestamp: Long)

operator fun GMTDate.plus(duration: Duration): GMTDate = GMTDate(timestamp + duration.inWholeMilliseconds)

operator fun GMTDate.plus(duration: Long): GMTDate = GMTDate(timestamp + duration)

operator fun GMTDate.minus(duration: Duration): GMTDate = GMTDate(timestamp - duration.inWholeMilliseconds)

operator fun GMTDate.minus(duration: Long): GMTDate = GMTDate(timestamp - duration)
