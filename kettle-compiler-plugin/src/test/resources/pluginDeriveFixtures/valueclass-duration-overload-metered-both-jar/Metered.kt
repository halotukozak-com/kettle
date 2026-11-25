package kettle.sample

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class Source<A>(val label: String)

fun <A> Source<A>.metered(periodMillis: Long): String = "long:" + label + ":" + periodMillis

fun <A> Source<A>.metered(period: Duration): String = "duration:" + label + ":" + period.inWholeMilliseconds

fun twoSeconds(): Duration = 2.seconds
