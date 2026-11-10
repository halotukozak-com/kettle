package kettle.consumer.vc62maybe
import kettle.sample.{maybe, show}

object Consumer:
  def run: String = show(maybe(5.0)) + "|" + show(maybe(null))
