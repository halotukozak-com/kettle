package kettle.consumer.durationdirect

import kettle.sample.{elapsed, mix, scaled, total, twice}
import kotlin.time.{DurationUnit, toDuration}

object DirectUse:
  def run: String =
    val ms = 1500L.toDuration(DurationUnit.MILLISECONDS)
    List(
      elapsed().toString,
      twice(ms).toString,
      mix(7L, ms, true, ms).toString,
      mix(7L, ms, false, ms).toString,
      total(ms, ms).toString,
      total(ms, null).toString,
      scaled(ms)(4).toString,
    ).mkString("|")
