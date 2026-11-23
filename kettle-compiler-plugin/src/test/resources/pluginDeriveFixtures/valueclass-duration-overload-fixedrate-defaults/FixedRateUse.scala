package kettle.consumer.fixedratelong

import kettle.sample.fixedRate

object FixedRateUse:
  def run: String = List(fixedRate(5L), fixedRate(5L, false)).mkString("|")
