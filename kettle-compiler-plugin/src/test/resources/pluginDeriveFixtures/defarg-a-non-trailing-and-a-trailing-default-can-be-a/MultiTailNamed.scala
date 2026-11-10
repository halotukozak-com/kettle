package kettle.consumer.defaults

object MultiTailNamed {
  def run: String = kettle.sample.multiTail(a = 1, c = "x")
}
