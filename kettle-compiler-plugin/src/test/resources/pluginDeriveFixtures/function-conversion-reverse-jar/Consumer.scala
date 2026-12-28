package kettle.consumer.reverse

import halotukozak.kettle.runtime.*
import kettle.sample.{adder, combine, handler, twice}

object Consumer {
  def run: String = List(
    twice().invoke(4),
    handler.invoke(1),
    adder(5).invoke(1),
    combine().invoke(6, 7)
  ).mkString("|")
}
