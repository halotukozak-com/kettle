package kettle.consumer.anyvaluint

import kettle.anyvaluint.*
import halotukozak.kettle.runtime.*

object Consumer:
  def run: String =
    val m = Meters(7.0)
    List(
      m.count().toString,
      m.plus(3).toString,
      m.total.toString,
      m.tagged(Tag("p-")).name.text,
      m.nested().name.text
    ).mkString("|")
