package kettle.consumer.vcvariable

import halotukozak.kettle.runtime.*
import kettle.sample.*

object Consumer:
  def run: String =
    val count: Int = 3
    asLong(addU(count, 1)).toString
