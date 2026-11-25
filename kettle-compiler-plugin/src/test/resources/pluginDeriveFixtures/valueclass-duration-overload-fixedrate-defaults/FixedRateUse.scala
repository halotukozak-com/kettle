package kettle.consumer.fixedratelong

import kettle.sample.fixedRate
import kotlin.time.{DurationUnit, toDuration}

object FixedRateUse:
  def run: String =
    val period = 2L.toDuration(DurationUnit.SECONDS)
    List(
      fixedRate(5L),
      fixedRate(5L, false),
      fixedRate(5L, false, () => "mark"),
      fixedRate(period),
      fixedRate(period, false),
      fixedRate(period, false, () => "mark"),
    ).mkString("|")
