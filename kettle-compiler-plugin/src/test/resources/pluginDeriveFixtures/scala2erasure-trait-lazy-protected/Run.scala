package kettle.consumer

import kettle.sample.*

object Run {
  def run: String = {
    val h = new Holder[String]("ab")
    val l: Labelled = h
    s"${h.twice}|${h.reveal()}|${l.label()}|${h.above("aa")}"
  }
}
