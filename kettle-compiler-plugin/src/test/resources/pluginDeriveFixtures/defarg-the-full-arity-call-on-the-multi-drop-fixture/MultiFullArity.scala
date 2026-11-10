package kettle.consumer.defaults

object MultiFullArity {
  def run: String = kettle.sample.multi(1, false, "x", 1.0, 2L)
}
