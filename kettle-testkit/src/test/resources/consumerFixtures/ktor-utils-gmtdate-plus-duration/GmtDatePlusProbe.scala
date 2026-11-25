package kettle.consumer.ktorutils

import io.ktor.util.date.{GMTDate, minus, plus}
import kotlin.time.{DurationUnit, toDuration}

object GmtDatePlusProbe:
  def run: String =
    val start = GMTDate(java.lang.Long.valueOf(10000L))
    val seconds = 5L.toDuration(DurationUnit.SECONDS)
    List(
      plus(start)(seconds).timestamp,
      plus(start)(5L).timestamp,
      minus(start)(seconds).timestamp,
      minus(start)(5L).timestamp,
    ).mkString("|")
