package kettle.consumer.tailrec1

import kettle.tailrec1.*

object Consumer {
  def run: String = s"${gcd(12, 18)}|${gcd(1071, 462)}|${sumTo(1000000)}|${sumTo(3, 10L)}"
}
