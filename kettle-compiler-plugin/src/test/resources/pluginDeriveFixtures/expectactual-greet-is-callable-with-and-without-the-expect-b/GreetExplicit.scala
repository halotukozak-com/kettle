package kettle.consumer.kmpdefault
import kettle.kmpdefault.greet

object GreetExplicit:
  def run: String = greet("bob")
