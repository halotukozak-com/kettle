package kettle.sample

import kotlin.time.Duration

fun millis(timeout: Duration): Long = timeout.inWholeMilliseconds

fun describe(label: String, timeout: Duration): String = "$label $timeout"
