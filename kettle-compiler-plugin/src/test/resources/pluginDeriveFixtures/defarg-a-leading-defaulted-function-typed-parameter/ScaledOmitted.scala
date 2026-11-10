package kettle.consumer.defaults

object ScaledOmitted {
  def run: Int = kettle.sample.scaled(4)
}
