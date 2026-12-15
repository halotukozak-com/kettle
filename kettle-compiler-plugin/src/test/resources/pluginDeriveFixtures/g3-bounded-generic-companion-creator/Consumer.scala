package kettle.consumer.cmp

import kettle.sample.*

object Consumer:
  def run: String =
    val a = Cmp.of("x")
    val b = Cmp.of("y", 1)
    val c = new Cmp("z")
    val d = Cmp("w")
    scala.List(a.v, b.v, c.v, d.v).mkString("|")
