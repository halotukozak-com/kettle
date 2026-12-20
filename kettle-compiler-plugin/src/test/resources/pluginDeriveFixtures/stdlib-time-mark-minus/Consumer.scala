package kettle.consumer.timemarkminus

import kettle.sample.{later, start, wholeSeconds}
import kotlin.time.ComparableTimeMark

object Consumer:
  def run: String =
    val first = start()
    val second = later(first, 3)
    val comparable: ComparableTimeMark = first
    s"${wholeSeconds(second - first)}|${wholeSeconds(second - comparable)}"
