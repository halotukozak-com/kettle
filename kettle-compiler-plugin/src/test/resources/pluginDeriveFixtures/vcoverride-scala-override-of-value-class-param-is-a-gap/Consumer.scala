package kettle.consumer.vcoverride

import kettle.sample.*

object Consumer:
  def run: Int =
    val h = new Handler:
      def handle(o: Ordinal): Int = o.v * 2
    callHandler(h, 4)
