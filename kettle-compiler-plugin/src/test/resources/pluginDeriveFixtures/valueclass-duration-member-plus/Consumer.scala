package kettle.consumer.durationplus

import kettle.sample.{secs, wholeSeconds}
import kotlin.time.Duration

object Consumer:
  def run: String =
    val a: Duration = secs(2)
    val b: Duration = secs(3)
    val sum: Duration = a + b
    val diff: Duration = b - a
    s"${wholeSeconds(sum)}|${wholeSeconds(diff)}|${a.compareTo(b) < 0}"
