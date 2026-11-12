package kettle.consumer.vcmcontext

import kettle.sample.Meters

object Consumer {
  def run: String = {
    val m = Meters(2.0)
    given String = "p-"
    m.tag(5)
  }
}
