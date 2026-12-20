package kettle.consumer

import kettle.sample.*

class Sub(v: String) extends Base[String](v) {
  override def describe(other: String): String = "sub-" + super.describe(other) + secret()
}

object Run {
  def run: String = {
    val s = new Sub("b")
    val asBase: Base[String] = s
    s"${s.describe("a")}|${asBase.describe("c")}|${s.sameAs("b")}"
  }
}
