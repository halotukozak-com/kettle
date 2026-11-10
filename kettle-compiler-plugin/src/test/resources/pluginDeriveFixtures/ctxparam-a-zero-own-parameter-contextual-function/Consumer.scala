package kettle.consumer.ctx

import kettle.sample.{Logger, noOwnParams}

object BareConsumer {
  def run: String = {
    val l = new Logger()
    given Logger = l
    val r = noOwnParams()
    "LOG:" + l.seen.toString + "|" + r
  }
}
