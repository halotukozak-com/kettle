package kettle.consumer.facade

import kettle.sample.doubled

object ExtConsumer {
  def run: String = 21.doubled().toString
}
