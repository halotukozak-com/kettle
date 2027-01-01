package kettle.consumer.anyvallabelnull

import kettle.anyvallabelnull.*

object Consumer:
  def run(): String =
    val m = Meters(2.5)
    val none = m.orNone(null)
    val some = m.orNone("p")
    val plain = Plain().orNone("q")
    s"${none == null}|$some|${m.maybe()}|${m.tag}|$plain"
