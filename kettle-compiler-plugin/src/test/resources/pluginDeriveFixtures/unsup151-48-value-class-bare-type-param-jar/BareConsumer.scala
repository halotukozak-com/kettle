package kettle.consumer.vcbare

import kettle.sample.Meters
import kettle.sample.bareT
import kettle.sample.bareTInt
import kettle.sample.bareTMeters
import kettle.sample.boundT

object BareConsumer {
  def run: String = {
    val s: String = bareT[String](1.5)
    val i: Int = bareTInt[Int](2.0)
    val m: Meters = bareTMeters[Meters](3.0)
    val b: Double = boundT(4.0)
    List(s, i, m.value, b).mkString("|")
  }
}
