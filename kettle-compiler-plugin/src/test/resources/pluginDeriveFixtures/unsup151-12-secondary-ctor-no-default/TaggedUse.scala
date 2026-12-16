package kettle.consumer.ctors

object TaggedUse:
  def run: String = List(new kettle.sample.Tagged("a").render(), new kettle.sample.Tagged("b", 2).render()).mkString("|")
