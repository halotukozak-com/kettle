package kettle.consumer.genericctor

import kettle.sample.{Box, Circle}

object ExplicitTypeArg {
  def run: Double = {
    val b: Box[Circle] = new Box[Circle](new Circle(1.0))
    b.value.radius
  }
}
