package kettle.consumer.infix1

import kettle.infix1.*

object Consumer {
  def run: String = s"${2.pow(3)}|${V(2).plus(V(5)).x}"
}
