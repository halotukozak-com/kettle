package kettle.consumer

object C {
  def narrow(x: kettle.sample.Inv[Any]): kettle.sample.Inv[String] = x
}
