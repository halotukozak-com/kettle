package kettle.consumer.generics

object NarrowConsumer {
  def run: kettle.sample.Box[String] = {
    val a: kettle.sample.Box[Any] = new kettle.sample.Box[Any]("v")
    val s: kettle.sample.Box[String] = a
    s
  }
}
