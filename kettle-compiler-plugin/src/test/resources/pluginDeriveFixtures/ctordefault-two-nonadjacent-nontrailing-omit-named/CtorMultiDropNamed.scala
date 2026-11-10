package kettle.consumer.ctors

object CtorMultiDropNamed:
  def run: String =
    new kettle.sample.Multi(a = 1, c = "x", e = 9L).render()
