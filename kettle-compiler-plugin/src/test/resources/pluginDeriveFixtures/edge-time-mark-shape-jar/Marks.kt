package kettle.sample

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

interface Mark {
    fun elapsedNow(): Duration

    operator fun plus(duration: Duration): Mark = Shifted(this, duration)

    operator fun minus(duration: Duration): Mark = plus(-duration)

    fun hasPassedNow(): Boolean = !elapsedNow().isNegative()

    fun hasNotPassedNow(): Boolean = elapsedNow().isNegative()
}

private class Shifted(private val origin: Mark, private val shift: Duration) : Mark {
    override fun elapsedNow(): Duration = origin.elapsedNow() - shift
}

class FixedMark(private val millis: Long) : Mark {
    override fun elapsedNow(): Duration = millis.milliseconds
}

fun millis(n: Long): Duration = n.milliseconds

fun drive(mark: Mark): String =
    listOf(mark.elapsedNow(), (mark + millis(100)).elapsedNow(), (mark - millis(100)).elapsedNow(), mark.hasPassedNow(), (mark + millis(500)).hasNotPassedNow())
        .joinToString(",")
