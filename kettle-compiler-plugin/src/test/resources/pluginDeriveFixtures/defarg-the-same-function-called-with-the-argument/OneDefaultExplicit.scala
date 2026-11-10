package kettle.consumer.defaults
import kettle.sample.greet

object OneDefaultExplicit {
  def run: String = greet("bob", "hi")
}
