package kettle.consumer.ctx

import kettle.sample.{Logger, greet}

object ExplicitUsingConsumer {
  def run: String = {
    val l = new Logger()
    val r = greet(using l)("bob")
    "LOG:" + l.seen.toString + "|" + r
  }
}
