package kettle.consumer.u17byte

object Consumer {
  def run: Int = kettle.sample.byteU(7.toByte).toInt
}
