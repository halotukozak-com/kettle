package kettle.consumer.vcliteral

import halotukozak.kettle.runtime.*
import kettle.sample.*
import scala.language.implicitConversions

object Consumer:
  def run: String =
    val negative: kotlin.UInt = -1
    List(asLong(addU(2, 3)), asLong(wideU(4, 5L)), asLong(negative)).mkString("|")
