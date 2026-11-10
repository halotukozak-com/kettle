package kettle.consumer.inner

object SiblingProbe {
  def run: String = new kettle.sample.Sibling("x").read()
}
