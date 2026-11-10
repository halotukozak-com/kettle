package kettle.consumer.facade

import kettle.sample.greet

object WrongArgConsumer {
  def run: String = greet(42)
}
