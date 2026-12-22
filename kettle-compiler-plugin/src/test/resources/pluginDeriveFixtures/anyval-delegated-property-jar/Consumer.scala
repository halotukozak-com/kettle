package kettle.consumer.vclazy

import kettle.sample.Meters

object Consumer {
  def run: Double = {
    val m: Meters = new kettle.sample.Lazy().lm
    m.value
  }
}
