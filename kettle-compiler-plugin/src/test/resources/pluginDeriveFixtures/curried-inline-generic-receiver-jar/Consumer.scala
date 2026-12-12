package kettle.consumer.curriedgenericreceiver

import kettle.sample.{Consumer => KConsumer, Div, Span, echo, finish, tagged, wrap}

object Consumer {
  def run: String = {
    val d = new Div
    val s = new Span
    val c = new KConsumer[String]("done")
    List(
      d.wrap("a") { t => () },
      s.wrap("b") { t => () },
      d.tagged("x") { t => () },
      s.tagged(4) { t => () },
      d.tagged("y", 3) { t => () },
      c.finish("f") { k => () },
      "q".echo("p") { v => () },
      d.wrap("flat", t => ())
    ).mkString("|")
  }
}
