package kettle.consumer.varargs

import kettle.sample.*

object Members:
  def run: String =
    List(
      Bytes.of(1.toByte, 2.toByte),
      Holder.of(1.toByte, 2.toByte),
      new Holder("h").total(Array(1, 2, 3)),
      new Holder("h").totalThen(Array(1L, 2L), 4L)
    ).mkString("\n")
