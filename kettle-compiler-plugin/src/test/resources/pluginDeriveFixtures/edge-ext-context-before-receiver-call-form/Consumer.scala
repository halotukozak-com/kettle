package kettle.consumer.extctx

import kettle.sample.{Logger, tag}

object Consumer {
  def run: String = {
    given Logger = Logger("log>")
    7.tag[String]("a")
  }
}
