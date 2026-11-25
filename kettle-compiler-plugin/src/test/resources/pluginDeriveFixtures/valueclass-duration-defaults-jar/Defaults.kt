package kettle.sample

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

fun pace(periodMillis: Long, dampen: Boolean = true): String = "long:" + periodMillis + ":" + dampen

fun pace(period: Duration, dampen: Boolean = true): String = "duration:" + period.inWholeMilliseconds + ":" + dampen

fun delayed(label: String, period: Duration = 3.seconds, times: Int = 1): String =
    label + ":" + period.inWholeMilliseconds + ":" + times

fun stretched(base: Duration, factor: Int = 2): Duration = base * factor

fun Duration.tagged(prefix: String = "d"): String = prefix + inWholeMilliseconds

class Ticker(val name: String) {
    fun every(period: Duration, times: Int = 2): String = name + ":" + period.inWholeMilliseconds + "x" + times
}
