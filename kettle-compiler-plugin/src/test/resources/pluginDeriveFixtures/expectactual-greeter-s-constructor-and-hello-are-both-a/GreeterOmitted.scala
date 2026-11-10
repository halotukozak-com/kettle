package kettle.consumer.kmpdefault

object GreeterOmitted:
  def run: String = new kettle.kmpdefault.Greeter().hello()
