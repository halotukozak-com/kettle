package kettle.consumer.boxedarray

import kettle.sample.*

object Consumer:
  def run: String =
    val values = boxed()
    total(values).toString + "|" + values.length
