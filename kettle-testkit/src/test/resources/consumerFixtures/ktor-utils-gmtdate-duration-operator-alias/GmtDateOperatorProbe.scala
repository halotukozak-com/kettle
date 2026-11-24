package kettle.consumer.ktorutils

import io.ktor.util.date.{GMTDate, +, -, minus, plus}
import kotlin.time.{Duration, DurationUnit, toDuration}

object GmtDateOperatorProbe:
  def run: String =
    val start = GMTDate(java.lang.Long.valueOf(10000L))
    val seconds: Duration = 5L.toDuration(DurationUnit.SECONDS)
    List(
      (start + seconds).timestamp,
      (start - seconds).timestamp,
      (start + 5L).timestamp,
      plus(start)(seconds).timestamp,
      minus(start)(seconds).timestamp,
    ).mkString("|")
