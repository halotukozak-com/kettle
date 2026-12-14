package kettle.consumer.outprojection

import kettle.sample.*

object Consumer:
  def run: String =
    val ints = new java.util.ArrayList[Integer]
    ints.add(1)
    ints.add(2)
    val target = new Cell[CharSequence]("")
    val first: Number = numbers().get(0)
    List(
      total(ints),
      copyInto[CharSequence](new Cell("abc"), target),
      new Sink().count(new Cell("four")),
      first.intValue,
    ).mkString(",")
