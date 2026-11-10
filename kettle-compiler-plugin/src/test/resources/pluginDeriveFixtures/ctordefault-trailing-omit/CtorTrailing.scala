package kettle.consumer.ctors

object CtorTrailing:
  def run: Int =
    new kettle.sample.Sized(3).area()
