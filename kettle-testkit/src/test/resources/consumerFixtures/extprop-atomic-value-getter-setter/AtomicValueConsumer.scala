package kettle.consumer.extprop

import arrow.atomic.*
import java.util.concurrent.atomic.AtomicReference

object AtomicValueConsumer {
  def run(): String = {
    val atomic = new AtomicReference[Int](1)
    val before = atomic.value
    atomic.value = 7
    before.toString + "|" + atomic.value.toString
  }
}
