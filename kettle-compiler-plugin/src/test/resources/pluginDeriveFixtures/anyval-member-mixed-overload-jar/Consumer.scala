package kettle.consumer.mixedoverload

import kettle.sample.meters

object Consumer:
  def run: String = meters().value.toString
