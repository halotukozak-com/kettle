package kettle.consumer.varargs

import kettle.sample.*

object Members:
  def run: String =
    List(
      Registry.join("a", "b"),
      Registry.join(),
      Registry.sum(1, 2, 3)
    ).mkString("\n")
