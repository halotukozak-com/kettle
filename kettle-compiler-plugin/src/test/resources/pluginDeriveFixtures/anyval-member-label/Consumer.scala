package kettle.consumer.anyvallabel

import kettle.anyvallabel.*

object Consumer:
  def run: String =
    val m = Meters(2.5)
    List(
      m.named(Label("p-")).text,
      m.tagged().text,
      m.same(Label("x"), 3),
      m.tag.text
    ).mkString("|")
