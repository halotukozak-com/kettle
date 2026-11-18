package kettle.consumer.extprop

import kettle.sample.*

object Consumer {
  def run: String = {
    val b = Box[Int](1)
    b.value = 5
    s"${b.value}"
  }
}
