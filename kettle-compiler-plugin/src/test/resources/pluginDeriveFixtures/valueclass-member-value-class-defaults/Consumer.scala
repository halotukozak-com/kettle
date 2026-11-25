package kettle.consumer.vcmembervcdefaults

import kettle.sample.Meters
import kotlin.time.{DurationUnit, toDuration}

object Consumer:
  def run: String =
    val m = Meters(2.0)
    val ms = 1500L.toDuration(DurationUnit.MILLISECONDS)
    List(
      m.plus(Meters(3.0)),
      m.plus(Meters(3.0), "x"),
      m.scaled().toString,
      m.scaled(3).toString,
      m.shifted().toString,
      m.shifted(Meters(0.5)).toString,
      m.shifted(Meters(0.5), 4).toString,
      m.paced(ms),
      m.paced(ms, ms),
    ).mkString("|")
