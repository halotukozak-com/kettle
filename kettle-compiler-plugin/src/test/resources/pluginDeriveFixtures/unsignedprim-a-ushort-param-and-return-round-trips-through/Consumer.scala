package kettle.consumer.u17short

object Consumer {
  def run: Int = kettle.sample.shortU(kotlin.text.toUShort("9")()).toString.toLong.toInt
}
