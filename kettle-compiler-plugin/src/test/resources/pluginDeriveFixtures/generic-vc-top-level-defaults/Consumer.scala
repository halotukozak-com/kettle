package kettle.consumer.gvctoplevel

import kettle.sample.{Box, greet, shout, wrap}

object Consumer {
  def run: Unit = {
    println(greet(Box("a"), 2))
    println(greet(Box("b")))
    println(wrap("c", 2).v)
    println(wrap("d").v)
    println(Box("e").shout(3))
  }
}
