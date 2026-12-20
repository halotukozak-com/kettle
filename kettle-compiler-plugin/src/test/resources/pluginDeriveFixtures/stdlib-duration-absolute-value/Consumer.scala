package kettle.consumer.durationabsolute

import kettle.sample.{secs, wholeSeconds}
import kotlin.time.Duration

object Consumer:
  def run: String =
    val negative: Duration = secs(-5)
    val absolute: Duration = negative.absoluteValue
    s"${wholeSeconds(absolute)}|${wholeSeconds(secs(3).absoluteValue)}"
