package kettle.consumer.functiontype

import kettle.sample.applyTwice

object ApplyTwiceConsumer {
  def run: Int = applyTwice(3, (x: Int) => x + 1)
}
