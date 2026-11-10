package kettle.consumer

object C {
  def narrow(x: kettle.sample.Con[Any]): kettle.sample.Con[String] = x
}
