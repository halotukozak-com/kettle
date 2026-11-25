package kettle.sample

import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

suspend fun pace(periodMillis: Long, dampen: Boolean = true): String = "long:" + periodMillis + ":" + dampen

suspend fun pace(period: Duration, dampen: Boolean = true): String =
    "duration:" + period.inWholeMilliseconds + ":" + dampen

suspend fun delayed(label: String, period: Duration = 3.seconds, times: Int = 1): String =
    label + ":" + period.inWholeMilliseconds + ":" + times

suspend fun resumedLater(period: Duration, label: String = "later"): String = suspendCoroutine { continuation ->
    Thread { continuation.resume(label + ":" + period.inWholeMilliseconds) }.start()
}

suspend fun Duration.tagged(prefix: String = "d"): String = prefix + inWholeMilliseconds

class Sleeper(val name: String) {
    suspend fun nap(period: Duration, times: Int = 2): String = name + ":" + period.inWholeMilliseconds + "x" + times
}
