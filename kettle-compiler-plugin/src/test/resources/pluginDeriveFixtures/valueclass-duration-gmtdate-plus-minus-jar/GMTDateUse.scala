package kettle.consumer.gmtdateplus

import kettle.sample.{GMTDate, minus, plus}
import kotlin.time.{DurationUnit, toDuration}

object GMTDateUse:
  def run: String =
    val start = new GMTDate(10_000L)
    val seconds = 5L.toDuration(DurationUnit.SECONDS)
    List(
      plus(start)(seconds).timestamp,
      plus(start)(5L).timestamp,
      minus(start)(seconds).timestamp,
      minus(start)(5L).timestamp,
    ).mkString("|")
