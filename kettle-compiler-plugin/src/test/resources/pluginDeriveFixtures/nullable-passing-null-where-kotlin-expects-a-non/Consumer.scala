package kettle.consumer.nullable

import kettle.sample.greetNonNull

object NullNonNullConsumer {
  def run: String = greetNonNull(null)
}
