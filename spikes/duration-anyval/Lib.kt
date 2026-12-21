package lib
import kotlin.time.Duration

fun twice(d: Duration): Duration = d * 2
fun total(ds: List<Duration>): Duration = ds.fold(Duration.ZERO) { a, b -> a + b }
fun doubled(ds: List<Duration>): List<Duration> = ds.map { it * 2 }
fun millisOf(d: Duration): Long = d.inWholeMilliseconds
fun mk(s: Int): Duration = Duration.parse("PT${s}S")
