package kettle.consumer.generics

object WidenConsumer {
  def run: kettle.sample.Box[Any] = {
    val s: kettle.sample.Box[String] = new kettle.sample.Box[String]("v")
    val a: kettle.sample.Box[Any] = s
    a
  }
}
