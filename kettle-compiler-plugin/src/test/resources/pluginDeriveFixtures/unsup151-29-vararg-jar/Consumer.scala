package kettle.consumer.vcmvararg

import kettle.sample.Meters

object Consumer {
  def run: String = {
    val m = Meters(2.0)
    m.withVar(Array(1, 2, 3)).toString
  }
}
