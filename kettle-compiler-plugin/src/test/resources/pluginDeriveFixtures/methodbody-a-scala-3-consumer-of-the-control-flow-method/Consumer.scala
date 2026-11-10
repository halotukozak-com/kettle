package kettle.consumer.body

import kettle.sample.*

object CalcConsumer {
  def run: String = {
    val c = new kettle.sample.Calc
    c.classify(5) + "|" + c.classify(0) + "|" + c.classify(-3)
  }
}
