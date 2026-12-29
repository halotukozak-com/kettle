package kettle.consumer.unsignedhelper

import halotukozak.kettle.runtime.*
import kettle.sample.*

object Consumer:
  def run: String =
    val count: Int = 3
    val minusOne: Int = -1
    val big: Long = 5000000000L
    List(
      asLong(addU(count.asUInt, 1)),
      asLong(addU(minusOne.asUInt, 0)),
      asLong(wideU(minusOne.asULong, 0)),
      asLong(wideU(big.asULong, 1)),
      asLong(byteU(count.asUByte)),
      asLong(shortU(big.asUShort)),
    ).mkString("|")
