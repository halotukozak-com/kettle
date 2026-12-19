package kettle.consumer.guard

import kettle.sample.*

object Consumer:
  def run: String =
    try guard().apply(7)
    catch case e: IllegalStateException => e.getMessage
