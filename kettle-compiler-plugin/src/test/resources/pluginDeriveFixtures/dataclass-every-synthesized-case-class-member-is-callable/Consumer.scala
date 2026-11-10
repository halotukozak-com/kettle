package kettle.consumer
object C {
  val p = kettle.sample.Point(1, 2)
  val q = kettle.sample.Point(3, 4)
  val a: kettle.sample.Point = p.copy(3, 4)
  val b: Boolean = p == q
  val c: Int = p.hashCode()
  val d: String = p.toString()
  val e: Boolean = p.canEqual(q)
  val f: Int = p.productArity
  val g: String = p.productPrefix
  val h: Any = p.productElement(0)
  val i: String = p.productElementName(0)
  val j: Int = p._1
  val k: Int = p._2
}
