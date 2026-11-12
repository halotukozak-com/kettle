package kettle.consumer.names

import kettle.sample.{addTo, withReceiverContext}

object NamesUse:
  def run: String =
    given String = "c"
    List(1.addTo(2, 3).toString, 4.withReceiverContext(5)).mkString("|")
