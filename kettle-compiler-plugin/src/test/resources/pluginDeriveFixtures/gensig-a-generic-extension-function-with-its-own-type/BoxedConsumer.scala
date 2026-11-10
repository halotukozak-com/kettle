package kettle.consumer.generics

import kettle.sample.boxed

object BoxedConsumer {
  def run: String = new kettle.sample.Boxes().unwrap("hi".boxed())
}
