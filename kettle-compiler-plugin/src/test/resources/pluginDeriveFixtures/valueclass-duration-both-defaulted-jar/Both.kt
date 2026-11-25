package kettle.sample

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

fun runIt(timeout: Duration = 10.seconds, block: () -> String): String =
    "duration:" + timeout.inWholeMilliseconds + ":" + block()

fun runIt(timeoutMillis: Long = 60_000L, block: () -> String): String = "long:" + timeoutMillis + ":" + block()

fun sanity(n: Int): Int = n + 1
