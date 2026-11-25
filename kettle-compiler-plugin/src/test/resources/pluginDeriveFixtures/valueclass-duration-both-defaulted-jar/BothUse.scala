package kettle.consumer.durationbothdefaulted

import kettle.sample.{runIt, sanity}
import kotlin.time.{DurationUnit, toDuration}

object BothUse:
  def run: String =
    val ms = 1500L.toDuration(DurationUnit.MILLISECONDS)
    List(
      runIt(ms, () => "b"),
      runIt(7L, () => "c"),
      sanity(1).toString,
    ).mkString("|")
