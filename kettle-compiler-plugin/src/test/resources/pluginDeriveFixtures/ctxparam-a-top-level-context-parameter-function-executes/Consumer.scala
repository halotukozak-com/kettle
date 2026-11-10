package kettle.consumer.ctx

import kettle.sample.{Logger, greet}

object GivenConsumer {
  def run: String = {
    val l = new Logger()
    given Logger = l
    val r = greet("bob")
    "LOG:" + l.seen.toString + "|" + r
  }
}
