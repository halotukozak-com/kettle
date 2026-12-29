package kettle.consumer.ubyteliteral

import halotukozak.kettle.runtime.*
import kettle.sample.*

object Consumer:
  def run: String =
    shortU(65536).toString
