package kettle.consumer.vcmext

import kettle.sample.Meters

object Consumer {
  def run: String = {
    val m = Meters(2.0)
    m.scaleBy(3)(4).toString
  }
}
