package kettle.sample

import kotlin.time.Duration

fun fixedRate(periodMillis: Long, dispatchOnFirst: Boolean = true, timeMark: () -> String = { "now" }): String =
    "long:" + periodMillis + ":" + dispatchOnFirst + ":" + timeMark()

fun fixedRate(period: Duration, dispatchOnFirst: Boolean = true, timeMark: () -> String = { "now" }): String =
    "duration:" + period.inWholeMilliseconds + ":" + dispatchOnFirst + ":" + timeMark()
