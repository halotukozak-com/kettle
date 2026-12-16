package kettle.consumer.plainvcctxparam

import kettle.sample.{Box, Holder, ctxOnly, ctxWithParam}

object Consumer {
  def run: String = {
    given Box = Box(4)
    List(ctxOnly(), ctxWithParam(1, "x"), new Holder("h").member(2)).mkString("|")
  }
}
