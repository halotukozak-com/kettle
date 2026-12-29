package kettle.consumer.ubyteliteral

import halotukozak.kettle.runtime.*
import kettle.sample.*

object Consumer:
  def run: String =
    val widest: kotlin.UShort = 65535
    List(
      byteU(0),
      byteU(255),
      shortU(0),
      shortU(65535),
      byteU(a = 9),
      withDefault(3),
      withDefault(3, 4),
      withDefault(a = 3, b = 65535),
      shortU(widest),
    ).mkString("|")
