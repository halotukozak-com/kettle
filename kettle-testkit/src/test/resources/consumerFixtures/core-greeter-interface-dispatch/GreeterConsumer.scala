package kettle.consumer
import kettle.core.Greeter
import kettle.core.EnglishGreeter
object GreeterConsumer {
  def run(): String = {
    val g: Greeter = new EnglishGreeter("bob")
    g.greet()
  }
}
