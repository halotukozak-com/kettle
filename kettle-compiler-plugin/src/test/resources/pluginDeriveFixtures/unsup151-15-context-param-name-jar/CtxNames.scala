package kettle.consumer.names

import kettle.sample.{Logger, `greet with log`}

object CtxNames {
  def run: String = {
    val l = new Logger()
    given Logger = l
    val r = `greet with log`("bob")
    "LOG:" + l.seen.toString + "|" + r
  }
}
