package kettle.consumer.meteredlong

import kettle.sample.{Source, metered}

object MeteredUse:
  def run: String = new Source[Int]("flow").metered(1000L)
