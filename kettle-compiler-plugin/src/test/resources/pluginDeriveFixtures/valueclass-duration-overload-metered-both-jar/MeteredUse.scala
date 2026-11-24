package kettle.consumer.meteredlong

import kettle.sample.{Source, metered, twoSeconds}

object MeteredUse:
  def run: String =
    val flow = new Source[Int]("flow")
    List(flow.metered(1000L), flow.metered(twoSeconds())).mkString("|")
