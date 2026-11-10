package kettle.consumer.defaults

object TripleDropTwo {
  def run: String = kettle.sample.triple(a = 1, b = false, c = "x", e = 2L, g = 3.toShort)
}
