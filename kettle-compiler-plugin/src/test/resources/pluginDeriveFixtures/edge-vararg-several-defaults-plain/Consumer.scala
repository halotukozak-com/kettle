package kettle.consumer.varargdefaults

import kettle.sample.mix

object Consumer {
  def run: String = List(
    mix("a"),
    mix("a", 3),
    mix("a", 3, "x"),
    mix("a", 3, "x", 9),
    mix("a", 3, "x", 9, 1, 2),
    mix("a")(1, 2),
    mix("a", 3)(1),
    mix("a", 3, "x")(1),
    mix("a", count = 4),
    mix("a", tag = "y")
  ).mkString("|")
}
