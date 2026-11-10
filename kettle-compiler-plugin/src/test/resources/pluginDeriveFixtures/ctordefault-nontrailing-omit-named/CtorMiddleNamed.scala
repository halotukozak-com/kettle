package kettle.consumer.ctors

object CtorMiddleNamed:
  def run: Int =
    new kettle.sample.Middle(a = 1, c = 3).total()
