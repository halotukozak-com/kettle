package kettle.consumer.anyvalctx

import kettle.anyvalctx.*

object Consumer:
  def run: String =
    given Meters = Meters(3.0)
    List(
      scaled(2.0),
      widen(Meters(4.0)).v,
      Meters(5.0).times().v,
      Meters(5.0).timesPlus(Meters(1.0)),
      Meters(5.0).addAll(Array(1, 2, 3)),
      Meters(5.0).addAll(Array.empty[Int]),
      new Painter("p").paint(2.0),
    ).mkString("|")
