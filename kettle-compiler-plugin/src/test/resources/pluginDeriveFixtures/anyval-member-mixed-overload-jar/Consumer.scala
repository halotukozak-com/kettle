package kettle.consumer.mixedoverload

import kettle.sample.{meters, span}

object Consumer:
  def run: String =
    val start = meters()
    start.adjust(2, span()).toString
