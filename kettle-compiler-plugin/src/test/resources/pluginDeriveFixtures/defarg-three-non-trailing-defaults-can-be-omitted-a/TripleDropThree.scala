package kettle.consumer.defaults

object TripleDropThree {
  def run: String = kettle.sample.triple(a = 1, c = "x", e = 2L, g = 3.toShort)
}
