package kettle.consumer.ctors

object CtorFullArity:
  def run: Int =
    new kettle.sample.Sized(3, 4).area()
