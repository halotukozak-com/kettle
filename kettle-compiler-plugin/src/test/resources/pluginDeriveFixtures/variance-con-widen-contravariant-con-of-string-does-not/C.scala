package kettle.consumer

object C {
  def widen(x: kettle.sample.Con[String]): kettle.sample.Con[Any] = x
}
