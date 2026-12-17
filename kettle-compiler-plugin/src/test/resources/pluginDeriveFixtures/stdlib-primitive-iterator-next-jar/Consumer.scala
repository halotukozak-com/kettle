package kettle.consumer.iterators

import kettle.sample.*

object Consumer:
  def run: String =
    val i = ints()
    val c = chars()
    scala.List(i.next(), i.next(), c.next(), c.next()).mkString(" ")
