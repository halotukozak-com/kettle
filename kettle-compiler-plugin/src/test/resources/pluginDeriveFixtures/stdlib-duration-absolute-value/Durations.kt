package kettle.sample

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

fun secs(n: Int): Duration = n.seconds

fun wholeSeconds(duration: Duration): Long = duration.inWholeSeconds
