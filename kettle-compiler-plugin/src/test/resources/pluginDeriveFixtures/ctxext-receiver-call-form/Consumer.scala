package kettle.consumer.extctx

import kettle.sample.{Logger, convert, plain, tag}

object Consumer {
  def run: String = {
    given Logger = Logger("log>")
    List(
      7.tag[String]("a"),
      7.tag[Integer]("a"),
      7.convert[String]("b"),
      7.convert("c"),
      7.plain(3),
      plain(7)(4),
    ).mkString("|")
  }
}
