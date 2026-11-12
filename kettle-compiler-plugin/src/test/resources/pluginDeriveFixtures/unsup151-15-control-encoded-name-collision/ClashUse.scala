package kettle.consumer.names

object ClashUse {
  def run: String = new kettle.sample.Clash().plain().toString
}
