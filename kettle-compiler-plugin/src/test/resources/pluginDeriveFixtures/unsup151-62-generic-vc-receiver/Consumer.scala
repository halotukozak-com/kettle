package kettle.consumer.g62receiver

import kettle.sample.{Box, boundedBox, deep, shout, size, twice}

object Consumer {
  def run: String =
    List(
      shout(Box("a"))(),
      twice(Box(4))(),
      deep(Box(Box("z")))(),
      size(boundedBox("four"))()
    ).mkString("|")
}
