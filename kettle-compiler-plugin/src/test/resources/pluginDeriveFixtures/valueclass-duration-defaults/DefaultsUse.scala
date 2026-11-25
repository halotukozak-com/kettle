package kettle.consumer.durationdefaults

import kettle.sample.{Ticker, delayed, pace, stretched, tagged}
import kotlin.time.{DurationUnit, toDuration}

object DefaultsUse:
  def run: String =
    val ms = 1500L.toDuration(DurationUnit.MILLISECONDS)
    val ticker = new Ticker("t")
    List(
      pace(5L),
      pace(5L, false),
      pace(ms),
      pace(ms, false),
      delayed("a"),
      delayed("b", ms),
      delayed("c", ms, 3),
      stretched(ms).toString,
      stretched(ms, 3).toString,
      tagged(ms)(),
      tagged(ms)("x"),
      ticker.every(ms),
      ticker.every(ms, 5),
    ).mkString("|")
