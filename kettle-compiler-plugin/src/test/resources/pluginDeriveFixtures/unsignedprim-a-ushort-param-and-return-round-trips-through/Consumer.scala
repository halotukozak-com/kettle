package kettle.consumer.u17short

object Consumer {
  def run: Int = kettle.sample.shortU(9.toShort).toInt
}
