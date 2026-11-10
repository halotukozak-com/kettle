package kettle.consumer.genericctor

import kettle.sample.{Box, Circle}

object InferredWithNew {
  def run: Double = {
    val b = new Box(new Circle(1.0))
    b.value.radius
  }
}
