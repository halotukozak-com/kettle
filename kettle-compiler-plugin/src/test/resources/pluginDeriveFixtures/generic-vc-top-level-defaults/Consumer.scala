package kettle.consumer.gvctoplevel

import kettle.sample.{Box, greet, shout, wrap}

object Consumer {
  def run: String = {
    val greeted = greet(Box("a"), 2)
    val greetedByDefault = greet(Box("b"))
    val wrapped = wrap("c", 2).v
    val wrappedByDefault = wrap("d").v
    val shouted = Box("e").shout(3)
    List(greeted, greetedByDefault, wrapped, wrappedByDefault, shouted).mkString("|")
  }
}
