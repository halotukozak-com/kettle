package kettle.consumer.defaults

object MultiTailTrailingOnly {
  def run: String = kettle.sample.multiTail(1, false, "x")
}
