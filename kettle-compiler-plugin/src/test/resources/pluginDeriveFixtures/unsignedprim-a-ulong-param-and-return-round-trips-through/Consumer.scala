package kettle.consumer.u17long

object Consumer {
  def run: Long = kettle.sample.wideU(kotlin.text.toULong("2")(), kotlin.text.toULong("3")()).toString.toLong
}
