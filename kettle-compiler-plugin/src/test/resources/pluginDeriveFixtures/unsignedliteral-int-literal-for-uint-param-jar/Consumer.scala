package kettle.consumer.vcliteral

import halotukozak.kettle.runtime.*
import kettle.sample.*

object Consumer:
  def run: String =
    val widest: kotlin.UInt = Int.MaxValue
    List(
      asLong(addU(2, 3)),
      asLong(wideU(4, 5)),
      asLong(wideU(6L, 7L)),
      asLong(widest),
    ).mkString("|")
