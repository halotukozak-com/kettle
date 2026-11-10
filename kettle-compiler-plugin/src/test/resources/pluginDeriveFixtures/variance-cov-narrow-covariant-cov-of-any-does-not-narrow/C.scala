package kettle.consumer

object C {
  def narrow(x: kettle.sample.Cov[Any]): kettle.sample.Cov[String] = x
}
