package kettle.consumer.anyvalextmember

import kettle.anyvalextmember.*

object Consumer:
  def run: String =
    val m = Meters(2.5)
    List(m.scaled(4)().toString, m.tagged("s")(), viaKotlin(m)).mkString("|")
