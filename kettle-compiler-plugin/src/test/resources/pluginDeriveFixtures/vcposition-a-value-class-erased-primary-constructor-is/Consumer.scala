package kettle.consumer.vcctor

object Consumer {
  def newBox: Double = new kettle.sample.Box(5.0).m
  def applyPointy: Double = kettle.sample.Pointy(4.0).m
  def copyPointy: Double = kettle.sample.Pointy(4.0).copy(m = 6.0).m
  def run: String = List(newBox.toString, applyPointy.toString, copyPointy.toString).mkString("|")
}
