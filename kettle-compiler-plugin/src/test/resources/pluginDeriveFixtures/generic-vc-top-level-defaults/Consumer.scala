package kettle.consumer.gvctoplevel

import kettle.sample.{Box, greet, shout, wrap}

object Consumer {
  def run: String = List(
    greet(Box("a"), 2),
    greet(Box("b")),
    wrap("c", 2).v,
    wrap("d").v,
    Box("e").shout(3)
  ).mkString("|")
}
