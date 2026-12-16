package kettle.consumer.vcrange

import halotukozak.kettle.runtime.*
import kettle.sample.*

object Consumer:
  def run: String = asLong(addU(-1, 1)).toString
