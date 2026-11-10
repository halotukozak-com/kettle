package kettle.consumer.defaults

object MultiDropPositional {
  def run: String = kettle.sample.multi(1, "x", 9L)
}
