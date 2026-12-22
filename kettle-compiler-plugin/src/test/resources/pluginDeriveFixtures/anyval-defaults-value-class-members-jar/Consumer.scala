package kettle.consumer.vcmembervcdefaults

import kettle.sample.Meters

object Consumer:
  def run: String =
    val m = Meters(2.0)
    List(
      m.plus(Meters(3.0)),
      m.plus(Meters(3.0), "x"),
      m.scaled().toString,
      m.scaled(3).toString,
      m.shifted().toString,
      m.shifted(Meters(0.5)).toString,
      m.shifted(Meters(0.5), 4).toString
    ).mkString("|")
