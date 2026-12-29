package kettle.consumer.anyvalmutmember

import kettle.anyvalmutmember.*

object Consumer:
  def run: String =
    val m = Meters(2.5)
    m.recorded = 4.0
    val first = m.recorded
    List(first.toString, viaKotlin(m), Sink.last.toString).mkString("|")
