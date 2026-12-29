package kettle.consumer.unsignedext

import kotlin.*
import kettle.sample.*

object Consumer:
  def run: String =
    val i: Int = -1
    val l: Long = 5000000000L
    List(
      asLong(addU(i.toUInt(), 0.toUInt())),
      asLong(wideU(i.toULong(), 0.toULong())),
      asLong(byteU(i.toUByte())),
      asLong(shortU(i.toUShort())),
      asLong(addU(l.toUInt(), 0.toUInt())),
      asLong(wideU(l.toULong(), 0.toULong())),
      asLong(byteU(l.toUByte())),
      asLong(shortU(l.toUShort())),
    ).mkString("|")
