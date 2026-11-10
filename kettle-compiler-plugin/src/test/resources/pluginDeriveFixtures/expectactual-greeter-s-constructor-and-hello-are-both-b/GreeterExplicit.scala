package kettle.consumer.kmpdefault

object GreeterExplicit:
  def run: String = new kettle.kmpdefault.Greeter("yo").hello("x")
