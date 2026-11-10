package kettle.consumer.receiverfn

import kettle.sample.applyReceiver

object ApplyReceiverConsumer {
  def run: Int = applyReceiver(3, (recv: Int, arg: Int) => recv + arg)
}
