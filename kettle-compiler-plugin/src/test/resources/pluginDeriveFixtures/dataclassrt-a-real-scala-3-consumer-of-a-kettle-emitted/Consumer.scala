package kettle.consumer.roundtrip
import kettle.sample.*

object Consumer {
  def run: String = {
    val p = Point(1, 2)
    val r = p.copy(3, 4)
    val eq = p == Point(1, 2)
    val a = p.x + p.y
    val arity = p.productArity
    val pe = p.productElement(0)
    val d = p match { case Point(x, y) => x + y }
    val mp = summon[scala.deriving.Mirror.ProductOf[Point]]
    val fp = mp.fromProduct(Tuple2(7, 8)).asInstanceOf[Point]
    List("r=" + r.x + "," + r.y, "eq=" + eq, "a=" + a, "arity=" + arity, "pe=" + pe,
         "d=" + d, "fp=" + fp.x + "," + fp.y).mkString(";")
  }
}
