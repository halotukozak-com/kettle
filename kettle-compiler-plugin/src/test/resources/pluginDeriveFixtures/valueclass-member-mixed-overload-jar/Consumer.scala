package kettle.consumer.mixedoverload

import kettle.sample.{meters, offset, span}

object Consumer:
  def run: String =
    val start = meters()
    s"${start.adjust(2, span())}|${start.adjust(3, offset())}"
