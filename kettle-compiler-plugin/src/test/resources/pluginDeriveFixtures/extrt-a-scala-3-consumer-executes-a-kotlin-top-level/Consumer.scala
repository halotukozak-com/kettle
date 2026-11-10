package kettle.consumer.facade

import kettle.sample.greet

object TopLevelConsumer {
  def run: String = greet("world")
}
