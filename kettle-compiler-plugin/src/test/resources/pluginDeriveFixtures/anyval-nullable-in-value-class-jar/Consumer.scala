package kettle.consumer.anyvalnullvc

import kettle.anyvalnullvc.*

object Consumer:
  def run: String =
    val m = Meters(2.0)
    List(
      m.orElse(null).v,
      m.orElse(Meters(5.0)).v,
      m.maybe(true).nn.v,
      m.maybe(false) == null,
      m.pass(null) == null,
      m.pass(Meters(8.0)).nn.v,
      m.describe(null),
      m.describe(Meters(3.0)),
      m.twin.nn.v,
      Meters(-1.0).twin == null,
      m.none == null,
    ).mkString("|")
