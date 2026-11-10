package kettle.consumer.nullable

import kettle.sample.greetNullable

object NullArgConsumer {
  def run: String = greetNullable(null)
}
