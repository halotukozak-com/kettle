package kettle.consumer.durationtwin

import kettle.sample.{runIt, waitFor}
import kotlin.time.{DurationUnit, toDuration}

object TwinUse:
  def run: String =
    val ms = 1500L.toDuration(DurationUnit.MILLISECONDS)
    List(
      runIt(() => "a"),
      runIt(ms, () => "b"),
      runIt(7L, () => "c"),
      waitFor("w"),
      waitFor("w", ms),
      waitFor("w", 9L),
    ).mkString("|")
