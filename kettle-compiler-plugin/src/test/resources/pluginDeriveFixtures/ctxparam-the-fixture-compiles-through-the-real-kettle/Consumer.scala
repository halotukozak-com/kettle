package kettle.consumer.ctx

import kettle.sample.{Logger, greet}

object CompileConsumer {
  def run: String = {
    val l = new Logger()
    given Logger = l
    greet("bob")
  }
}
