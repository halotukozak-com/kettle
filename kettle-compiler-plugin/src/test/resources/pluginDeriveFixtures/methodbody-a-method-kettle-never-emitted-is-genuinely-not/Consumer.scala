package kettle.consumer.body

import kettle.sample.*

object MissingMethodConsumer {
  def run: String = (new kettle.sample.Calc).classifyMissing(5)
}
