package kettle.consumer.ctors

object CtorMultiDropPositional:
  def run: String =
    new kettle.sample.Multi(1, "x", 9L).render()
