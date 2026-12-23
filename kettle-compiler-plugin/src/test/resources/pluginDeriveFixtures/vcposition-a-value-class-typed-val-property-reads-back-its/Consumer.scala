package kettle.consumer.vcprop
import kettle.sample.{makeBox, makePointy, Meters}

object Consumer {
  def readM: Double = makeBox(5.0).m.value
  def writeM: Double = {
    val b = makeBox(5.0)
    b.mutM = Meters(9.0)
    b.mutM.value
  }
  def readPointy: Double = makePointy(4.0).m.value
  def run: String = List(readM.toString, writeM.toString, readPointy.toString).mkString("|")
}
