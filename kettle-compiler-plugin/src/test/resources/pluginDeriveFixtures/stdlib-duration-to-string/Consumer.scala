package kettle.consumer.durationtostring

import kettle.sample.secs
import kotlin.time.{Duration, DurationUnit}

object Consumer:
  def run: String =
    val d: Duration = secs(90)
    s"${d.toString}|${d.toString(DurationUnit.SECONDS)}|${d.toString(DurationUnit.MINUTES, 2)}"
