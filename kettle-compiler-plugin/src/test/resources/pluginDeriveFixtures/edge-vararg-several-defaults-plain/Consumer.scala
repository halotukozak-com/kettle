package kettle.consumer.varargdefaults

import kettle.sample.mix

object Consumer {
  def run: String = List(
    mix("a"),
    mix("a", 3),
    mix("a", 3, "x"),
    mix("a", 3, "x", 9),
    mix("a", 3, "x", 9, 1, 2)
  ).mkString("|")
}
