package kettle.consumer.genericctor

import kettle.sample.{Pair, Tag, Circle}

object PairInference {
  def run: String = {
    val p = kettle.sample.Pair(new Tag("k"), new Circle(2.0))
    p.a.name + ":" + p.b.radius
  }
}
