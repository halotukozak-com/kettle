package kettle.consumer.anyvalbox

import kettle.anyvalbox.*

object Consumer:
  def run: String =
    val m = Meters(1.5)
    List(
      m.wrap("a").item,
      m.unwrap(Box("b")),
      m.twice(Box("c")).item,
      m.boxed.item
    ).mkString("|")
