package kettle.consumer.vcprop
import kettle.sample.{makeBox, makePointy}

object Consumer {
  def readM: Double = makeBox(5.0).m
  def writeM: Double = {
    val b = makeBox(5.0)
    b.mutM = 9.0
    b.mutM
  }
  def readPointy: Double = makePointy(4.0).m
  def run: String = List(readM.toString, writeM.toString, readPointy.toString).mkString("|")
}
