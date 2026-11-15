package kettle.consumer.g62receiver

import kettle.sample.{Box, CBox, deep, shout, size, twice}

object Consumer {
  def run: String =
    List(
      shout(Box("a")),
      twice(Box(4)),
      deep(Box(Box("z"))),
      size(CBox("four"))
    ).mkString("|")
}
