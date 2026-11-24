package kettle.consumer.u17int

object Consumer {
  def run: Int = kettle.sample.addU(kotlin.text.toUInt("2")(), kotlin.text.toUInt("3")()).toString.toLong.toInt
}
