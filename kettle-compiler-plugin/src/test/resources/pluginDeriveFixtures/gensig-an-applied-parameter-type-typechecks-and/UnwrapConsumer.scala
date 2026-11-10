package kettle.consumer.generics

object UnwrapConsumer {
  def run: String = new kettle.sample.Boxes().unwrap(new kettle.sample.Box[String]("hi"))
}
