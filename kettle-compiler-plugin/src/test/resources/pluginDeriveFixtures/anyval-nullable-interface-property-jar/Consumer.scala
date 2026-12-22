package kettle.consumer.anyvalnullif

import kettle.anyvalnullif.*

class ScalaWidth(w: Meters | Null) extends HasWidth:
  val width: Meters | Null = w

object Consumer:
  def run: String =
    val wrapped = new Wrapped(makeWide(2.5))
    List(
      makeWide(3.0).width.nn.v,
      makeWide(null).width == null,
      new FixedWidth(null).width == null,
      new FixedWidth(Meters(1.0)).width.nn.v,
      new LazyWidth().width.nn.v,
      wrapped.width.nn.v,
      makeWide(3.0).doubled.nn.v,
      readWidth(new ScalaWidth(Meters(6.0))),
      readWidth(new ScalaWidth(null)),
      readDoubled(makeWide(6.0)),
      readDoubled(makeWide(null)),
    ).mkString("|")
