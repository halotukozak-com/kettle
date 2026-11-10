package kettle.consumer

object C {
  def widen(x: kettle.sample.Inv[String]): kettle.sample.Inv[Any] = x
}
