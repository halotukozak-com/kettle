package kettle.consumer.ctors

object CtorTailFullArity:
  def run: String =
    new kettle.sample.Tail(1, false, "x", 1.0).render()
