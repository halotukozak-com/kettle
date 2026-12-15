package kettle.consumer.vcdefault

import kettle.sample.*

object Consumer:
  def run: String =
    val sq = Sq(3)
    scala.List(sq.label, sq.area(2), sq.area()).mkString("|")
