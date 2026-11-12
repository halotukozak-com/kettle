package kettle.consumer.n51ctl

object ClashUse {
  def run: String = new kettle.sample.ClashVar().plain().toString
}
