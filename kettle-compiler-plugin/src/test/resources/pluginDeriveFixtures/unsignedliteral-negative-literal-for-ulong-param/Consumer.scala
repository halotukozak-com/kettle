package kettle.consumer.vcrange

import halotukozak.kettle.runtime.*
import kettle.sample.*

object Consumer:
  def run: String = asLong(wideU(-5L, 1L)).toString
