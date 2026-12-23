package kettle.consumer.anyvalnulltop

import kettle.anyvalnulltop.*

object Consumer:
  def run: String =
    val none: Meters | Null = null
    List(
      show(maybe(5.0)),
      show(maybe(null)),
      show(Meters(7.0)),
      show(null),
      keep(Meters(2.0)).nn.v,
      keep(null) == null,
      Meters(1.0).bump(2).nn.v,
      none.bump(2) == null,
      Meters(4.0).orDefault(9.0).v,
      none.orDefault(9.0).v,
    ).mkString("|")
