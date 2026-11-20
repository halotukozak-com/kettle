package kettle.consumer.registry

import kettle.sample.{Registry, answer}

object RegistryConsumer:
  def run: String = s"${Registry.label}:${answer()}"
