package kettle.sample

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

val sharedClock: TimeSource.WithComparableMarks = TimeSource.Monotonic

class Pacer private constructor(
    private val label: String,
    private val summary: String,
) {
    constructor(
        label: String,
        clearWhenFinished: Boolean = false,
        window: Duration = 30.seconds,
        timeSource: TimeSource.WithComparableMarks = TimeSource.Monotonic,
    ) : this(label, "$clearWhenFinished:${window.inWholeSeconds}:${timeSource === TimeSource.Monotonic}")

    fun show(): String = "$label/$summary"
}
