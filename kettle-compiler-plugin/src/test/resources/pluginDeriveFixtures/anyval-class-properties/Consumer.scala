package kettle.consumer.anyvalprops

import kettle.anyvalprops.*

object Consumer:
  def run: String =
    val b = Box(Meters(5.0))
    b.mutM = Meters(9.0)
    val p = Pointy(Meters(4.0))
    List(
      b.m.value.toString,
      b.mutM.value.toString,
      b.plainCount.toString,
      p.m.value.toString,
      p.copy(m = Meters(1.5)).m.value.toString,
      Lane.WIDE.w.value.toString,
      makeBox(3.0).m.value.toString,
      makePointy(2.0).m.value.toString
    ).mkString("|")
