package kettle.consumer.reverse

import halotukozak.kettle.runtime.*
import kettle.sample.twice

object Consumer {
  def run: String = {
    val f: Int => Int = twice()
    f(4).toString
  }
}
