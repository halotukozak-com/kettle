package kettle.consumer.overloads2

import kettle.overloads2.*

object Consumer {
  def run: String = {
    val one = P(10)
    val two = P(10, 20)
    val three = P(10, 20, 30)
    s"${one.sum()}|${two.sum(1)}|${three.sum(1, 2)}"
  }
}
