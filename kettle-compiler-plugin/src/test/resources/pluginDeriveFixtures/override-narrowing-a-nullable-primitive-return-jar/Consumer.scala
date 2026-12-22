package kettle.consumer.boxedoverride

import kettle.sample.*

object Consumer:
  def run: Long = Identity.predict(41L) + Identity.size - 6L
