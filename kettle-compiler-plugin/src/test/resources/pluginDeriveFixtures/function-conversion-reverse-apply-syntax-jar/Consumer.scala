package kettle.consumer.reverse

import halotukozak.kettle.runtime.*
import kettle.sample.{adder, combine, handler, twice}

object Consumer {
  def run: String = List(twice()(4), handler(1), adder(5)(1), combine()(6, 7)).mkString("|")
}
