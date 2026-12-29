package kettle.consumer.anyvalgenmember

import kettle.anyvalgenmember.*

object Consumer:
  def run: String =
    val m = Meters(2.5)
    List(
      m.tag("s"),
      m.tag(7).toString,
      m.larger(3, 9).toString,
      m.larger("a", "b"),
      m.pair("x").size.toString,
      tagged(m)
    ).mkString("|")
