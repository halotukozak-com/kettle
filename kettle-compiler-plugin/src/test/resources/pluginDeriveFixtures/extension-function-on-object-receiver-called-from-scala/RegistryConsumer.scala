package kettle.consumer.registry

import kettle.sample.{Registry, describe, listOf}

object RegistryConsumer:
  def run: String = s"${Registry.describe("!")}:${Registry.listOf("a", "b").size()}"
