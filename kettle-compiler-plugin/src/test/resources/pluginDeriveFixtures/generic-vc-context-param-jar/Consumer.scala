package kettle.consumer.gvcctxparam

import kettle.sample.{Box, Holder, ctxOnly, ctxWithParam, twoContexts}

object Consumer {
  def run: String = {
    given Box[String] = Box("a")
    given Box[Int] = Box(7)
    List(
      ctxOnly(),
      ctxWithParam(1, "x"),
      twoContexts(),
      new Holder("h").member(2)
    ).mkString("|")
  }
}
