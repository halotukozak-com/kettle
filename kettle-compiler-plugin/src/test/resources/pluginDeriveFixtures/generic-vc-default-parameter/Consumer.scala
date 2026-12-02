package kettle.consumer.gvcdefault

import kettle.sample.{Box, Greeter, greet, shout, wrap}

object Consumer {
  def run: String = {
    val g = new Greeter()
    List(
      greet(Box("a"), 2),
      greet(Box("b")),
      wrap("c", 2).v,
      wrap("d").v,
      Box("e").shout(3),
      g.greet(Box("g"), 2),
      g.greet(Box("h")),
      g.wrap("i", 2).v,
      g.wrap("j").v,
      g.callShout(Box("k"))
    ).mkString("|")
  }
}
