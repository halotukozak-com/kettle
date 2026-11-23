package kettle.sample

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

fun elapsed(): Duration = 3.seconds

fun twice(d: Duration): Duration = d * 2

fun mix(a: Long, d: Duration, flag: Boolean, b: Duration): Duration = if (flag) d + b else a.milliseconds

fun total(d: Duration, other: Duration?): Long = d.inWholeMilliseconds + (other?.inWholeMilliseconds ?: 0L)

fun Duration.scaled(factor: Int): Duration = this * factor
