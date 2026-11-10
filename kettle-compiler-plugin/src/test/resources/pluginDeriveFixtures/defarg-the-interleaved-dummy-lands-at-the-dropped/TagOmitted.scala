package kettle.consumer.defaults

object TagOmitted {
  def run: String = kettle.sample.tag("a", "z")
}
