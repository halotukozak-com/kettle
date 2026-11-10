package kettle.consumer.registry

import kettle.sample.Supported

object RegistryConsumer {
  def run: String = new Supported().twice(21).toString
}
