package kettle.consumer.timemark

import kettle.sample.{FixedMark, Mark, drive, millis}
import kotlin.time.Duration

final class ScalaMark(n: Long) extends Mark {
  def elapsedNow(): Duration = millis(n)
}

object Consumer {
  def run: String = List(
    drive(new FixedMark(200L)),
    drive(new ScalaMark(300L)),
    new ScalaMark(50L).plus(millis(80L)).hasPassedNow().toString,
    new ScalaMark(50L).minus(millis(80L)).hasPassedNow().toString
  ).mkString("|")
}
