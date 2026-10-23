package kettle.consumer
import kettle.core.Registry
object RegistrySizeConsumer {
  def run(): Int = Registry.size
}
