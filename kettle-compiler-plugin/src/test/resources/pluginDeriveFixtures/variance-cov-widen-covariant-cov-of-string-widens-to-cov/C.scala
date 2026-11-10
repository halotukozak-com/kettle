package kettle.consumer

object C {
  def widen(x: kettle.sample.Cov[String]): kettle.sample.Cov[Any] = x
}
