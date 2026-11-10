package kettle.consumer.body

import kettle.sample.*

object BadCalcConsumer {
  def run: Int = (new kettle.sample.Calc).classify(5)
}
