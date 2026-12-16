package kettle.consumer.extprim

import kettle.sample.isA

object Consumer {
  def run: Boolean = 7.isA[Integer]()
}
