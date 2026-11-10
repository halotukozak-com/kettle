package kettle.consumer.ctx

import kettle.sample.{Logger, greet}

object MissingGivenConsumer {
  def run: String = {
    greet("bob")
  }
}
