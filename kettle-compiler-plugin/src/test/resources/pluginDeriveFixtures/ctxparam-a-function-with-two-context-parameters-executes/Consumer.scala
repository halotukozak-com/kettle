package kettle.consumer.ctx

import kettle.sample.{Logger, greetTwo}

object TwoContextConsumer {
  def run: String = {
    val l = new Logger()
    given Logger = l
    given String = "X"
    val r = greetTwo("bob")
    "LOG:" + l.seen.toString + "|" + r
  }
}
