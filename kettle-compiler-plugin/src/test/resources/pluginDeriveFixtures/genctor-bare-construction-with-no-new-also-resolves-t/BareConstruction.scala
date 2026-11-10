package kettle.consumer.genericctor

import kettle.sample.{Box, Circle}

object BareConstruction {
  def run: Double = {
    val b = kettle.sample.Box(new Circle(1.0))
    b.value.radius
  }
}
