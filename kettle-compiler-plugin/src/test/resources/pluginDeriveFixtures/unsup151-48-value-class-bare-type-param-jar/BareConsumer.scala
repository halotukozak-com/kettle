package kettle.consumer.vcbare

import kettle.sample.Meters
import kettle.sample.bareT
import kettle.sample.bareTInt
import kettle.sample.bareTMeters
import kettle.sample.boundT

object BareConsumer {
  def run: String = {
    val s: String = bareT[String](Meters(1.5))
    val i: Int = bareTInt[Int](Meters(2.0))
    val m: Meters = bareTMeters[Meters](Meters(3.0))
    val b: Double = boundT(Meters(4.0)).value
    List(s, i, m.value, b).mkString("|")
  }
}
