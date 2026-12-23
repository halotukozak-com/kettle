package kettle.consumer.vcctor

import kettle.sample.Meters

object Consumer {
  def newBox: Double = new kettle.sample.Box(Meters(5.0)).m.value
  def applyPointy: Double = kettle.sample.Pointy(Meters(4.0)).m.value
  def copyPointy: Double = kettle.sample.Pointy(Meters(4.0)).copy(m = Meters(6.0)).m.value
  def run: String = List(newBox.toString, applyPointy.toString, copyPointy.toString).mkString("|")
}
