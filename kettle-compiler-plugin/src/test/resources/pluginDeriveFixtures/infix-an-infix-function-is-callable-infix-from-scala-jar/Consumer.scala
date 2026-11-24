package kettle.consumer.infix2

import kettle.infix2.*

object Consumer {
  def run: String = {
    val a = V(2)
    val b = V(5)
    s"${2 pow 3}|${(a plus b).x}"
  }
}
