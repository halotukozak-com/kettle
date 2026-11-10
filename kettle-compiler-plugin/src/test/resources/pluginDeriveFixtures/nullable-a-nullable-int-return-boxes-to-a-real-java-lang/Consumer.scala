package kettle.consumer.nullable

import kettle.sample.findEven

object BoxedReturnConsumer {
  def run: String = {
    val v: Any = findEven(4)
    v.getClass.getName
  }
}
