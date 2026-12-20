package kettle.sample

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

fun start(): TimeSource.Monotonic.ValueTimeMark = TimeSource.Monotonic.markNow()

fun later(mark: TimeSource.Monotonic.ValueTimeMark, secs: Int): TimeSource.Monotonic.ValueTimeMark = mark + secs.seconds

fun wholeSeconds(duration: Duration): Long = duration.inWholeSeconds
