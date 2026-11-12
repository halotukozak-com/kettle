package kettle.consumer.n51vcowner

import kettle.sample.Gauge

object Consumer {
  def run: String = Gauge(2.0).`scale it`(4).toString
}
