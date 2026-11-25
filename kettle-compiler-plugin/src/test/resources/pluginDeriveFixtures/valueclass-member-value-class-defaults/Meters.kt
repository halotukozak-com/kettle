package kettle.sample

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

@JvmInline
value class Meters(val v: Double) {
    fun plus(other: Meters, label: String = "m"): String = label + (v + other.v)

    fun scaled(by: Int = 2): Meters = Meters(v * by)

    fun shifted(by: Meters = Meters(1.0), times: Int = 1): Meters = Meters(v + by.v * times)

    fun paced(period: Duration, slack: Duration = 1.seconds): String =
        "" + v + "/" + period.inWholeMilliseconds + "+" + slack.inWholeMilliseconds
}
