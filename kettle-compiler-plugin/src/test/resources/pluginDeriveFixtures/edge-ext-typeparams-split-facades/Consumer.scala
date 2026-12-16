package kettle.consumer.extsplit

import kettle.sample.tag

object Consumer {
  def run: String = List(
    7.tag[String]("a"),
    7.tag[Integer]("a"),
    7.tag[String](5L)
  ).mkString("|")
}
