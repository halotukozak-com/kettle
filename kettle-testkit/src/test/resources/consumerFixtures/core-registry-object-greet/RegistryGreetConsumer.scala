package kettle.consumer
import kettle.core.Registry
object RegistryGreetConsumer {
  def run(): String = Registry.greet()
}
