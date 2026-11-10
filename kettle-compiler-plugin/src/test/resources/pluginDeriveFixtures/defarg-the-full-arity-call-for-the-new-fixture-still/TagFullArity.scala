package kettle.consumer.defaults

object TagFullArity {
  def run: String = kettle.sample.tag("a", "+", "z")
}
