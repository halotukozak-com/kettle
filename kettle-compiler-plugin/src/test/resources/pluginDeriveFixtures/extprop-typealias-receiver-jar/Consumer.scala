package kettle.consumer.extprop

import java.util.concurrent.atomic.AtomicReference
import kettle.sample.*

object Consumer {
  def run: String = {
    val ref = new AtomicReference[Int](1)
    val before = ref.value
    ref.value = 7
    s"$before|${ref.value}"
  }
}
