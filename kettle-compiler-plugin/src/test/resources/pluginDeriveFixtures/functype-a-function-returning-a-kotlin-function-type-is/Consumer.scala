package kettle.consumer.functiontype

import kettle.sample.makeAdder

object MakeAdderConsumer {
  def run: Int = {
    val adder = makeAdder(10)
    adder.invoke(5)
  }
}
