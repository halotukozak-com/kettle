package kettle.consumer.gvcdatadefault

import kettle.sample.{Tagged, wrap}
import scala.deriving.Mirror

object Consumer {
  def run: String = {
    val a = new Tagged(wrap("a"))
    val b = Tagged(wrap("b"))
    val c = Tagged(wrap("c"), "x")
    val d = c.copy(w = wrap("d"))
    val e = c.copy(label = "y")
    val f = c.copy(wrap("f"), "z")
    val unapplied = c match { case Tagged(w, l) => s"${w.v}/$l" }
    val product = c.productElement(0).asInstanceOf[kettle.sample.Wrap[String]].v
    val rebuilt = summon[Mirror.ProductOf[Tagged]].fromProduct(c)
    val parts = List(a, b, c, d, e, f).map(t => s"${t.w.v}:${t.label}")
    s"${parts.mkString(",")}|$unapplied|$product|${c._1.v}|${rebuilt == c}"
  }
}
