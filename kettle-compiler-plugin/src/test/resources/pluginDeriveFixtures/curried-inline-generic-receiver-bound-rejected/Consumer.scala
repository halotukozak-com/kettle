package kettle.consumer.curriedgenericreceiverbound

import kettle.sample.wrap

object Consumer {
  def run: String = "not a tag".wrap("a") { t => () }
}
