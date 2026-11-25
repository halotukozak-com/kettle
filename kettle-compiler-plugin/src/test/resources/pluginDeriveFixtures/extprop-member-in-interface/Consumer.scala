package kettle.consumer.extprop

import kettle.sample.*

object Consumer {
  def run: String = {
    val r: Reader = FixedReader(3)
    import r.*
    4.withBase.toString
  }
}
