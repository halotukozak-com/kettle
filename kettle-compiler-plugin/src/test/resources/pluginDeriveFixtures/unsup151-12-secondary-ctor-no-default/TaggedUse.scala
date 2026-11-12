package kettle.consumer.ctors

object TaggedUse:
  def run: String = new kettle.sample.Tagged("a").render()
