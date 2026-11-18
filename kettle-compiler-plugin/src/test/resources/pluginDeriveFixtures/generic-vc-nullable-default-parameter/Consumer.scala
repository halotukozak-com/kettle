package kettle.consumer.gvcnulldefault

import kettle.sample.{Box, Greeter, withDefault}

object Consumer {
  def run: String = {
    val g = new Greeter()
    List(
      withDefault(Box("a"), 2),
      withDefault(Box("b")),
      withDefault(null, 3),
      withDefault(),
      g.greet(Box("c"), 2),
      g.greet(Box("d")),
      g.greet(),
      g.pass(Box("e"), 2).v,
      g.pass(Box("f")) == null
    ).mkString("|")
  }
}
