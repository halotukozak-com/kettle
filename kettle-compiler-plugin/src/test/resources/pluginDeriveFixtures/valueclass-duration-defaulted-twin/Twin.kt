package kettle.sample

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

fun runIt(timeout: Duration = 10.seconds, block: () -> String): String =
    "duration:" + timeout.inWholeMilliseconds + ":" + block()

fun runIt(timeoutMillis: Long, block: () -> String): String = "long:" + timeoutMillis + ":" + block()

fun waitFor(label: String, timeout: Duration = 5.seconds): String = label + ":duration:" + timeout.inWholeMilliseconds

fun waitFor(label: String, timeoutMillis: Long): String = label + ":long:" + timeoutMillis
