package kettle.consumer.defaults
import kettle.sample.greet

object OneDefaultOmitted {
  def run: String = greet("bob")
}
