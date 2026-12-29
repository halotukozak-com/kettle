package kettle.consumer.ubyteliteral

import halotukozak.kettle.runtime.*
import kettle.sample.*

object Consumer:
  def run: String =
    val n = 5
    byteU(n).toString
