package kettle.consumer.g62param

import kettle.sample.{Box, Holder, bounded, boundedBox, describe, nest}

object Consumer {
  def run: String =
    List(
      describe(Box("a")),
      describe(Box(4), 3),
      nest(Box(Box("z"))),
      bounded(boundedBox("four")),
      new Holder().take(Box("m"))
    ).mkString("|")
}
