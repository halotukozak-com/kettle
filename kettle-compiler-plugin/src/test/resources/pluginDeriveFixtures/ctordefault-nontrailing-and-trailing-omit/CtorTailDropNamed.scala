package kettle.consumer.ctors

object CtorTailDropNamed:
  def run: String =
    new kettle.sample.Tail(a = 1, c = "x").render()
