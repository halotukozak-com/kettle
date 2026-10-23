package kettle.ref

case class Box(x: Int)

type B = Box

object AliasProbe:
  def run: String =
    val m = summon[scala.deriving.Mirror.ProductOf[B]]
    val built = m.fromProduct(Tuple1(9)).asInstanceOf[Box]
    val b: B = Box(7)
    val matched = b match { case Box(v) => v }
    matched.toString + "|" + built.x.toString
