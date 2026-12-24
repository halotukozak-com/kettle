package kettle.consumer.unitparam

import kettle.sample.*

object Consumer:
  def run: String = s"${pick(1, 2)}:${pick(3, 4, ())}"
