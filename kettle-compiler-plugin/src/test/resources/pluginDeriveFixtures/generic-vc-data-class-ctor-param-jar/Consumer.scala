package kettle.consumer.gvcdatactor

import kettle.sample.{Box, Holder, box}
import scala.deriving.Mirror

object Consumer {
  def run: String = {
    val a = new Holder(box("a"))
    val b = Holder(box("b"))
    val c = b.copy(b = box("c"))
    val unapplied = c match { case Holder(x) => x.v }
    val product = c.productElement(0).asInstanceOf[Box[String]].v
    val rebuilt = summon[Mirror.ProductOf[Holder]].fromProduct(c)
    s"${a.b.v},${b._1.v},${c.b.v}|$unapplied|$product|${rebuilt == c}|${c.copy() == c}"
  }
}
