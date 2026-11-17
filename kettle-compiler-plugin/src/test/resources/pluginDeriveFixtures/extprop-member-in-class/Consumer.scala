package kettle.consumer.extprop

import kettle.sample.*

object Consumer {
  def run: String = {
    val h = Holder(10)
    import h.*
    5.plusBase.toString
  }
}
