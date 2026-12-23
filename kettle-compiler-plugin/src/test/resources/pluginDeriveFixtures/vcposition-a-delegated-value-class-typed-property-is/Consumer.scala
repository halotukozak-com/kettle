package kettle.consumer.vclazy

object Consumer {
  def run: Double = new kettle.sample.Lazy().lm.value
}
