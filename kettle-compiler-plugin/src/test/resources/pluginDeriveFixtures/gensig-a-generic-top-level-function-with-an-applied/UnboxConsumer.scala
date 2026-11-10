package kettle.consumer.generics

import kettle.sample.unboxOrDefault

object UnboxConsumer {
  def run: String = unboxOrDefault(new kettle.sample.Box[String]("x"), "y")
}
