package kettle.anyvalstepsnull

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

interface Named

@JvmInline
value class Steps(val n: Int) : Named

@JvmInline
value class Meters(val v: Double) {
    fun orNone(other: Steps?): Steps? = if (other == null) null else Steps(other.n + v.toInt())

    fun maybe(): Steps? = Steps(v.toInt())

    val tag: Steps? get() = Steps(v.toInt() * 10)

    fun wait(by: Duration?): Duration? = by?.plus(1.seconds)

    fun waited(): Duration? = 3.seconds
}

class Plain {
    fun orNone(other: Steps?): Steps? = if (other == null) null else Steps(other.n + 1)
}
