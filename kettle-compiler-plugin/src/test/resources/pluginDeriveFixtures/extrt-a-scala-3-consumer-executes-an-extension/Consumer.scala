package kettle.consumer.facade

import kettle.sample.joinWith

object JoinConsumer {
  def run: String = "a".joinWith("b", "-")
}
