package kettle.consumer.defaults

object MultiDropNamed {
  def run: String = kettle.sample.multi(a = 1, c = "x", e = 9L)
}
