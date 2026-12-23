package kettle.consumer.boundedprop

import kettle.sample.*

object Consumer:
  def run: String =
    val select = new Select
    s"${select.describe()}|${select.statement.label}"
