package kettle.consumer.aliases

import kettle.sample.{Alias, Box}

object AliasMirror {
  def run: Int = {
    val m = summon[scala.deriving.Mirror.ProductOf[Alias]]
    m.fromProduct(Tuple1(5)).asInstanceOf[Box].x
  }
}
