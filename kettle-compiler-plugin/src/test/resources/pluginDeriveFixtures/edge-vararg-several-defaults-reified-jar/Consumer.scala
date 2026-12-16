package kettle.consumer.varargdefaults

import kettle.sample.mk

object Consumer {
  def run: String = List(
    mk[String](),
    mk[String]("m"),
    mk[String]("m", 4),
    mk[String]("m", 4, "z"),
    mk[String]("m", 4, "z", 9),
    mk[String]("m", 4, "z", 9, 1, 2)
  ).mkString("|")
}
