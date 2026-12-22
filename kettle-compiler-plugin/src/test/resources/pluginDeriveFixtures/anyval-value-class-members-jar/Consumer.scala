package kettle.consumer.anyvalself

import kettle.anyvalself.*

object Consumer:
  def run: String =
    val a = Meters(3)
    val b = Meters(4)
    List(
      a.plus(b).value.toString,
      (a + b).value.toString,
      a.times(5).value.toString,
      a.plusRaw(10).toString,
      a.isLong().toString,
      Meters(500).isLong().toString,
      a.feet().toString,
      a.doubled.value.toString,
      a.label,
      a.isZero.toString,
      Meters(0).isZero.toString,
      total(a, b).value.toString,
      a.toString
    ).mkString("|")
