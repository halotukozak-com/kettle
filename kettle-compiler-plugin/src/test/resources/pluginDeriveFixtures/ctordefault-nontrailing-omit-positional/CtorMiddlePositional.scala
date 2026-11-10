package kettle.consumer.ctors

object CtorMiddlePositional:
  def run: Int =
    new kettle.sample.Middle(1, 3).total()
