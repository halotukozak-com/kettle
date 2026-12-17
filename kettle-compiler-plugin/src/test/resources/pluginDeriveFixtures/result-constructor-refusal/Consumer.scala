package kettle.consumer.resultctor

import kettle.sample.Holder

object Consumer {
  def run: String = Holder().member().toString
}
