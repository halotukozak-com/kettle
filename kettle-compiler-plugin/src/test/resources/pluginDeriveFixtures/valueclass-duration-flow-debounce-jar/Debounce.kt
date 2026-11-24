package kettle.sample

import kotlin.time.Duration

class Flow<T>(val label: String)

fun <T> Flow<T>.debounce(timeoutMillis: Long): String = "long:" + label + ":" + timeoutMillis

fun <T> Flow<T>.debounce(timeout: Duration): String = "duration:" + label + ":" + timeout.inWholeMilliseconds

fun <T> Flow<T>.debounce(timeoutMillis: (T) -> Long): String = "selector:" + label


@JvmName("debounceDuration")
fun <T> Flow<T>.debounce(timeout: (T) -> Duration): String = "durationSelector:" + label
