package kettle.consumer.u17long

object Consumer {
  def run: Long = kettle.sample.wideU(2L, 3L)
}
