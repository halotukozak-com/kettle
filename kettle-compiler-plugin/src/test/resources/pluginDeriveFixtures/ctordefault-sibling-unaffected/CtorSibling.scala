package kettle.consumer.ctors

object CtorSibling:
  def run: String =
    new kettle.sample.Sibling("x").read()
