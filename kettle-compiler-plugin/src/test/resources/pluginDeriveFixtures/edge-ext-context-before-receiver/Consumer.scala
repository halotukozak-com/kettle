package kettle.consumer.extctx

import kettle.sample.{Logger, tag}

object Consumer {
  def run: String = {
    given Logger = Logger("log>")
    List(tag[String](7)("a"), tag[Integer](7)("a")).mkString("|")
  }
}
