package kettle.consumer.ranges

import kettle.sample.*

object Consumer:
  def run: String =
    val i = ints()
    val l = longs()
    val c = chars()
    scala.List(
      i.start + i.endInclusive,
      l.start + l.endInclusive,
      c.start,
      c.endInclusive,
      i.endExclusive,
      l.endExclusive,
      c.endExclusive
    ).mkString(" ")
