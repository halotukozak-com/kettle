package kettle.consumer.u17byte

object Consumer {
  def run: Int = kettle.sample.byteU(kotlin.text.toUByte("7")()).toString.toLong.toInt
}
