package kettle.consumer.varargs

import kettle.sample.*

object TopLevel:
  def run: String =
    List(
      sumBytes(1.toByte, 2.toByte, 3.toByte),
      sumBytes(),
      sumShorts(4.toShort, 5.toShort),
      sumChars('a', 'b'),
      sumInts(1, 2, 3),
      sumLongs(10L, 20L),
      sumFloats(1.5f, 2.5f),
      sumDoubles(0.5, 0.25),
      countTrue(true, false, true),
      "n".repeatTotal(1, 2)
    ).mkString("\n")
